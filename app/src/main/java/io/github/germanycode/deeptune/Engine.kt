package io.github.germanycode.deeptune

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media.AudioAttributesCompat
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

// Conducts the music: what plays, in which order, and the work blocks and modes around it.
// There are two sources of music, and the app brings no song files of its own:
//  - "folder": songs from a folder the person connects, played by the native player here. It needs
//    no screen, so the page sleeps while they play.
//  - "gen": the built-in music, which the page composes as it plays (assets/gen.js). This is what
//    plays until a folder is connected, and whenever the folder cannot be used.
// The page and the system media card only show what the Engine says and send it commands.
// All functions run on the main thread unless they say otherwise.
@androidx.annotation.OptIn(UnstableApi::class)
class Engine private constructor(private val app: Context) {

    companion object {
        private var one: Engine? = null
        fun get(ctx: Context): Engine = one ?: Engine(ctx.applicationContext).also { one = it }

        const val RESUME_WINDOW_MS = 30 * 60 * 1000L
        private const val TICK_MS = 250L
        private const val RESCAN_AFTER_MS = 15_000L
        private val DEPTH = floatArrayOf(.12f, .22f, .36f)
        private val KINDS = setOf("interval", "count", "none")
    }

    interface Listener {
        fun onState() {}
        fun onTick() {}
        fun onLibrary() {}
    }

    private val listeners = LinkedHashSet<Listener>()
    fun add(l: Listener) { listeners.add(l) }
    fun remove(l: Listener) { listeners.remove(l) }

    private val handler = Handler(Looper.getMainLooper())
    private val prefs = app.getSharedPreferences("deeptune", Context.MODE_PRIVATE)
    private val library = Library(app)
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "library").apply { priority = Thread.MIN_PRIORITY } }

    // ---------- settings

    var modeKey = prefs.getString("mode", "deep")!!.takeIf { it in Modes.all } ?: "deep"
        private set
    val mode get() = Modes.all.getValue(modeKey)
    // The built-in music is made for the modulation; other people's songs play as they are
    // unless the person turns it on. Each source keeps its own choice.
    private val modulate = hashMapOf("gen" to prefs.getBoolean("modGen", true), "folder" to prefs.getBoolean("modFolder", false))
    private val strength = hashMapOf("gen" to prefs.getInt("nelGen", 1).coerceIn(0, 2), "folder" to prefs.getInt("nelFolder", 0).coerceIn(0, 2))
    private var band = prefs.getString("band", "mid")!!
    private var volume = prefs.getFloat("vol", .8f)
    private var noise = prefs.getFloat("noise", .25f)
    private var texture = prefs.getString("tex", "auto")!!
    // Timer and song group the person chose, for each mode.
    private val byMode = try { JSONObject(prefs.getString("byMode", "{}")!!) } catch (_: Exception) { JSONObject() }
    private fun own() = byMode.optJSONObject(modeKey) ?: JSONObject().also { byMode.put(modeKey, it) }
    private val timerKind get() = own().optString("tm", mode.timer)
    private val work get() = own().optInt("work", mode.work)
    private val brk get() = own().optInt("brk", mode.brk)
    private val count get() = own().optInt("count", mode.count)
    private var repeatOne = prefs.getBoolean("one", false)
    private var preferred = prefs.getString("source", "gen")!!
    private var folder = prefs.getString("folder", "")!!
    private var folderName = prefs.getString("folderName", "")!!
    private val favourites = LinkedHashSet<String>().apply { addAll(jsonList("fav")) }
    private val renamed = HashMap<String, String>().apply {
        try { val o = JSONObject(prefs.getString("names", "{}")!!); for (k in o.keys()) put(k, o.getString(k)) } catch (_: Exception) {}
    }

    private fun jsonList(key: String): List<String> = try {
        val a = JSONArray(prefs.getString(key, "[]")); List(a.length()) { a.getString(it) }
    } catch (_: Exception) { emptyList() }

    private fun saveSettings() {
        prefs.edit().putString("mode", modeKey).putString("band", band)
            .putBoolean("modGen", modulate["gen"]!!).putBoolean("modFolder", modulate["folder"]!!)
            .putInt("nelGen", strength["gen"]!!).putInt("nelFolder", strength["folder"]!!)
            .putFloat("vol", volume).putFloat("noise", noise).putString("tex", texture)
            .putString("byMode", byMode.toString()).putBoolean("one", repeatOne)
            .putBoolean("shuffle", queue.shuffle).putString("source", preferred).putString("folder", folder).putString("folderName", folderName)
            .apply()
    }

    // ---------- songs

    class Song(val track: Track, val name: String, val original: String, val artist: String)

    private val queue = PlayQueue()
    private var tracks: List<Track> = emptyList()
    private var songs: Map<String, Song> = emptyMap()
    private var sorted: List<Song> = emptyList()
    private var dirs: List<String> = emptyList()
    private var scanning = false
    private var lost = false
    private var scannedAt = 0L
    private val scanTurn = AtomicInteger()

    // The song that is playing stays on the card even if its file has just left the folder.
    private var shown: Song? = null
    val current: Song? get() {
        val id = queue.current ?: return null
        songs[id]?.let { shown = it }
        return shown?.takeIf { it.track.id == id }
    }

    private class Listing(val songs: Map<String, Song>, val sorted: List<Song>)

    // Works out names and order; any thread.
    private fun arrange(list: List<Track>, names: Map<String, String>): Listing {
        val short = list.map { t -> Titles.clean(t.title.ifEmpty { t.file }, t.artist) }
        val times = HashMap<String, Int>()
        for (n in short) times.merge(n.lowercase(), 1, Int::plus)
        val made = list.mapIndexed { i, t ->
            // Two songs that end up with the same short name show the longer one instead.
            val auto = if (times[short[i].lowercase()] == 1) short[i] else Titles.basic(t.title.ifEmpty { t.file }).ifEmpty { short[i] }
            Song(t, names[t.id] ?: auto, auto, Titles.cleanArtist(t.artist))
        }
        val by = Library.byName()
        val inOrder = made.sortedWith { a, b -> by.compare(a.name, b.name) }
        return Listing(inOrder.associateBy { it.track.id }, inOrder)
    }

    private fun show(list: List<Track>, l: Listing) {
        tracks = list
        songs = l.songs
        sorted = l.sorted
        dirs = sorted.map { it.track.dir }.distinct()
        applyFilter()
        publishLibrary()
        chooseSource()
        publish()
    }

    private fun filtered(f: String): List<String> = when {
        f == "fav" -> sorted.filter { it.track.id in favourites }
        f.startsWith("dir:") -> f.substring(4).let { d -> sorted.filter { it.track.dir == d } }
        else -> sorted
    }.map { it.track.id }

    private var filter = "all"

    // The songs for this mode: the group the person chose for it, or a subfolder with its name.
    private fun applyFilter() {
        filter = own().optString("filter").ifEmpty { Modes.groupFor(modeKey, dirs) }
        var ids = filtered(filter)
        if (ids.isEmpty() && filter != "all") { filter = "all"; ids = filtered(filter) }
        queue.setList(ids)
        lineUp()
    }

    // ---------- which source plays

    var source = "gen"
        private set

    // Why the connected folder is not playing: "lost", "empty" or nothing.
    private val problem: String get() = when {
        folder.isEmpty() -> ""
        lost -> "lost"
        !scanning && tracks.isEmpty() -> "empty"
        else -> ""
    }

    // Called after anything that can change the answer. Music that was playing goes on from the
    // other source.
    private fun chooseSource() {
        val now = if (preferred == "folder" && folder.isNotEmpty() && problem.isEmpty()) "folder" else "gen"
        if (now == source) return
        val going = wanted
        if (source == "gen") stopGen() else player?.let { savePlace(); it.pause() }
        source = now
        applySound()
        if (going) play()
        publish()
    }

    fun setFolder(uri: Uri, name: String) {
        folder = uri.toString()
        folderName = name
        preferred = "folder"
        lost = false
        for (k in Modes.all.keys) byMode.optJSONObject(k)?.remove("filter")
        saveSettings()
        scanning = true
        chooseSource()
        rescan(true)
    }

    fun rescanIfStale() {
        if (SystemClock.elapsedRealtime() - scannedAt > RESCAN_AFTER_MS) rescan(false)
    }

    fun rescan(loud: Boolean) {
        if (folder.isEmpty()) return
        val root = Uri.parse(folder)
        if (app.contentResolver.persistedUriPermissions.none { it.uri == root && it.isReadPermission }) {
            scanning = false
            lost = true
            chooseSource()
            publish()
            return
        }
        val turn = scanTurn.incrementAndGet()
        val known = tracks
        val names = HashMap(renamed)
        scanning = true
        if (loud) publish()
        worker.execute {
            var fail = false
            try {
                library.scan(root, known, { scanTurn.get() != turn }) { list, done ->
                    val same = done && list.size == known.size && list.zip(known).all { (a, b) -> a.id == b.id && a.uri == b.uri && a.sameFile(b) && b.read }
                    val l = if (same) null else arrange(list, names)
                    if (done && !same) library.save(list)
                    handler.post {
                        if (scanTurn.get() == turn) {
                            if (done) { scanning = false; scannedAt = SystemClock.elapsedRealtime() }
                            lost = false
                            if (l != null) show(list, if (names == renamed) l else arrange(list, renamed)) else { chooseSource(); publish() }
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w("DeepTune", "folder", e)
                fail = true
            }
            if (fail) handler.post { if (scanTurn.get() == turn) { scanning = false; lost = true; chooseSource(); publish() } }
        }
    }

    // ---------- player

    val dsp = FocusDsp()
    private var player: ExoPlayer? = null
    private var pausedByOutputAt = 0L
    private var errorsInRow = 0
    private var notice = ""

    // Playing as the person sees it: not while a phone call holds the sound.
    val playing: Boolean get() = if (source == "gen") genOn && !genHeld else
        player?.let { it.playWhenReady && it.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE && it.playbackState != Player.STATE_IDLE } ?: false
    val wanted: Boolean get() = if (source == "gen") genOn else player?.playWhenReady ?: false
    val title: String get() = if (source == "gen") genName else current?.name ?: "Deep Tune"
    val subtitle: String get() = listOf(if (source == "gen") genKind else current?.artist.orEmpty(), mode.name).filter { it.isNotEmpty() }.joinToString(" · ")
    val positionMs: Long get() = if (source == "gen") 0 else player?.takeIf { it.mediaItemCount > 0 }?.currentPosition?.coerceAtLeast(0) ?: savedPosition()
    val durationMs: Long get() {
        if (source == "gen") return 0
        val d = player?.duration ?: C.TIME_UNSET
        return if (d != C.TIME_UNSET && d > 0) d else current?.track?.durationMs ?: 0
    }

    private fun savedPosition() = if (prefs.getString("last", null) == queue.current) prefs.getLong("lastPos", 0) else 0

    private fun build(): ExoPlayer {
        val sink = DefaultAudioSink.Builder(app)
            .setAudioProcessors(arrayOf(FocusAudioProcessor(dsp)))
            // Up to a second and a half of finished sound waits in the audio output, so a busy
            // phone does not make the music stutter.
            .setAudioTrackBufferSizeProvider(
                DefaultAudioTrackBufferSizeProvider.Builder().setMinPcmBufferDurationUs(750_000).setMaxPcmBufferDurationUs(1_500_000).build()
            )
            .build()
        return newPlayer(app, sink).also { p ->
            p.setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true
            )
            p.setHandleAudioBecomingNoisy(true)
            p.setWakeMode(C.WAKE_MODE_LOCAL)
            p.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            p.addListener(events)
            player = p
            applySound()
            applyVolume()
        }
    }

    // Songs stream from the file: a minute or two is read ahead, whatever the length of the song.
    private fun newPlayer(ctx: Context, sink: AudioSink): ExoPlayer {
        val renderers = RenderersFactory { h, _, audio, _, _ ->
            arrayOf(MediaCodecAudioRenderer(ctx, MediaCodecSelector.DEFAULT, h, audio, sink))
        }
        return ExoPlayer.Builder(ctx, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(ctx, DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)))
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(60_000, 120_000, 500, 1_000).build())
            .build()
    }

    private val events = object : Player.Listener {
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && item != null) {
                notice = ""
                if (queue.peekNext() == item.mediaId) queue.advance() else queue.jump(item.mediaId)
                handler.post { lineUp() }
                savePlace()
            }
            publish()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady) pausedByOutputAt = 0
            else if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) pausedByOutputAt = System.currentTimeMillis()
            if (!playWhenReady) { stopCue(); savePlace() }
            publish()
        }

        override fun onPlaybackSuppressionReasonChanged(reason: Int) = publish()

        override fun onPlaybackStateChanged(state: Int) {
            // Only with an empty list after this song (for example a filter that was just emptied).
            if (state == Player.STATE_ENDED && source == "folder" && wanted) {
                if (queue.peekNext() == null) pause() else next()
                return
            }
            publish()
        }

        override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) publish()
        }

        override fun onPlayerError(error: PlaybackException) {
            if (source != "folder") return
            val keep = player?.playWhenReady ?: false
            val name = current?.name.orEmpty()
            android.util.Log.w("DeepTune", "song", error)
            errorsInRow++
            if (errorsInRow > 5 || errorsInRow >= queue.size) {
                errorsInRow = 0
                player?.pause()
                player?.clearMediaItems()
                notice = "Không mở được nhạc trong thư mục. Bấm Quét lại hoặc chọn lại thư mục."
                publish()
                rescan(true)
            } else {
                notice = "Bỏ qua bài lỗi: $name"
                queue.advance()?.let { load(it, 0, keep) }
            }
        }
    }

    private fun item(id: String): MediaItem = MediaItem.Builder().setMediaId(id).setUri(songs[id]?.track?.uri).build()

    private fun load(id: String, position: Long, start: Boolean) {
        val p = player ?: build()
        p.setMediaItem(item(id), position)
        lineUp()
        p.prepare()
        p.playWhenReady = start
        savePlace()
        publish()
    }

    // Keeps exactly one song ready behind the current one, so songs follow each other without a gap.
    private fun lineUp() {
        val p = player ?: return
        if (p.mediaItemCount == 0) return
        val i = p.currentMediaItemIndex
        val next = queue.peekNext()?.takeIf { it in songs }
        if (p.mediaItemCount != i + 2 || p.getMediaItemAt(i + 1).mediaId != next) {
            if (p.mediaItemCount > i + 1) p.removeMediaItems(i + 1, p.mediaItemCount)
            if (next != null) p.addMediaItem(item(next))
        }
        if (i > 0) p.removeMediaItems(0, i)
    }

    fun play() {
        if (source == "gen") return playGen()
        if (queue.isEmpty && queue.current == null) { publish(); return }
        notice = ""
        if (timer.done) resetTimer()
        val p = player
        if (p == null || p.mediaItemCount == 0) {
            val id = queue.current?.takeIf { it in songs } ?: queue.first() ?: return
            val at = if (id == queue.current) savedPosition() else 0
            if (id != queue.current) queue.jump(id)
            load(id, at, true)
        } else {
            // After a call took the sound, asking again starts with a fresh request for it.
            if (p.playWhenReady && p.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) p.pause()
            if (p.playbackState == Player.STATE_IDLE) p.prepare()
            p.play()
        }
        PlaybackService.start(app)
        beat()
    }

    fun pause() { if (source == "gen") pauseGen() else player?.pause() }
    fun toggle() { if (playing) pause() else play() }

    fun next() {
        if (source == "gen") { genTurn++; publish(); return }
        queue.advance()?.let { notice = ""; load(it, 0, wanted) }
    }

    fun previous() {
        if (source == "gen") return
        // Like other players: the first press goes back to the start of the song.
        if (positionMs > 4000) seek(0) else queue.back()?.let { notice = ""; load(it, 0, wanted) }
    }

    fun choose(id: String) {
        if (id !in songs || source != "folder") return
        queue.jump(id)
        notice = ""
        if (timer.done) resetTimer()
        load(id, 0, true)
        PlaybackService.start(app)
        beat()
    }

    fun seek(ms: Long) {
        if (source == "gen") return
        val p = player
        val top = durationMs.let { if (it > 0) it - 500 else Long.MAX_VALUE }
        val to = ms.coerceIn(0, top.coerceAtLeast(0))
        if (p != null && p.mediaItemCount > 0) p.seekTo(to)
        else queue.current?.let { prefs.edit().putString("last", it).putLong("lastPos", to).apply(); publish() }
    }

    // Headphones came back: go on only if taking them off is what stopped the music, not long ago.
    fun shouldResumeForHeadphones(): Boolean {
        if (wanted || pausedByOutputAt == 0L) return false
        val fresh = System.currentTimeMillis() - pausedByOutputAt < RESUME_WINDOW_MS
        pausedByOutputAt = 0
        return fresh
    }

    // Closed from the media card, or paused for an hour.
    fun shutDown() {
        savePlace()
        stopCue()
        handler.removeCallbacks(nextBeat)
        player?.release()
        player = null
        stopGen()
        publish()
    }

    // ---------- the built-in music: the page makes the sound, the phone side is looked after here

    private var genOn = false
    private var genHeld = false
    private var genTurn = 0
    private var genName = "Deep Tune"
    private var genKind = ""
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val wakeLock by lazy {
        (app.getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DeepTune:playback").apply { setReferenceCounted(false) }
    }
    private val focus by lazy {
        AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributesCompat.Builder().setUsage(AudioAttributesCompat.USAGE_MEDIA).setContentType(AudioAttributesCompat.CONTENT_TYPE_MUSIC).build()
            )
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    // Another player started: stop, like any music app.
                    AudioManager.AUDIOFOCUS_LOSS -> if (genOn) pauseGen()
                    // A call or a short sound: hold, and come back afterwards.
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (genOn) { genHeld = true; publish() }
                    AudioManager.AUDIOFOCUS_GAIN -> if (genHeld) { genHeld = false; publish() }
                }
            }
            .build()
    }
    private var listening = false
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (genOn && !genHeld) { pauseGen(); pausedByOutputAt = System.currentTimeMillis() }
        }
    }

    private fun playGen() {
        if (!page) return
        notice = ""
        if (timer.done) resetTimer()
        pausedByOutputAt = 0
        genHeld = AudioManagerCompat.requestAudioFocus(audio, focus) == AudioManager.AUDIOFOCUS_REQUEST_FAILED
        genOn = !genHeld
        if (!genOn) { genHeld = false; publish(); return }
        wakeLock.acquire(12 * 60 * 60 * 1000L)
        if (!listening) {
            // Sent by the system only.
            ContextCompat.registerReceiver(app, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_EXPORTED)
            listening = true
        }
        PlaybackService.start(app)
        beat()
        publish()
    }

    private fun pauseGen() {
        stopGen()
        stopCue()
        publish()
    }

    private fun stopGen() {
        if (!genOn) return
        genOn = false
        genHeld = false
        AudioManagerCompat.abandonAudioFocusRequest(audio, focus)
        if (listening) { app.unregisterReceiver(noisy); listening = false }
        if (wakeLock.isHeld) wakeLock.release()
    }

    // The page that composes the built-in music. Without it there is nothing to start.
    private var page = false
    fun pageOpened() { page = true }
    fun pageGone() {
        page = false
        if (source == "gen" && genOn) pauseGen()
    }

    private fun savePlace() {
        val id = queue.current ?: return
        val p = player ?: return
        if (p.mediaItemCount == 0) return
        val at = if (p.currentMediaItem?.mediaId == id) p.currentPosition.coerceAtLeast(0) else 0
        prefs.edit().putString("last", id).putLong("lastPos", at).apply()
    }

    // ---------- timer, volume and cues

    val timer = SessionTimer()
    private var lastBeat = 0L
    private var beats = 0
    private val nextBeat = Runnable { beat() }

    private fun beat() {
        handler.removeCallbacks(nextBeat)
        val now = SystemClock.elapsedRealtime()
        val dt = if (lastBeat == 0L) 0 else now - lastBeat
        if (!wanted) { lastBeat = 0; return }
        lastBeat = now
        handler.postDelayed(nextBeat, TICK_MS)
        if (playing) {
            if (positionMs > 5000) errorsInRow = 0
            when (timer.tick(dt)) {
                SessionTimer.Event.WORK_END -> { applySound(); announce(R.raw.cue_work, .45f) }
                SessionTimer.Event.BREAK_END -> { applySound(); announce(R.raw.cue_brk, 1f) }
                SessionTimer.Event.DONE -> { pause(); publish(); return }
                null -> {}
            }
            if (timer.phase == "count") applyVolume()
        }
        if (++beats % 2 == 0) for (l in listeners.toList()) l.onTick()
        if (beats % 40 == 0) savePlace()
    }

    fun resetTimer() {
        timer.reset(timerKind, work, brk, count)
        stopCue()
        glideTo(1f, 300)
        applySound()
        applyVolume()
    }

    private var level = 1f
    private var levelTo = 1f
    private var levelStep = 0f
    private val glide = object : Runnable {
        override fun run() {
            level = if (level < levelTo) minOf(levelTo, level + levelStep) else maxOf(levelTo, level - levelStep)
            applyVolume()
            if (level != levelTo) handler.postDelayed(this, 40)
        }
    }

    private fun glideTo(to: Float, ms: Int) {
        handler.removeCallbacks(glide)
        levelTo = to
        levelStep = maxOf(.005f, Math.abs(to - level) * 40 / ms)
        glide.run()
    }

    private fun applyVolume() { player?.volume = (volume * level * timer.fade()).coerceIn(0f, 1f) }

    private fun depth() = if (modulate[source]!! && !timer.onBreak) DEPTH[strength[source]!!] * mode.strength else 0f

    private fun applySound() {
        dsp.rate = mode.rate
        dsp.fullBand = band == "full"
        dsp.depth = depth()
        // "auto" is the noise that belongs to a built-in piece; songs from a folder have none.
        val t = if (source == "gen" || texture == "auto") "none" else texture
        if (t == "none") { dsp.textureGain = 0f; dsp.texture = null }
        else if (dsp.texture?.name == t) dsp.textureGain = noise * .3f * dsp.texture!!.level
        else worker.execute {
            val made = FocusDsp.Texture.make(t)
            handler.post { if (source == "folder" && texture == t && made != null) { dsp.texture = made; dsp.textureGain = noise * .3f * made.level } }
        }
    }

    private var cue: MediaPlayer? = null

    // Lower the music, speak (the user's own recordings), then bring the music to the next level.
    private fun announce(res: Int, after: Float) {
        stopCue()
        glideTo(.2f, 300)
        val end = Runnable { stopCue(); glideTo(after, 1500) }
        try {
            val m = MediaPlayer.create(
                app, res,
                android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build(), 0
            )
            cue = m
            cueAfter = after
            val v = (volume * 1.3f).coerceIn(.2f, 1f)
            m.setVolume(v, v)
            m.setOnCompletionListener { handler.postDelayed({ if (cue === m) end.run() }, 200) }
            handler.postDelayed({ if (cue === m) try { m.start() } catch (_: Exception) { end.run() } }, 400)
        } catch (_: Exception) { end.run() }
        publish()
    }

    private var cueAfter = 1f

    private fun stopCue() {
        val m = cue ?: return
        cue = null
        try { m.release() } catch (_: Exception) {}
        glideTo(cueAfter, 300)
    }

    // ---------- commands from the page

    fun command(name: String, arg: String) {
        when (name) {
            "toggle" -> toggle()
            "play" -> play()
            "pause" -> pause()
            "next" -> next()
            "prev" -> previous()
            "choose" -> choose(arg)
            "seek" -> arg.toLongOrNull()?.let { seek(it) }
            "rescan" -> { notice = ""; rescan(true) }
            "shuffle" -> { queue.changeShuffle(!queue.shuffle); lineUp() }
            "one" -> { repeatOne = !repeatOne; player?.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF }
            "filter" -> { own().put("filter", arg); applyFilter() }
            "source" -> { notice = ""; preferred = if (arg == "folder") "folder" else "gen"; if (preferred == "folder" && problem.isNotEmpty()) rescan(true); chooseSource() }
            "gen" -> JSONObject(arg).let { genName = it.optString("name", "Deep Tune"); genKind = it.optString("kind") }
            "fav" -> {
                val id = arg.ifEmpty { queue.current.orEmpty() }
                if (id.isNotEmpty() && !favourites.remove(id)) favourites.add(id)
                prefs.edit().putString("fav", JSONArray(favourites).toString()).apply()
                if (filter == "fav") applyFilter()
                publishLibrary()
            }
            "rename" -> rename(JSONObject(arg))
            "mode" -> if (arg in Modes.all) {
                modeKey = arg
                resetTimer()
                applyFilter()
                // The new mode has its own songs: go straight to them.
                if (source == "folder" && queue.current?.let { queue.contains(it) } != true) queue.first()?.let {
                    queue.jump(it)
                    if (player != null) load(it, 0, wanted)
                }
            }
            "timer" -> { own().put("tm", if (arg in KINDS) arg else "none"); resetTimer() }
            "minutes" -> { minutes(JSONObject(arg)); resetTimer() }
            "mod" -> { modulate[source] = !modulate[source]!!; applySound() }
            "nel" -> { strength[source] = (arg.toIntOrNull() ?: 0).coerceIn(0, 2); applySound() }
            "band" -> { band = arg; applySound() }
            "tex" -> { texture = arg; applySound() }
            "noise" -> { noise = (arg.toFloatOrNull() ?: noise).coerceIn(0f, 1f); applySound() }
            "vol" -> { volume = (arg.toFloatOrNull() ?: volume).coerceIn(0f, 1f); applyVolume(); saveSettings(); return }
            "import" -> importOld(JSONObject(arg))
        }
        saveSettings()
        publish()
    }

    private fun minutes(o: JSONObject) {
        val m = own()
        if (o.has("work")) m.put("work", o.optInt("work", work).coerceIn(5, 180))
        if (o.has("brk")) m.put("brk", o.optInt("brk", brk).coerceIn(1, 60))
        if (o.has("count")) m.put("count", o.optInt("count", count).coerceIn(5, 600))
    }

    private fun rename(o: JSONObject) {
        val id = o.optString("id")
        val s = songs[id] ?: return
        val name = o.optString("name").trim().take(120)
        if (name.isEmpty() || name == s.original) renamed.remove(id) else renamed[id] = name
        prefs.edit().putString("names", JSONObject(renamed as Map<*, *>).toString()).apply()
        show(tracks, arrange(tracks, renamed))
    }

    // Mode, timer and background noise from version 1.0.6, which kept them inside the page.
    private fun importOld(o: JSONObject) {
        if (prefs.getBoolean("imported", false)) return
        prefs.edit().putBoolean("imported", true).apply()
        val key = o.optString("mode").takeIf { it in Modes.all } ?: return
        modeKey = key
        // 35 and 5 minutes were the old suggestion for Deep Work, not a choice.
        if (key != "deep" || o.optInt("work") != 35 || o.optInt("brk") != 5 || o.optString("tm") != "interval") {
            o.optString("tm").takeIf { it in KINDS }?.let { own().put("tm", it) }
            minutes(o)
        }
        noise = o.optDouble("noise", noise.toDouble()).toFloat().coerceIn(0f, 1f)
        o.optString("tex").takeIf { it in setOf("auto", "none", "pink", "brown", "rain", "ocean", "vinyl") }?.let { texture = it }
        o.optString("band").takeIf { it == "full" }?.let { band = it }
        modulate["gen"] = o.optBoolean("mod", true)
        strength["gen"] = o.optInt("nel", 1).coerceIn(0, 2)
        resetTimer()
    }

    // ---------- what the page sees; both texts may be read from any thread

    @Volatile var stateJson = "{}"
        private set
    @Volatile var libraryJson = "{\"songs\":[],\"dirs\":[]}"
        private set

    private var publishing = false

    fun publish() {
        if (publishing) return
        publishing = true
        handler.post {
            publishing = false
            stateJson = state().toString()
            for (l in listeners.toList()) l.onState()
        }
    }

    private fun state(): JSONObject {
        val s = current
        return JSONObject()
            .put("folder", folderName).put("hasFolder", folder.isNotEmpty()).put("problem", problem).put("source", source).put("preferred", preferred).put("scanning", scanning).put("notice", notice)
            .put("id", s?.track?.id ?: "").put("name", s?.name ?: "").put("artist", s?.artist ?: "")
            .put("fav", s != null && s.track.id in favourites)
            .put("playing", playing).put("total", tracks.size).put("queue", queue.size)
            .put("shuffle", queue.shuffle).put("one", repeatOne).put("filter", filter)
            .put("mode", modeKey).put("g", mode.group).put("rate", mode.rate.toDouble()).put("depth", depth().toDouble()).put("onBreak", timer.onBreak).put("genTurn", genTurn)
            .put("mod", modulate[source]!!).put("nel", strength[source]!!).put("band", band).put("vol", volume.toDouble()).put("noise", noise.toDouble()).put("tex", texture)
            .put("tm", timerKind).put("work", work).put("brk", brk).put("count", count).put("imported", prefs.getBoolean("imported", false))
            .put("t", tick())
    }

    // Position, length and timer; sent twice a second while the page is on screen.
    fun tick(): JSONObject = JSONObject()
        .put("pos", positionMs).put("dur", durationMs).put("phase", timer.phase).put("left", timer.leftMs).put("el", timer.elapsedMs).put("done", timer.done)
        .put("lvl", (levelTo * timer.fade()).toDouble())

    private fun publishLibrary() {
        val a = JSONArray()
        for (s in sorted) a.put(
            JSONArray().put(s.track.id).put(s.name).put(s.artist).put(s.track.durationMs / 1000).put(s.track.dir)
                .put(if (s.track.id in favourites) 1 else 0).put(if (s.name != s.original) s.original else "")
        )
        libraryJson = JSONObject().put("songs", a).put("dirs", JSONArray(dirs.sortedWith(Library.byName()))).toString()
        for (l in listeners.toList()) l.onLibrary()
    }

    init {
        if (prefs.getBoolean("shuffle", false)) queue.changeShuffle(true)
        timer.reset(timerKind, work, brk, count)
        if (folder.isNotEmpty()) {
            tracks = library.load()
            // Not known to be empty until it has been looked at.
            scanning = tracks.isEmpty()
            queue.restore(prefs.getString("last", null)?.takeIf { l -> tracks.any { it.id == l } })
            show(tracks, arrange(tracks, renamed))
            if (queue.shuffle) queue.changeShuffle(true)
        }
        chooseSource()
        applySound()
        stateJson = state().toString()
    }
}

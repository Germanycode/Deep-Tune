package io.github.germanycode.deeptune

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

// The system side of the player. While music plays (and for an hour after a pause) it keeps a
// media notification and an active MediaSession, which is what Android and HyperOS use for the
// media card in the notification shade, the lock screen controls and the island around the camera.
// The Engine plays the songs and looks after audio focus; buttons here are passed on to it.
class PlaybackService : Service(), Engine.Listener {

    companion object {
        private const val ACTION_CMD = "io.github.germanycode.deeptune.CMD"
        private const val EXTRA_CMD = "cmd"
        private const val CHANNEL = "playback"
        private const val NOTIFICATION_ID = 1
        private const val PAUSED_TIMEOUT_MS = 60 * 60 * 1000L

        private var instance: PlaybackService? = null

        fun start(ctx: Context) {
            if (instance != null) return
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, PlaybackService::class.java))
            } catch (e: Exception) {
                // Android can refuse to start the player while the app is in the background.
                android.util.Log.w("DeepTune", "player service", e)
            }
        }
    }

    private lateinit var engine: Engine
    private lateinit var session: MediaSessionCompat
    private lateinit var audio: AudioManager
    private var foreground = false
    private var card = ""
    private var waiting = false
    private val covers = HashMap<String, Bitmap>()
    private val handler = Handler(Looper.getMainLooper())
    private val pausedTimeout = Runnable { close() }

    // The notification buttons.
    private val buttons = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getStringExtra(EXTRA_CMD)) {
                "play" -> engine.play()
                "pause" -> engine.pause()
                "next" -> engine.next()
                "prev" -> engine.previous()
                "stop" -> close()
            }
        }
    }

    // Headphones: like Spotify, the player pauses the moment the sound would move to the
    // loudspeaker (AirPods taken out or disconnected, a cable pulled). When the headphones come
    // back within half an hour the music starts again by itself.
    // Ear-detection play/pause from AirPods arrives as media buttons on the MediaSession below.
    private val resumeOnHeadphones = Runnable { if (!engine.playing) engine.play() }
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            if (added.none { it.isSink && isHeadphones(it.type) }) return
            // Give Bluetooth a moment to take the audio route before the music starts.
            if (engine.shouldResumeForHeadphones()) handler.postDelayed(resumeOnHeadphones, 1200)
        }
    }

    private fun isHeadphones(type: Int) = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET,
        26 /* TYPE_BLE_HEADSET */, 27 /* TYPE_BLE_SPEAKER */ -> true
        else -> false
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        engine = Engine.get(this)
        audio = getSystemService(AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Trình phát nhạc", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
        }
        session = MediaSessionCompat(this, "DeepTune").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = engine.play()
                override fun onPause() = engine.pause()
                override fun onSkipToNext() = engine.next()
                override fun onSkipToPrevious() = engine.previous()
                override fun onSeekTo(pos: Long) = engine.seek(pos)
                override fun onStop() = close()
            })
            setSessionActivity(openIntent())
            isActive = true
        }
        ContextCompat.registerReceiver(this, buttons, IntentFilter(ACTION_CMD), ContextCompat.RECEIVER_NOT_EXPORTED)
        audio.registerAudioDeviceCallback(deviceCallback, handler)
        engine.add(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        refresh()
        onState()
        return START_NOT_STICKY
    }

    override fun onState() {
        val playing = engine.playing
        if (playing) {
            handler.removeCallbacks(resumeOnHeadphones)
            handler.removeCallbacks(pausedTimeout)
            waiting = false
        } else if (!waiting) {
            waiting = true
            handler.postDelayed(pausedTimeout, PAUSED_TIMEOUT_MS)
        }
        refresh()
    }

    private fun close() {
        engine.shutDown()
        stopSelf()
    }

    // Swiped away from the recent apps: songs that are playing go on. The built-in music leaves with
    // its page, and a paused player closes.
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!engine.wanted || engine.source == "gen") close()
    }

    private fun refresh() {
        val playing = engine.playing
        val songs = engine.source == "folder"
        val name = engine.title
        val sub = engine.subtitle
        val cover = cover(engine.mode.group)
        val length = engine.durationMs

        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_STOP or
                        // The built-in music has no previous piece and no position to go to.
                        (if (songs) PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_SEEK_TO else 0L)
                )
                .setState(
                    if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                    if (songs) engine.positionMs else PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, if (playing) 1f else 0f
                )
                .build()
        )

        // Volume, timer and list changes do not touch the card, so it is not drawn again for them.
        val now = "$name|$sub|${engine.mode.group}|$length|$playing|$songs"
        if (now == card && foreground) return
        card = now

        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, name)
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_TITLE, name)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, sub)
                .putString(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, sub)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, "Deep Tune")
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, if (length > 0) length else -1)
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, cover)
                .build()
        )

        val toggle = if (playing)
            NotificationCompat.Action(R.drawable.ic_pause, "Tạm dừng", button("pause", 1))
        else
            NotificationCompat.Action(R.drawable.ic_play, "Phát", button("play", 2))

        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setLargeIcon(cover)
            .setContentTitle(name)
            .setContentText(sub)
            .setSubText(if (playing) "Đang phát" else "Đã tạm dừng")
            .setContentIntent(openIntent())
            .setDeleteIntent(button("stop", 5))
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setOngoing(playing)
            .setShowWhen(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (songs) builder.addAction(R.drawable.ic_prev, "Bài trước", button("prev", 6))
        val notification = builder
            .addAction(toggle)
            .addAction(R.drawable.ic_next, "Bài khác", button("next", 3))
            .addAction(R.drawable.ic_close, "Tắt", button("stop", 4))
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(*(if (songs) intArrayOf(0, 1, 2) else intArrayOf(0, 1)))
                    .setShowCancelButton(true)
                    .setCancelButtonIntent(button("stop", 4))
            )
            .build()

        if (!foreground) {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            foreground = true
        } else {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
        }
    }

    // The cover: five glowing bars in the two colours of the mode.
    private fun cover(group: String): Bitmap = covers.getOrPut(group) {
        val (a, b) = when (group) {
            "relax" -> 0xFF3FD0BC.toInt() to 0xFF62A8FF.toInt()
            "med" -> 0xFFBEA1FF.toInt() to 0xFFFF8FCF.toInt()
            "sleep" -> 0xFF8C9EFF.toInt() to 0xFFA678FF.toInt()
            else -> 0xFFFF7A50.toInt() to 0xFFFFBD4A.toInt()
        }
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFF06080F.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(256f, 256f, 330f, (a and 0xFFFFFF) or 0x66000000, 0x0006080F, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 512f, 512f, p)
        p.shader = LinearGradient(0f, 80f, 0f, 432f, intArrayOf(b, a, b), null, Shader.TileMode.CLAMP)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 26f
        p.strokeCap = Paint.Cap.ROUND
        for ((x, h) in listOf(96f to 40f, 176f to 110f, 256f to 170f, 336f to 120f, 416f to 46f)) c.drawLine(x, 256 - h, x, 256 + h, p)
        bmp
    }

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun button(cmd: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        this, code,
        Intent(ACTION_CMD).setPackage(packageName).putExtra(EXTRA_CMD, cmd),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    override fun onDestroy() {
        instance = null
        engine.remove(this)
        handler.removeCallbacksAndMessages(null)
        audio.unregisterAudioDeviceCallback(deviceCallback)
        unregisterReceiver(buttons)
        engine.shutDown()
        session.isActive = false
        session.release()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}

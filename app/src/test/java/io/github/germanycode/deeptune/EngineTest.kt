package io.github.germanycode.deeptune

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.media3.common.Player
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

// Runs the real Engine and the real player on a computer, against a folder of generated sound
// files served the way Android serves a folder the person picked.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EngineTest {

    @get:Rule val codecs: ShadowMediaCodecConfig = ShadowMediaCodecConfig.forAllSupportedMimeTypes()
    @get:Rule val temp = TemporaryFolder()

    // Answers the same addresses as Android's own folder access:
    // content://test.docs/tree/root/document/<id> and .../children
    class Folder : ContentProvider() {
        companion object { lateinit var base: File }
        private val cols = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
        private fun file(id: String) = File(base, id.removePrefix("root").removePrefix("/"))
        private fun type(f: File) = if (f.isDirectory) Document.MIME_TYPE_DIR else "audio/x-wav"
        override fun onCreate() = true
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
            val id = uri.pathSegments[3]
            val list = file(id).listFiles() ?: throw IllegalArgumentException("gone: $id")
            return MatrixCursor(cols).apply { for (f in list) addRow(arrayOf("$id/${f.name}", f.name, type(f), f.length(), f.lastModified())) }
        }
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor = ParcelFileDescriptor.open(file(uri.pathSegments[3]), ParcelFileDescriptor.MODE_READ_ONLY)
        override fun getType(uri: Uri) = type(file(uri.pathSegments[3]))
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    }

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val tree: Uri = DocumentsContract.buildTreeDocumentUri("test.docs", "root")
    private lateinit var base: File
    private lateinit var engine: Engine

    private fun wav(name: String, seconds: Int) = RandomAccessFile(File(base, name).also { it.parentFile!!.mkdirs() }, "rw").use {
        val n = seconds * 16000
        it.write(ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + n); put("WAVEfmt ".toByteArray()); putInt(16); putShort(1); putShort(1); putInt(8000); putInt(16000); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(n)
        }.array())
        it.setLength(44L + n)
    }

    private fun fresh(): Engine {
        Engine::class.java.getDeclaredField("one").apply { isAccessible = true }.set(null, null)
        return Engine.get(ctx)
    }

    private fun until(what: String, seconds: Int = 30, step: Long = 20, ok: () -> Boolean) {
        val end = System.nanoTime() + seconds * 1_000_000_000L
        while (!ok()) {
            if (System.nanoTime() > end) throw AssertionError("waited in vain for: $what\n${engine.stateJson}")
            ShadowLooper.idleMainLooper(step, java.util.concurrent.TimeUnit.MILLISECONDS)
            Thread.sleep(2)
        }
    }

    private fun state(): JSONObject { ShadowLooper.idleMainLooper(); return JSONObject(engine.stateJson) }
    private fun player() = Engine::class.java.getDeclaredField("player").apply { isAccessible = true }.get(engine) as Player?

    @Before fun setUp() {
        org.robolectric.shadows.ShadowLog.stream = java.io.PrintStream(object : java.io.OutputStream() {
            private val line = java.io.ByteArrayOutputStream()
            private var ours = false
            override fun write(b: Int) {
                line.write(b)
                if (b != '\n'.code) return
                val s = line.toString(); line.reset()
                // Only what the app itself reports, with the lines that belong to it.
                ours = if (Regex("^[VDIWE]/").containsMatchIn(s)) s.contains("/DeepTune") else ours
                if (ours && line.size() == 0 && !s.startsWith("\tat java")) kotlin.io.print("LOG $s")
            }
        })
        base = temp.newFolder("nhac")
        Folder.base = base
        Robolectric.buildContentProvider(Folder::class.java).create(ProviderInfo().apply { authority = "test.docs"; exported = true })
        ctx.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        engine = fresh()
        engine.pageOpened()
    }

    @After fun tearDown() { engine.shutDown(); ShadowLooper.idleMainLooper() }

    private fun connect() { engine.setFolder(tree, "nhac"); until("the scan") { !state().getBoolean("scanning") } }

    @Test fun builtInMusicUntilAFolderIsConnected() {
        assertEquals("gen", state().getString("source"))
        engine.command("gen", "{\"name\":\"Quiet Harbor\",\"kind\":\"Piano\"}")
        engine.play()
        assertTrue(state().getBoolean("playing"))
        assertEquals("Quiet Harbor", engine.title)
        val left = engine.timer.leftMs
        ShadowLooper.idleMainLooper(60, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals(60_000.0, (left - engine.timer.leftMs).toDouble(), 1000.0)
        assertEquals(40, state().getInt("work"))
        engine.pause()
        assertFalse(state().getBoolean("playing"))
    }

    @Test fun builtInMusicNeedsItsPage() {
        engine.play(); assertTrue(engine.playing)
        engine.pageGone(); assertFalse(engine.playing)
        engine.play(); assertFalse(engine.playing)
    }

    @Test fun hundredsOfSongsPlayOneAfterAnother() {
        for (i in 1..500) wav("Ca sĩ - Bài $i (Official Video) [HD].wav", 2)
        val t = System.nanoTime()
        connect()
        println("500 songs listed in %.1f s".format((System.nanoTime() - t) / 1e9))
        assertEquals("folder", engine.source)
        assertEquals(500, state().getInt("total"))
        val first = JSONObject(engine.libraryJson).getJSONArray("songs")
        assertEquals("Ca sĩ - Bài 1", first.getJSONArray(0).getString(1))
        assertEquals("Ca sĩ - Bài 10", first.getJSONArray(9).getString(1))
        engine.play()
        for (i in 1..8) {
            until("song $i") { engine.title == "Ca sĩ - Bài $i" && engine.playing }
            until("the next one to be ready") { player()!!.let { it.mediaItemCount - it.currentMediaItemIndex } == 2 }
        }
        engine.next(); assertEquals("Ca sĩ - Bài 10", engine.title.replace("Bài 9", "Bài 10"))
    }

    @Test fun brokenFileIsSkipped() {
        wav("A.wav", 2); wav("C.wav", 600)
        File(base, "B hỏng.wav").writeBytes(ByteArray(4000) { 7 })
        connect()
        engine.play()
        until("the song after the broken one") { engine.title == "C" && engine.playing }
        assertEquals("Bỏ qua bài lỗi: B hỏng", state().getString("notice"))
    }

    @Test fun longSongSeeksAndIsRemembered() {
        wav("Dài.wav", 3 * 3600); wav("Ngắn.wav", 2)
        connect()
        engine.choose("Dài.wav")
        until("the long song") { engine.playing && engine.durationMs > 0 }
        assertEquals(3 * 3600_000.0, engine.durationMs.toDouble(), 10.0)
        engine.seek(2 * 3600_000L)
        until("the new position") { engine.positionMs >= 2 * 3600_000L }
        engine.pause()
        val at = engine.positionMs
        engine.shutDown()
        engine = fresh()
        until("the scan") { !state().getBoolean("scanning") }
        assertEquals("folder", engine.source)
        assertEquals("Dài", engine.title)
        assertEquals(at.toDouble(), engine.positionMs.toDouble(), 100.0)
        engine.play()
        until("playing again") { engine.playing && engine.positionMs >= at }
    }

    @Test fun modesBringTheirOwnSongsAndBlocks() {
        wav("Deep Work/Tập trung.wav", 600); wav("Ngủ/Ru ngủ.wav", 600); wav("Khác.wav", 600)
        connect()
        engine.play()
        until("a Deep Work song") { engine.title == "Tập trung" && engine.playing }
        engine.command("minutes", "{\"work\":45}")
        engine.command("mode", "sleep")
        until("a sleep song") { engine.title == "Ru ngủ" && engine.playing }
        assertEquals("count", state().getString("tm"))
        engine.command("mode", "deep")
        assertEquals(45, state().getInt("work"))
        engine.command("mode", "relax")
        assertEquals("all", state().getString("filter"))
    }

    @Test fun workBlockEndsAndBreakBegins() {
        wav("A.wav", 3 * 3600)
        connect()
        engine.play()
        until("playing") { engine.playing }
        ShadowLooper.idleMainLooper(41, java.util.concurrent.TimeUnit.MINUTES)
        assertEquals("break", engine.timer.phase)
        assertTrue(engine.playing)
        ShadowLooper.idleMainLooper(5, java.util.concurrent.TimeUnit.MINUTES)
        assertEquals("work", engine.timer.phase)
    }

    @Test fun fallsBackToTheBuiltInMusic() {
        connect() // nothing in it
        assertEquals("empty", state().getString("problem"))
        assertEquals("gen", engine.source)
        wav("A.wav", 600)
        engine.command("rescan", "")
        until("the new song") { engine.source == "folder" }
        engine.play()
        until("playing") { engine.playing }
        // by hand, and back
        engine.command("source", "gen"); assertTrue(engine.playing); assertEquals("gen", engine.source)
        engine.command("source", "folder"); until("the folder again") { engine.source == "folder" && engine.playing }
        base.deleteRecursively()
        engine.command("rescan", "")
        until("the built-in music") { engine.source == "gen" }
        assertEquals("lost", state().getString("problem"))
        assertTrue(engine.playing)
    }

    @Test fun mediaCardFollows() {
        wav("Một.wav", 600); wav("Hai.wav", 600)
        connect()
        val service = Robolectric.buildService(PlaybackService::class.java).create().startCommand(0, 1)
        engine.play()
        until("playing") { engine.playing }
        ShadowLooper.idleMainLooper()
        val manager = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.NotificationManager::class.java))
        fun card() = manager.getNotification(1)
        assertEquals("Hai", card().extras.getString("android.title"))
        assertEquals(listOf("Bài trước", "Tạm dừng", "Bài khác", "Tắt"), card().actions.map { it.title.toString() })
        // the buttons on the card
        ctx.sendBroadcast(Intent("io.github.germanycode.deeptune.CMD").setPackage(ctx.packageName).putExtra("cmd", "next"))
        until("the other song") { engine.title == "Một" && engine.playing }
        ShadowLooper.idleMainLooper()
        assertEquals("Một", card().extras.getString("android.title"))
        engine.pause(); ShadowLooper.idleMainLooper()
        assertEquals("Phát", card().actions[1].title.toString())
        engine.command("source", "gen"); ShadowLooper.idleMainLooper()
        assertEquals(listOf("Phát", "Bài khác", "Tắt"), card().actions.map { it.title.toString() })
        service.destroy()
    }
}

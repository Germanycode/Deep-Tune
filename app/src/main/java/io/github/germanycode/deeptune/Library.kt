package io.github.germanycode.deeptune

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Collator
import java.util.Locale

// One song file. "id" is its path inside the chosen folder, so favourites and edited names stay
// with a song when the folder is moved or picked again. "title" and "artist" are what the file
// itself says; the short name on the screen is worked out from them.
class Track(
    val id: String, val uri: String, val dir: String, val file: String,
    val size: Long, val modified: Long,
    val title: String = "", val artist: String = "", val durationMs: Long = 0, val read: Boolean = false
) {
    fun sameFile(o: Track) = size == o.size && modified == o.modified
    fun with(uri: String) = Track(id, uri, dir, file, size, modified, title, artist, durationMs, read)
}

// Finds the songs in the folder. Only names and the first kilobytes of new files are read, and the
// result is kept, so the list shows at once the next time the app opens.
class Library(private val ctx: Context) {

    private val store = File(ctx.filesDir, "library.json")

    class Lost(why: Throwable? = null) : Exception(why)

    fun load(): List<Track> = try {
        val a = JSONArray(store.readText())
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            Track(
                o.getString("i"), o.getString("u"), o.getString("d"), o.getString("f"), o.getLong("s"), o.getLong("m"),
                o.optString("t"), o.optString("a"), o.optLong("l"), o.optBoolean("r")
            )
        }
    } catch (_: Exception) { emptyList() }

    fun save(tracks: List<Track>) {
        val a = JSONArray()
        for (t in tracks) a.put(
            JSONObject().put("i", t.id).put("u", t.uri).put("d", t.dir).put("f", t.file).put("s", t.size).put("m", t.modified)
                .put("t", t.title).put("a", t.artist).put("l", t.durationMs).put("r", t.read)
        )
        try {
            val tmp = File(store.path + ".tmp")
            tmp.writeText(a.toString())
            tmp.renameTo(store)
        } catch (_: Exception) {}
    }

    // Runs on a background thread. "progress" gets the list as soon as the names are known and
    // again while the details of new files come in.
    fun scan(root: Uri, known: List<Track>, stopped: () -> Boolean, progress: (List<Track>, Boolean) -> Unit) {
        val old = known.associateBy { it.id }
        val found = LinkedHashMap<String, Track>()
        val queue = ArrayDeque<Triple<String, String, Int>>()
        queue.add(Triple(DocumentsContract.getTreeDocumentId(root), "", 0))
        while (queue.isNotEmpty()) {
            if (stopped()) return
            val (doc, dir, depth) = queue.removeFirst()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(root, doc)
            val cursor = try {
                ctx.contentResolver.query(
                    children,
                    arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED),
                    null, null, null
                )
            } catch (e: Exception) { if (depth == 0) throw Lost(e) else null }
            if (cursor == null) { if (depth == 0) throw Lost() else continue }
            cursor.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    if (name.startsWith(".")) continue
                    val path = if (dir.isEmpty()) name else "$dir/$name"
                    if (mime == Document.MIME_TYPE_DIR) { if (depth < 6) queue.add(Triple(id, path, depth + 1)); continue }
                    if (!isSong(name, mime)) continue
                    val t = Track(path, DocumentsContract.buildDocumentUriUsingTree(root, id).toString(), dir, name, if (c.isNull(3)) 0 else c.getLong(3), if (c.isNull(4)) 0 else c.getLong(4))
                    val o = old[path]
                    found[path] = if (o != null && o.read && o.sameFile(t)) o.with(t.uri) else t
                }
            }
        }
        val missing = found.values.filter { !it.read }.map { it.id }
        progress(found.values.toList(), missing.isEmpty())
        for ((n, id) in missing.withIndex()) {
            if (stopped()) return
            found[id] = details(found.getValue(id))
            if (n + 1 == missing.size || (n + 1) % 60 == 0) progress(found.values.toList(), n + 1 == missing.size)
        }
    }

    private fun details(t: Track): Track {
        val uri = Uri.parse(t.uri)
        var title = ""
        var artist = ""
        var ms = 0L
        if (t.file.endsWith(".mp3", true)) {
            try {
                ctx.contentResolver.openInputStream(uri)?.use {
                    val i = Mp3Head.read(it, t.size)
                    title = i.title; artist = i.artist; ms = i.durationMs
                }
            } catch (_: Exception) {}
        }
        if (ms <= 0) slowDetails(ctx.contentResolver, uri)?.let {
            if (title.isEmpty()) title = it.first
            if (artist.isEmpty()) artist = it.second
            ms = it.third
        }
        return Track(t.id, t.uri, t.dir, t.file, t.size, t.modified, title, artist, ms, true)
    }

    private fun slowDetails(cr: ContentResolver, uri: Uri): Triple<String, String, Long>? {
        val r = MediaMetadataRetriever()
        return try {
            cr.openFileDescriptor(uri, "r")?.use { r.setDataSource(it.fileDescriptor) } ?: return null
            Triple(
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty(),
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty(),
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            )
        } catch (_: Exception) { null } finally { try { r.release() } catch (_: Exception) {} }
    }

    companion object {
        private val TYPES = setOf("mp3", "m4a", "aac", "ogg", "oga", "opus", "flac", "wav", "mka", "webm", "mp4")
        private val LISTS = setOf("m3u", "m3u8", "pls", "mid", "midi")

        fun isSong(name: String, mime: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in TYPES || (mime.startsWith("audio/") && ext !in LISTS)
        }

        // Alphabetical the Vietnamese way, with "Bài 2" before "Bài 10".
        fun byName(): Comparator<String> {
            val c = Collator.getInstance(Locale("vi"))
            val keys = HashMap<String, java.text.CollationKey>()
            fun key(s: String) = keys.getOrPut(s) { c.getCollationKey(Regex("\\d{1,9}").replace(s) { it.value.padStart(9, '0') }) }
            return Comparator { a, b -> key(a).compareTo(key(b)) }
        }
    }
}

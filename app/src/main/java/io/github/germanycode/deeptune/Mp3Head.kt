package io.github.germanycode.deeptune

import java.io.InputStream

// Reads the song name, artist and length from the first few kilobytes of an MP3, so that
// a folder with hundreds of long files is listed without opening any of them fully.
object Mp3Head {

    class Info(val title: String, val artist: String, val durationMs: Long)

    private const val MAX_TEXT = 128 * 1024

    fun read(input: InputStream, fileSize: Long): Info {
        var title = ""
        var artist = ""
        var tagEnd = 0L
        var head = input.readUpTo(10)
        if (head.size == 10 && head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte()) {
            val version = head[3].toInt()
            val flags = head[5].toInt()
            val size = syncsafe(head, 6)
            tagEnd = 10L + size + if (flags and 0x10 != 0) 10 else 0
            var tag = input.readUpTo(minOf(size, MAX_TEXT))
            input.skipAll(tagEnd - 10 - tag.size)
            if (flags and 0x80 != 0 && version < 4) tag = unsync(tag)
            val texts = frames(tag, version, flags)
            title = texts["TIT2"] ?: texts["TT2"] ?: ""
            artist = texts["TPE1"] ?: texts["TP1"] ?: ""
            head = ByteArray(0)
        }
        val audio = head + input.readUpTo(8192)
        return Info(title.trim(), artist.trim(), duration(audio, fileSize - tagEnd))
    }

    private fun frames(tag: ByteArray, version: Int, flags: Int): Map<String, String> {
        val out = HashMap<String, String>()
        val idLen = if (version == 2) 3 else 4
        val headLen = if (version == 2) 6 else 10
        var p = 0
        if (flags and 0x40 != 0 && version >= 3 && tag.size >= 4) {
            p = if (version == 4) syncsafe(tag, 0) else be32(tag, 0) + 4
        }
        while (p >= 0 && p + headLen <= tag.size) {
            if (tag[p].toInt() == 0) break
            val id = String(tag, p, idLen, Charsets.ISO_8859_1)
            val size = when (version) {
                2 -> (u(tag, p + 3) shl 16) or (u(tag, p + 4) shl 8) or u(tag, p + 5)
                4 -> syncsafe(tag, p + 4)
                else -> be32(tag, p + 4)
            }
            val start = p + headLen
            if (size <= 0 || size > tag.size - start) break
            if (id[0] == 'T') out[id] = text(tag, start, size)
            p = start + size
        }
        return out
    }

    private fun text(b: ByteArray, start: Int, size: Int): String {
        val from = start + 1
        val n = size - 1
        if (n <= 0) return ""
        val cs = when (b[start].toInt()) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }
        // UTF-16 without a byte order mark is little endian in practice.
        val bom = n >= 2 && ((u(b, from) == 0xFF && u(b, from + 1) == 0xFE) || (u(b, from) == 0xFE && u(b, from + 1) == 0xFF))
        val s = String(b, from, n, if (cs == Charsets.UTF_16 && !bom) Charsets.UTF_16LE else cs)
        return s.substringBefore('\u0000')
    }

    private val BITRATE_V1 = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0)
    private val BITRATE_V2 = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0)
    private val RATE = intArrayOf(44100, 48000, 32000, 0)

    private fun duration(b: ByteArray, audioBytes: Long): Long {
        var i = 0
        while (i + 4 < b.size) {
            if (u(b, i) == 0xFF && u(b, i + 1) and 0xE0 == 0xE0) {
                val ver = (u(b, i + 1) shr 3) and 3 // 3 = MPEG1, 2 = MPEG2, 0 = MPEG2.5
                val layer = (u(b, i + 1) shr 1) and 3 // 1 = layer III
                val br = (if (ver == 3) BITRATE_V1 else BITRATE_V2)[u(b, i + 2) shr 4]
                val sr = RATE[(u(b, i + 2) shr 2) and 3] / (if (ver == 3) 1 else if (ver == 2) 2 else 4)
                if (ver != 1 && layer == 1 && br > 0 && sr > 0) {
                    val perFrame = if (ver == 3) 1152 else 576
                    val mono = u(b, i + 3) shr 6 == 3
                    val x = i + 4 + (if (ver == 3) (if (mono) 17 else 32) else (if (mono) 9 else 17))
                    if (x + 12 <= b.size) {
                        val mark = String(b, x, 4, Charsets.ISO_8859_1)
                        if ((mark == "Xing" || mark == "Info") && u(b, x + 7) and 1 == 1) {
                            val frames = be32(b, x + 8).toLong() and 0xFFFFFFFFL
                            if (frames > 0) return frames * perFrame * 1000 / sr
                        }
                    }
                    return audioBytes.coerceAtLeast(0) * 8 / br
                }
            }
            i++
        }
        return 0
    }

    private fun u(b: ByteArray, i: Int) = b[i].toInt() and 0xFF
    private fun be32(b: ByteArray, i: Int) = (u(b, i) shl 24) or (u(b, i + 1) shl 16) or (u(b, i + 2) shl 8) or u(b, i + 3)
    private fun syncsafe(b: ByteArray, i: Int) =
        ((u(b, i) and 0x7F) shl 21) or ((u(b, i + 1) and 0x7F) shl 14) or ((u(b, i + 2) and 0x7F) shl 7) or (u(b, i + 3) and 0x7F)

    private fun unsync(b: ByteArray): ByteArray {
        val out = ByteArray(b.size)
        var n = 0
        var i = 0
        while (i < b.size) {
            out[n++] = b[i]
            if (u(b, i) == 0xFF && i + 1 < b.size && b[i + 1].toInt() == 0) i++
            i++
        }
        return out.copyOf(n)
    }

    private fun InputStream.readUpTo(n: Int): ByteArray {
        val b = ByteArray(n)
        var got = 0
        while (got < n) {
            val r = read(b, got, n - got)
            if (r < 0) break
            got += r
        }
        return if (got == n) b else b.copyOf(got)
    }

    private fun InputStream.skipAll(count: Long) {
        var left = count
        while (left > 0) {
            val s = skip(left)
            if (s > 0) left -= s
            else if (read() < 0) return
            else left--
        }
    }
}

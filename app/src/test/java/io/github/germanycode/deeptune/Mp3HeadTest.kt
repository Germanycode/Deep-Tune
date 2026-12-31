package io.github.germanycode.deeptune

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream

// Byte-for-byte the kind of file the download extension writes: ID3v2.3 text, then an Info frame.
class Mp3HeadTest {
    private fun be(n: Int) = byteArrayOf((n shr 24).toByte(), (n shr 16).toByte(), (n shr 8).toByte(), n.toByte())
    private fun sync(n: Int) = byteArrayOf((n shr 21 and 127).toByte(), (n shr 14 and 127).toByte(), (n shr 7 and 127).toByte(), (n and 127).toByte())
    private fun frame(id: String, text: String): ByteArray {
        val body = byteArrayOf(1, 0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE) + byteArrayOf(0, 0)
        return id.toByteArray() + be(body.size) + byteArrayOf(0, 0) + body
    }
    private fun tag(body: ByteArray) = "ID3".toByteArray() + byteArrayOf(3, 0, 0) + sync(body.size) + body
    private fun mpeg(frames: Int?): ByteArray {
        val f = ByteArray(1044); f[0] = -1; f[1] = 0xFB.toByte(); f[2] = 0xE0.toByte(); f[3] = 0x44 // 320 kbps, 44.1 kHz
        if (frames != null) { "Info".toByteArray().copyInto(f, 36); f[43] = 1; be(frames).copyInto(f, 44) }
        return f
    }

    @Test fun readsNameArtistAndExactLength() {
        val file = tag(frame("TIT2", "Mưa Tháng Sáu 🎧") + frame("TPE1", "Văn Mai Hương") + ByteArray(10)) + mpeg(413437)
        val i = Mp3Head.read(ByteArrayInputStream(file), 1_000_000)
        assertEquals("Mưa Tháng Sáu 🎧", i.title); assertEquals("Văn Mai Hương", i.artist)
        assertEquals(413437L * 1152 * 1000 / 44100, i.durationMs) // three hours
    }

    @Test fun skipsLargePicturesAndGuessesLength() {
        val pic = "APIC".toByteArray() + be(400_000) + byteArrayOf(0, 0) + ByteArray(400_000)
        val file = tag(frame("TIT2", "Có ảnh bìa") + pic) + mpeg(null)
        val i = Mp3Head.read(ByteArrayInputStream(file), file.size + 4_000_000L)
        assertEquals("Có ảnh bìa", i.title); assertEquals(100.0, i.durationMs / 1000.0, 1.0)
    }

    @Test fun survivesRubbish() {
        for (b in listOf(ByteArray(0), ByteArray(5), ByteArray(9000) { -1 }, "ID3".toByteArray(), tag(ByteArray(3)), "<html>".toByteArray(), tag("TIT2".toByteArray() + be(-5) + ByteArray(20)))) {
            assertEquals("", Mp3Head.read(ByteArrayInputStream(b), b.size.toLong()).title)
        }
    }
}

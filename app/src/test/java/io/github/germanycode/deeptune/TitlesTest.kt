package io.github.germanycode.deeptune

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TitlesTest {
    // The same list checks the computer version (pc/test.mjs).
    @Test fun sharedCases() {
        val a = JSONArray(javaClass.getResource("/titles.json")!!.readText())
        val wrong = (0 until a.length()).map { a.getJSONArray(it) }
            .map { Triple(it.getString(0), Titles.clean(it.getString(1), it.optString(2)), it.getString(1)) }
            .filter { it.first != it.second }
        assertTrue(wrong.joinToString("\n") { "<${it.third}> gave <${it.second}>, not <${it.first}>" }, wrong.isEmpty())
    }

    @Test fun artists() {
        assertEquals("Sơn Tùng M-TP", Titles.cleanArtist("Sơn Tùng M-TP Official"))
        assertEquals("Hans Zimmer", Titles.cleanArtist("Hans Zimmer - Topic"))
    }

    @Test fun neverEmpty() {
        for (s in listOf("Official Video.mp3", "[HD].mp3", "🎵🎵.mp3", "...", "( )", "|||", "Official Music Video | HD | 4K", "-", "a", "#lofi.mp3")) {
            assertTrue("empty for <$s>", Titles.clean(s).isNotBlank())
        }
    }
}

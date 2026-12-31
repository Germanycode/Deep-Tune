package io.github.germanycode.deeptune

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class PlayQueueTest {
    private val ids = (1..1000).map { "bai-$it" }

    @Test fun inOrderAndAround() {
        val q = PlayQueue(Random(1)); q.setList(ids); q.jump("bai-999")
        assertEquals("bai-1000", q.advance()); assertEquals("bai-1", q.peekNext()); assertEquals("bai-1", q.advance())
        assertEquals("bai-1000", q.back())
    }

    @Test fun shufflePlaysEverySongOnce() {
        val q = PlayQueue(Random(2)); q.setList(ids); q.jump("bai-5"); q.changeShuffle(true)
        val heard = linkedSetOf("bai-5")
        repeat(999) { val p = q.peekNext(); assertEquals(p, q.advance()); assertTrue(heard.add(p!!)) }
        assertEquals(1000, heard.size)
        repeat(3000) { val before = q.current; val p = q.peekNext(); assertEquals(p, q.advance()); assertNotEquals(before, p) }
    }

    @Test fun newSongsKeepTheRestOfTheShuffle() {
        val q = PlayQueue(Random(3)); q.setList(ids.take(100)); q.jump("bai-5"); q.changeShuffle(true)
        val heard = hashSetOf("bai-5"); repeat(30) { heard.add(q.advance()!!) }
        q.setList(ids.take(150)); assertEquals(150, q.size)
        repeat(119) { assertTrue("a song came back too early", heard.add(q.advance()!!)) }
        assertEquals(150, heard.size)
    }

    @Test fun currentSongRemovedOrFilteredOut() {
        val q = PlayQueue(Random(4)); q.setList(ids); q.jump("bai-7"); q.setList(listOf("bai-1", "bai-2"))
        assertEquals("bai-7", q.current); assertEquals("bai-1", q.advance())
        q.setList(emptyList()); assertNull(q.peekNext()); assertNull(q.advance()); assertNull(q.back())
    }

    @Test fun oneSongRepeats() {
        val q = PlayQueue(Random(5)); q.setList(listOf("a")); q.jump("a")
        assertEquals("a", q.advance()); q.changeShuffle(true); assertEquals("a", q.advance()); assertEquals("a", q.back())
    }
}

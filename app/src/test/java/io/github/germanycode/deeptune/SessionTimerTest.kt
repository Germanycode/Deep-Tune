package io.github.germanycode.deeptune

import org.junit.Assert.*
import org.junit.Test

class SessionTimerTest {
    @Test fun intervals() {
        val t = SessionTimer(); t.reset("interval", 35, 5, 60)
        val got = ArrayList<Pair<Int, SessionTimer.Event>>()
        for (s in 1..(80 * 60)) t.tick(1000)?.let { got.add(s / 60 to it) }
        assertEquals(listOf(35 to SessionTimer.Event.WORK_END, 40 to SessionTimer.Event.BREAK_END, 75 to SessionTimer.Event.WORK_END, 80 to SessionTimer.Event.BREAK_END), got)
        assertEquals(1f, t.fade())
    }

    @Test fun countdownFadesAndEndsOnce() {
        val t = SessionTimer(); t.reset("count", 35, 5, 10)
        assertEquals(1f, t.fade()); repeat(9 * 60) { assertNull(t.tick(1000)) }
        assertEquals(60f / 150f, t.fade(), .01f)
        assertEquals(SessionTimer.Event.DONE, t.tick(60_000)); assertEquals(0f, t.fade()); assertTrue(t.done); assertNull(t.tick(1000))
    }

    @Test fun free() {
        val t = SessionTimer(); t.reset("none", 1, 1, 1); repeat(100) { assertNull(t.tick(60_000)) }; assertEquals(6_000_000, t.elapsedMs)
    }
}

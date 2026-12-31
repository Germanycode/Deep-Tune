package io.github.germanycode.deeptune

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class FocusDspTest {
    private val sr = 44100

    private fun tone(freq: Double, seconds: Double, amp: Double = .5, ch: Int = 2): ShortArray {
        val n = (sr * seconds).toInt()
        return ShortArray(n * ch) { (amp * 32767 * sin(2 * PI * freq * (it / ch) / sr)).toInt().toShort() }
    }

    private fun run(dsp: FocusDsp, input: ShortArray, chunk: Int = 1152 * 2): ShortArray {
        val out = ShortArray(input.size)
        var i = 0
        while (i < input.size) {
            val n = minOf(chunk, input.size - i)
            val a = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.nativeOrder())
            val b = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.nativeOrder())
            for (k in 0 until n) a.putShort(input[i + k]); a.flip()
            dsp.process(a, b); assertEquals(0, a.remaining()); b.flip()
            for (k in 0 until n) out[i + k] = b.getShort()
            i += n
        }
        return out
    }

    @Test fun untouchedWhenOff() {
        val d = FocusDsp(); d.configure(sr, 2)
        val x = tone(440.0, 1.0); assertArrayEquals(x, run(d, x))
        val m = FocusDsp(); m.configure(sr, 1)
        val y = tone(440.0, 1.0, ch = 1); assertArrayEquals(y, run(m, y))
    }

    @Test fun modulatesTheMiddleOnly() {
        fun depthAt(freq: Double): Double {
            val d = FocusDsp(); d.depth = .36f; d.rate = 10f; d.configure(sr, 2)
            val out = run(d, tone(freq, 3.0)).drop(sr * 2)
            val peaks = (0 until out.size / 2 / 441).map { w -> (0 until 441).maxOf { abs(out[(w * 441 + it) * 2].toInt()) } }
            return 1 - peaks.min().toDouble() / peaks.max()
        }
        assertEquals(.36, depthAt(450.0), .06)
        assertTrue(depthAt(50.0) < .06)
        assertTrue(depthAt(6000.0) < .06)
    }

    @Test fun switchingMakesNoClick() {
        val d = FocusDsp(); d.configure(sr, 2)
        val x = tone(300.0, 2.0)
        val biggest = (1 until x.size / 2).maxOf { abs(x[it * 2] - x[it * 2 - 2]) }
        val a = run(d, x.copyOfRange(0, sr)); d.depth = .36f
        val b = run(d, x.copyOfRange(sr, sr * 2)); d.depth = 0f
        val c = run(d, x.copyOfRange(sr * 2, x.size))
        val y = a + b + c
        assertTrue((1 until y.size / 2).maxOf { abs(y[it * 2] - y[it * 2 - 2]) } < biggest * 1.15)
    }

    @Test fun texturesLoopSmoothlyAndNeverOverflow() {
        for (name in listOf("pink", "brown", "vinyl", "rain", "ocean")) {
            val t = FocusDsp.Texture.make(name)!!
            assertEquals(1f, (0 until t.frames).maxOf { abs(t.at(it, 0)) }, .001f)
            val steps = (1 until t.frames).maxOf { abs(t.at(it, 0) - t.at(it - 1, 0)) }
            assertTrue("$name seam", abs(t.at(0, 0) - t.at(t.frames - 1, 0)) <= steps)
            val d = FocusDsp(); d.configure(sr, 2); d.texture = t; d.textureGain = .5f
            val out = run(d, tone(440.0, 9.0, 1.0))
            assertTrue(out.any { it != 0.toShort() })
        }
        assertNull(FocusDsp.Texture.make("none"))
    }

    @Test fun fastEnough() {
        val d = FocusDsp(); d.configure(48000, 2); d.depth = .36f; d.texture = FocusDsp.Texture.make("rain"); d.textureGain = .2f
        val x = tone(440.0, 60.0); run(d, x)
        val t = System.nanoTime(); run(d, x); val ms = (System.nanoTime() - t) / 1e6
        println("60 s of stereo sound took %.0f ms".format(ms))
        assertTrue(ms < 3000)
    }

    @Test fun levelsFollowTheSound() {
        val d = FocusDsp(); d.configure(sr, 2)
        run(d, tone(440.0, 3.0))
        var w = IntArray(0); for (k in 0..20) w = d.levels.window(128, 100_000L + k * 33, 300)
        assertEquals(128, w.size); assertTrue(w.all { it in 45..52 })
    }
}

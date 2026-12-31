package io.github.germanycode.deeptune

import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

// Works on the decoded sound of the song, sample by sample, just before it goes to the phone's
// audio output: the brain-rate modulation, the background noise and the levels for the picture.
// With both effects off the samples pass through unchanged.
class FocusDsp {

    // Set from the app at any time; they glide to the new value within a few hundredths of a second.
    @Volatile var depth = 0f
    @Volatile var rate = 16f
    @Volatile var fullBand = false
    @Volatile var texture: Texture? = null
    @Volatile var textureGain = 0f

    private var channels = 2
    private var sampleRate = 44100
    private var bands = emptyArray<Band>()
    private var d = 0f
    private var full = 0f
    private var g = 0f
    private var phase = 0.0
    private var glide = 0.001f
    private var pos = 0
    private var slow = 0.0
    private var playingTexture: Texture? = null

    fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        bands = Array(channels) { Band(sampleRate) }
        glide = 1f - exp(-1f / (0.04f * sampleRate))
        levels.configure(sampleRate)
    }

    fun flush() {
        for (b in bands) b.clear()
        levels.clear()
    }

    // 16-bit samples, channels interleaved, in the byte order of both buffers.
    fun process(src: ByteBuffer, dst: ByteBuffer) {
        val ch = channels
        val frames = src.remaining() / (2 * ch)
        val step = rate / sampleRate.toDouble()
        val wantDepth = depth
        val wantFull = if (fullBand) 1f else 0f
        var tex = playingTexture
        if (tex !== texture && g < 0.0005f) { tex = texture; playingTexture = tex; pos = 0; g = 0f }
        val wantG = if (tex != null && tex === texture) textureGain else 0f
        for (n in 0 until frames) {
            d += (wantDepth - d) * glide
            full += (wantFull - full) * glide
            g += (wantG - g) * glide
            if (wantDepth == 0f && d < 0.0005f) d = 0f
            // 1 at the crest of the wave, 1 - depth in the trough.
            val cut = if (d == 0f) 0f else (d * 0.5 * (1 - sin(2 * PI * phase))).toFloat()
            phase += step
            if (phase >= 1) phase -= 1.0
            var noiseAmp = g
            if (tex != null && tex.waves) {
                noiseAmp *= (0.55 + 0.45 * sin(2 * PI * slow)).toFloat()
                slow += 0.075 / sampleRate
                if (slow >= 1) slow -= 1.0
            }
            var peak = 0f
            for (c in 0 until ch) {
                val x = src.getShort().toInt()
                var y = x.toFloat()
                if (d != 0f) {
                    val mid = bands[c].run(y)
                    y -= cut * (mid + full * (y - mid))
                }
                if (tex != null && noiseAmp > 0f) y += noiseAmp * 32767f * tex.at(pos, c)
                val out = if (y >= 32767f) 32767 else if (y <= -32768f) -32768 else Math.round(y)
                dst.putShort(out.toShort())
                val a = abs(out) / 32768f
                if (a > peak) peak = a
            }
            if (tex != null) { pos++; if (pos >= tex.frames) pos = 0 }
            levels.add(peak)
        }
    }

    val levels = Levels()

    // What lies between 200 Hz and 1 kHz, the band that carries the modulation.
    private class Band(sr: Int) {
        private val hp = Biquad.highPass(200.0, sr)
        private val lp = Biquad.lowPass(1000.0, sr)
        fun run(x: Float) = lp.run(hp.run(x))
        fun clear() { hp.clear(); lp.clear() }
    }

    class Biquad(private val b0: Float, private val b1: Float, private val b2: Float, private val a1: Float, private val a2: Float) {
        private var z1 = 0f
        private var z2 = 0f
        fun run(x: Float): Float {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            // Silence must not leave numbers too small to compute quickly.
            if (abs(z1) < 1e-15f) z1 = 0f
            if (abs(z2) < 1e-15f) z2 = 0f
            return y
        }
        fun clear() { z1 = 0f; z2 = 0f }

        companion object {
            private const val Q = 0.7071
            fun lowPass(f: Double, sr: Int) = make(f, sr) { c -> Triple((1 - c) / 2, 1 - c, (1 - c) / 2) }
            fun highPass(f: Double, sr: Int) = make(f, sr) { c -> Triple((1 + c) / 2, -(1 + c), (1 + c) / 2) }
            private fun make(f: Double, sr: Int, num: (Double) -> Triple<Double, Double, Double>): Biquad {
                val w = 2 * PI * f / sr
                val alpha = sin(w) / (2 * Q)
                val a0 = 1 + alpha
                val (n0, n1, n2) = num(cos(w))
                return Biquad((n0 / a0).toFloat(), (n1 / a0).toFloat(), (n2 / a0).toFloat(), (-2 * cos(w) / a0).toFloat(), ((1 - alpha) / a0).toFloat())
            }
        }
    }

    // Eight seconds of pink or brown noise, rain, sea or vinyl crackle that loop without a seam.
    class Texture private constructor(val name: String, val level: Float, private val left: FloatArray, private val right: FloatArray) {
        val frames get() = left.size
        val waves get() = name == "ocean"
        fun at(i: Int, channel: Int) = if (channel and 1 == 0) left[i] else right[i]

        companion object {
            private const val SR = 44100
            private const val SECONDS = 8

            fun make(name: String): Texture? {
                val (cutoff, level) = when (name) {
                    "pink" -> 5200.0 to 1f
                    "brown" -> 900.0 to 1.15f
                    "vinyl" -> 9000.0 to .8f
                    "rain" -> 7000.0 to 1f
                    "ocean" -> 750.0 to 1.5f
                    else -> return null
                }
                return Texture(name, level, channel(name, cutoff, 17), channel(name, cutoff, 91))
            }

            private fun channel(name: String, cutoff: Double, seed: Int): FloatArray {
                val r = Random(seed + name.length * 991)
                val len = SR * SECONDS
                val seam = SR / 2
                val b = FloatArray(len + seam)
                var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
                var last = 0.0
                var soft = 0.0
                for (i in b.indices) {
                    val x = r.nextDouble() * 2 - 1
                    var y: Double
                    if (name == "brown" || name == "ocean") {
                        last = (last + .02 * x) / 1.02
                        y = last * 3.5
                    } else {
                        b0 = .99886 * b0 + x * .0555179; b1 = .99332 * b1 + x * .0750759; b2 = .969 * b2 + x * .153852
                        b3 = .8665 * b3 + x * .3104856; b4 = .55 * b4 + x * .5329522; b5 = -.7616 * b5 - x * .016898
                        y = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + x * .5362) * .11
                        b6 = x * .115926
                    }
                    if (name == "vinyl") { soft += .2 * (x - soft); y = soft * .05 }
                    if (name == "rain") y *= .55
                    b[i] = y.toFloat()
                }
                if (name == "vinyl") events(b, r, .0004) { i ->
                    val u = r.nextDouble()
                    val a = (.15 + u * u * u * .8) * (if (r.nextBoolean()) 1 else -1)
                    val n = 8 + r.nextInt(30)
                    for (k in 0 until minOf(n, b.size - i)) b[i + k] += (a * exp(-k / (n / 4.0))).toFloat()
                }
                if (name == "rain") events(b, r, .0022) { i ->
                    val f = 1500 + r.nextDouble() * 4500
                    val a = .08 + r.nextDouble() * .3
                    val n = 200 + r.nextInt(700)
                    for (k in 0 until minOf(n, b.size - i))
                        b[i + k] += (a * sin(2 * PI * f * k / SR * (1 + k.toDouble() / n * .3)) * exp(-k / (n / 5.0))).toFloat()
                }
                val lp = Biquad.lowPass(cutoff, SR)
                for (i in b.indices) b[i] = lp.run(b[i])
                // Blend the extra half second at the end into the start, so the loop has no gap.
                val out = b.copyOf(len)
                for (i in 0 until seam) {
                    val w = i / seam.toDouble() * PI / 2
                    out[i] = (b[i] * sin(w) + b[len + i] * cos(w)).toFloat()
                }
                var pk = 1e-6f
                for (v in out) pk = maxOf(pk, abs(v))
                for (i in out.indices) out[i] /= pk
                return out
            }

            private inline fun events(b: FloatArray, r: Random, chance: Double, draw: (Int) -> Unit) {
                for (i in b.indices) if (r.nextDouble() < chance) draw(i)
            }
        }
    }

    // Loudness of the last seconds in small steps, read by the picture on the screen.
    // The player hands over sound in bursts and ahead of time, so the reader follows at an
    // even pace a little behind.
    class Levels {
        companion object { const val SIZE = 1024; const val STEP_MS = 6 }
        private val ring = FloatArray(SIZE)
        @Volatile private var written = 0L
        private var per = 264
        private var n = 0
        private var peak = 0f
        private var read = 0.0
        private var readAt = 0L

        fun configure(sr: Int) { per = sr * STEP_MS / 1000 }
        fun clear() { n = 0; peak = 0f }

        fun add(a: Float) {
            if (a > peak) peak = a
            if (++n >= per) {
                val w = written
                ring[(w % SIZE).toInt()] = peak
                written = w + 1
                n = 0
                peak = 0f
            }
        }

        @Synchronized
        fun window(count: Int, nowMs: Long, delayMs: Int): IntArray {
            val target = (written - delayMs / STEP_MS).toDouble()
            read += (nowMs - readAt).coerceIn(0, 1000) / STEP_MS.toDouble()
            readAt = nowMs
            val off = target - read
            read = if (abs(off) > 100) target else read + off * 0.05
            val end = minOf(read.toLong(), written)
            return IntArray(count) { i ->
                val k = end - count + i
                if (k < 0 || k < written - SIZE + 8) 0 else (ring[(k % SIZE).toInt()] * 99).toInt().coerceIn(0, 99)
            }
        }
    }
}

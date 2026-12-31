package io.github.germanycode.deeptune

// Work and rest intervals, a countdown, or no limit. It only moves while music plays.
class SessionTimer {

    enum class Event { WORK_END, BREAK_END, DONE }

    var kind = "interval"
        private set
    var phase = "work"
        private set
    var leftMs = 0L
        private set
    var elapsedMs = 0L
        private set
    var done = false
        private set
    private var workMs = 0L
    private var breakMs = 0L
    private var countMs = 0L

    val onBreak get() = phase == "break"

    fun reset(kind: String, workMin: Int, breakMin: Int, countMin: Int) {
        this.kind = kind
        workMs = workMin * 60_000L
        breakMs = breakMin * 60_000L
        countMs = countMin * 60_000L
        done = false
        elapsedMs = 0
        when (kind) {
            "interval" -> { phase = "work"; leftMs = workMs }
            "count" -> { phase = "count"; leftMs = countMs }
            else -> { phase = "none"; leftMs = 0 }
        }
    }

    fun tick(dtMs: Long): Event? {
        if (done || dtMs <= 0) return null
        if (phase == "none") { elapsedMs += dtMs; return null }
        leftMs -= dtMs
        if (leftMs > 0) return null
        return when (phase) {
            "work" -> { phase = "break"; leftMs = breakMs; Event.WORK_END }
            "break" -> { phase = "work"; leftMs = workMs; Event.BREAK_END }
            else -> { leftMs = 0; done = true; Event.DONE }
        }
    }

    // A countdown ends softly: the last quarter, at most five minutes, fades to silence.
    fun fade(): Float {
        if (phase != "count" || countMs == 0L) return 1f
        val window = minOf(300_000L, countMs / 4)
        return if (leftMs >= window) 1f else (leftMs.toFloat() / window).coerceIn(0f, 1f)
    }
}

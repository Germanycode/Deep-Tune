package io.github.germanycode.deeptune

import java.text.Normalizer

// The kinds of session. Each has a colour, a modulation rate and a first suggestion for the timer;
// what the person changes is remembered for each mode separately.
class Mode(val name: String, val group: String, val rate: Float, val strength: Float, val timer: String, val work: Int, val brk: Int, val count: Int)

object Modes {
    val all = mapOf(
        "deep" to Mode("Deep Work", "focus", 16f, 1f, "interval", 40, 5, 60),
        "learn" to Mode("Learning", "focus", 15f, 1f, "interval", 25, 5, 50),
        "light" to Mode("Light Work", "focus", 14f, .9f, "interval", 45, 10, 60),
        "relax" to Mode("Relax", "relax", 10f, .8f, "none", 30, 5, 30),
        "med" to Mode("Meditate", "med", 6f, .7f, "count", 30, 5, 15),
        "sleep" to Mode("Deep Sleep", "sleep", 1f, .6f, "count", 30, 5, 45)
    )

    private val words = mapOf(
        "sleep" to listOf("deep sleep", "sleep", "ngu"),
        "med" to listOf("meditate", "meditation", "thien"),
        "deep" to listOf("deep work", "deep", "tap trung", "focus"),
        "light" to listOf("light work", "light", "nhe"),
        "learn" to listOf("learning", "learn", "study", "hoc"),
        "relax" to listOf("relax", "relaxing", "thu gian", "chill")
    )

    private fun plain(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "").replace('đ', 'd')

    private fun has(dir: String, word: String) = " ${plain(dir).replace(Regex("[^\\p{L}\\p{N}]+"), " ")} ".contains(" $word ")

    // Which songs a mode plays until the person chooses: a subfolder named after the mode,
    // otherwise all of them. The same rule is in pc/core.mjs.
    fun groupFor(mode: String, dirs: List<String>): String {
        for (w in words[mode].orEmpty()) for (d in dirs) {
            if (d.isEmpty() || !has(d, w)) continue
            if (mode != "sleep" && words.getValue("sleep").any { has(d, it) }) continue
            return "dir:$d"
        }
        return "all"
    }
}

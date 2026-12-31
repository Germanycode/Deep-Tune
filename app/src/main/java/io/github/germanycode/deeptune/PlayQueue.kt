package io.github.germanycode.deeptune

import kotlin.random.Random

// The order in which songs play. The player itself only ever holds the current song and the one
// after it, so a folder with a thousand songs costs the same as a folder with two.
class PlayQueue(private val rnd: Random = Random.Default) {

    private var natural: List<String> = emptyList()
    private var order: MutableList<String> = ArrayList()
    private var set: Set<String> = emptySet()

    var current: String? = null
        private set
    var shuffle = false
        private set

    val size get() = natural.size
    val isEmpty get() = natural.isEmpty()
    fun first(): String? = order.firstOrNull()
    fun contains(id: String) = id in set

    // A new list (another folder, a filter, new files). The song that is playing goes on,
    // and with shuffle on the songs that were still to come keep their places.
    fun setList(ids: List<String>) {
        if (ids == natural) return
        natural = ids.toList()
        set = natural.toHashSet()
        if (!shuffle) {
            order = natural.toMutableList()
            return
        }
        val kept = order.filterTo(ArrayList()) { it in set }
        val known = kept.toHashSet()
        val from = kept.indexOf(current) + 1
        for (id in natural.filter { it !in known }.shuffled(rnd)) kept.add(from + rnd.nextInt(kept.size - from + 1), id)
        order = kept
    }

    fun changeShuffle(on: Boolean) {
        shuffle = on
        order = natural.toMutableList()
        if (on) mix()
    }

    // The current song first, then everything else in a new random order.
    private fun mix() {
        val rest = natural.filterTo(ArrayList()) { it != current }
        rest.shuffle(rnd)
        current?.let { if (it in set) rest.add(0, it) }
        order = rest
    }

    // The person picked this song themselves.
    fun jump(id: String) {
        current = id
        if (shuffle) mix()
    }

    fun restore(id: String?) { current = id }

    fun peekNext(): String? {
        if (order.isEmpty()) return null
        return order[(order.indexOf(current) + 1) % order.size]
    }

    // Moves on to the song that peekNext() announced.
    fun advance(): String? {
        val next = peekNext() ?: return null
        val wrapped = order.indexOf(next) == 0 && order.indexOf(current) == order.size - 1
        current = next
        if (wrapped && shuffle && order.size > 2) mix()
        return next
    }

    fun back(): String? {
        if (order.isEmpty()) return null
        val i = order.indexOf(current)
        current = order[if (i <= 0) order.size - 1 else i - 1]
        return current
    }
}

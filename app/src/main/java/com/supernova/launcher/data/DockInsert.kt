package com.supernova.launcher.data

import kotlin.math.abs

// Dropping an icon on a taken dock slot makes room instead of trading places:
// the neighbours slide along, towards the side of the same dock page that
// needs the least movement, and the dropped icon takes the freed slot. A dock
// widget is pushed whole, by as many slots as it takes. Pure, so the drag's
// preview and the model write agree (and tests can pin it).
object DockInsert {

    // The new ranks of the items that move so that `rank` is free for the
    // dropped icon: item id to its new rank. Empty when the slot is already
    // free; null when the page has no room for it (the caller falls back to
    // the old trade). occupied: every dock item's id and first rank, all
    // pages. movingId: the dropped item when it is already in the dock - its
    // own slot counts as free, since it is leaving it. count: slots per dock
    // page. widths: the slots of the items wider than one (widgets).
    fun plan(
        occupied: Map<String, Int>,
        movingId: String?,
        rank: Int,
        count: Int,
        widths: Map<String, Int> = emptyMap()
    ): Map<String, Int>? {
        if (count <= 0 || rank < 0) return null
        val page = rank / count * count until rank / count * count + count
        val others = occupied.filter { it.key != movingId && it.value in page }
            .map { Block(it.key, it.value, widths[it.key] ?: 1) }
            .sortedBy { it.start }
        val taken = others.any { rank in it.start until it.start + it.width }
        val right = if (taken) pushRight(others, rank, page) else emptyMap()
        val left = if (taken) pushLeft(others, rank, page) else emptyMap()
        return if (right == null || left == null) {
            right ?: left
        } else {
            nearer(right, left, occupied, movingId?.let { occupied[it] }?.takeIf { it in page }, rank)
        }
    }

    private class Block(val id: String, val start: Int, val width: Int)

    // Everything reaching past the slot moves up, as far as the next gap.
    private fun pushRight(others: List<Block>, rank: Int, page: IntRange): Map<String, Int>? {
        val moves = LinkedHashMap<String, Int>()
        var edge = rank + 1
        for (block in others.filter { it.start + it.width > rank }) {
            val start = maxOf(edge, block.start)
            if (start != block.start) moves[block.id] = start
            edge = start + block.width
        }
        return moves.takeIf { edge <= page.last + 1 }
    }

    // Or everything starting at or before it moves down.
    private fun pushLeft(others: List<Block>, rank: Int, page: IntRange): Map<String, Int>? {
        val moves = LinkedHashMap<String, Int>()
        var edge = rank
        for (block in others.filter { it.start <= rank }.asReversed()) {
            val start = minOf(block.start, edge - block.width)
            if (start != block.start) moves[block.id] = start
            edge = start
        }
        return moves.takeIf { edge >= page.first }
    }

    // The smaller movement; on a tie the way the dragged icon came from, so a
    // neighbour swap reads as one.
    private fun nearer(
        right: Map<String, Int>,
        left: Map<String, Int>,
        occupied: Map<String, Int>,
        from: Int?,
        rank: Int
    ): Map<String, Int> {
        fun cost(moves: Map<String, Int>) = moves.entries.sumOf { abs(it.value - occupied.getValue(it.key)) }
        val difference = cost(right) - cost(left)
        val goRight = difference < 0 || (difference == 0 && (from == null || from > rank))
        return if (goRight) right else left
    }
}

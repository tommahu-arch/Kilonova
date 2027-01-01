package com.supernova.launcher.data

// Kilonova: what happens when a dock drop has no room to shift (DockInsert),
// and removing an empty dock page. Nothing is ever swapped out to the home
// screen: the dock items pushed off the page go to another dock page with
// room, else to a new one. Pure, so preview, question and write agree.
internal object DockOverflow {

    // rank: where the dropped item lands. moves: every other dock item that
    // changes rank. overflow: those of them that leave the page. pages: the
    // dock's page count afterwards.
    data class Plan(val rank: Int, val moves: Map<String, Int>, val overflow: Set<String>, val pages: Int)

    private class Push(val moves: Map<String, Int>, val out: List<LauncherItem>)

    // Null when the drop can't be taken: every page is full at the limit, or
    // the widget is too tall for the dock.
    fun plan(model: LauncherModel, moving: LauncherItem, rank: Int, count: Int, pages: Int): Plan? {
        val valid = count > 0 && rank >= 0 && widthOf(moving) in 1..count
        return if (valid) planned(model, moving, rank, count, pages) else null
    }

    private fun planned(model: LauncherModel, moving: LauncherItem, rank: Int, count: Int, pages: Int): Plan? {
        val docked = model.items.filter { it.container == ContainerType.DOCK && it.id != moving.id }
        val page = rank / count
        // A widget goes to the other page itself; an icon takes the slot and
        // pushes the items from there on.
        val isWidget = moving.itemType == ItemType.WIDGET
        val push = if (isWidget) Push(emptyMap(), listOf(moving)) else push(docked, rank, (page + 1) * count)
        val leaving = push.out.mapTo(mutableSetOf()) { it.id }
        val taken = mutableSetOf<Int>()
        docked.filter { it.id !in leaving }.forEach { item ->
            val start = push.moves[item.id] ?: item.rank
            taken.addAll(start until start + item.spanX)
        }
        if (!isWidget) taken.add(rank)

        val others = (0 until pages).filter { it != page }
        val placed = others.firstNotNullOfOrNull { fit(push.out, listOf(it), taken, count) }
            ?: fit(push.out, others, taken, count)
        val canAdd = placed == null && pages < Pref.DOCK_PAGES_MAX
        val added = if (canAdd) fit(push.out, listOf(pages), taken, count) else null
        return (placed ?: added)?.let { out ->
            Plan(
                rank = if (isWidget) out.getValue(moving.id) else rank,
                moves = push.moves + (out - moving.id),
                overflow = leaving - moving.id,
                pages = if (added != null) pages + 1 else pages
            )
        }
    }

    // The layout after it: the dropped item (new ones bring their folder
    // members) in its slot and the pushed ones where the plan put them.
    fun apply(model: LauncherModel, moving: LauncherItem, members: List<LauncherItem>, plan: Plan): LauncherModel {
        val known = model.items.any { it.id == moving.id }
        val docked = moving.copy(
            container = ContainerType.DOCK, rank = plan.rank, folderId = null,
            workspaceX = null, workspaceY = null,
            spanX = widthOf(moving), spanY = 1, halfCells = false
        )
        val items = model.items.map {
            if (it.id == moving.id) docked else plan.moves[it.id]?.let { rank -> it.copy(rank = rank) } ?: it
        }
        val next = model.copy(items = if (known) items else items + docked + members)
        return if (known && moving.container == ContainerType.FOLDER) {
            LauncherRepository.withSparseFolderDissolved(next, moving.folderId)
        } else {
            next
        }
    }

    fun isEmptyPage(model: LauncherModel, page: Int, count: Int): Boolean = model.items.none {
        it.container == ContainerType.DOCK && it.rank in page * count until (page + 1) * count
    }

    // Where each remaining page goes when `removed` is taken out of `pages`:
    // old index to new, keeping the left-to-right order on screen.
    fun renumbered(removed: Int, pages: Int, position: (Int, Int) -> Int): Map<Int, Int> {
        val order = (0 until pages).filter { it != removed }.sortedBy { position(it, pages) }
        return order.mapIndexed { place, old ->
            old to (0 until pages - 1).first { position(it, pages - 1) == place }
        }.toMap()
    }

    // The layout without an empty page; unchanged if the page has anything.
    fun removed(model: LauncherModel, page: Int, count: Int, numbers: Map<Int, Int>): LauncherModel {
        if (!isEmptyPage(model, page, count)) return model
        return model.copy(items = model.items.map { item ->
            val to = numbers[item.rank / count]
            if (item.container != ContainerType.DOCK || to == null) item
            else item.copy(rank = to * count + item.rank % count)
        })
    }

    private fun widthOf(item: LauncherItem) = if (item.itemType == ItemType.WIDGET) DockWidgets.width(item) else 1

    // Everything reaching past `rank` moves up; what would cross the page's
    // end leaves, and so does all that follows it, to keep the order.
    private fun push(docked: List<LauncherItem>, rank: Int, end: Int): Push {
        val moves = LinkedHashMap<String, Int>()
        val out = mutableListOf<LauncherItem>()
        var edge = rank + 1
        docked.filter { it.rank < end && it.rank + it.spanX > rank }.sortedBy { it.rank }.forEach { item ->
            val start = maxOf(edge, item.rank)
            if (out.isNotEmpty() || start + item.spanX > end) {
                out.add(item)
            } else {
                if (start != item.rank) moves[item.id] = start
                edge = start + item.spanX
            }
        }
        return Push(moves, out)
    }

    // A free run for each item on `pages`, in order; null if one has none.
    private fun fit(items: List<LauncherItem>, pages: List<Int>, taken: Set<Int>, count: Int): Map<String, Int>? {
        val used = taken.toMutableSet()
        val ranks = LinkedHashMap<String, Int>()
        for (item in items) {
            val width = widthOf(item)
            val rank = pages.asSequence()
                .flatMap { page -> (page * count..(page + 1) * count - width).asSequence() }
                .firstOrNull { start -> (start until start + width).none { it in used } }
                ?: break
            used.addAll(rank until rank + width)
            ranks[item.id] = rank
        }
        return ranks.takeIf { it.size == items.size }
    }
}

package com.supernova.launcher.data

import com.supernova.launcher.ui.DockPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DockOverflowTest {
    private fun icon(id: String, rank: Int) =
        LauncherItem(id = id, itemType = ItemType.APP, container = ContainerType.DOCK, rank = rank)

    private fun widget(id: String, rank: Int, width: Int) =
        icon(id, rank).copy(itemType = ItemType.WIDGET, spanX = width, spanY = 1)

    private fun model(vararg items: LauncherItem) = LauncherModel(items = items.toList())

    private val new = icon("new", 0)

    @Test
    fun aFullOnlyPageSendsItsLastIconToANewPage() {
        val plan = DockOverflow.plan(model(icon("a", 0), icon("b", 1), icon("c", 2)), new, 1, 3, 1)!!
        assertEquals(1, plan.rank)
        assertEquals(mapOf("b" to 2, "c" to 3), plan.moves)
        assertEquals(setOf("c"), plan.overflow)
        assertEquals(2, plan.pages)
    }

    @Test
    fun anotherPageWithRoomIsUsedBeforeANewOne() {
        val plan = DockOverflow.plan(model(icon("a", 0), icon("b", 1), icon("c", 2)), new, 0, 2, 2)!!
        assertEquals(mapOf("a" to 1, "b" to 3), plan.moves)
        assertEquals(2, plan.pages)
    }

    @Test
    fun aFullDockAtTheLimitRefuses() {
        val all = (0 until Pref.DOCK_PAGES_MAX).map { icon("i$it", it) }.toTypedArray()
        assertNull(DockOverflow.plan(model(*all), new, 0, 1, Pref.DOCK_PAGES_MAX))
    }

    @Test
    fun aWidgetDroppedOnAFullPageGoesToTheNewPageItself() {
        val moving = widget("w", 0, 2)
        val plan = DockOverflow.plan(model(icon("a", 0), icon("b", 1)), moving, 0, 2, 1)!!
        assertEquals(2, plan.rank)
        assertEquals(emptyMap<String, Int>(), plan.moves)
        assertEquals(2, plan.pages)
    }

    @Test
    fun applyingPutsEveryItemInItsSlot() {
        val start = model(icon("a", 0), icon("b", 1))
        val plan = DockOverflow.plan(start, new, 0, 2, 1)!!
        val ranks = DockOverflow.apply(start, new, emptyList(), plan).items.associate { it.id to it.rank }
        assertEquals(mapOf("new" to 0, "a" to 1, "b" to 2), ranks)
    }

    @Test
    fun removingAPageKeepsTheOrderOnScreen() {
        // Three pages show as 2, 0, 1. Taking out the middle leaves 2 then 1.
        val numbers = DockOverflow.renumbered(0, 3, DockPages::position)
        assertEquals(mapOf(2 to 0, 1 to 1), numbers)
        val after = DockOverflow.removed(model(icon("right", 2), icon("left", 4)), 0, 2, numbers)
        assertEquals(mapOf("right" to 2, "left" to 0), after.items.associate { it.id to it.rank })
    }

    @Test
    fun aPageWithSomethingOnItStays() {
        val start = model(icon("a", 0), widget("w", 2, 2))
        assertEquals(start, DockOverflow.removed(start, 1, 2, mapOf(0 to 0)))
    }
}

package org.bytefred.arrview.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** The scheme Incremental: the van der Corput hues and the stable color slots of the circles. */
class CircleSlotsTest {
    @Test
    fun vanDerCorputSequence() {
        val expected = listOf(0.0, 1 / 2.0, 1 / 4.0, 3 / 4.0, 1 / 8.0, 5 / 8.0, 3 / 8.0, 7 / 8.0, 1 / 16.0, 9 / 16.0)
        assertEquals(expected, (0 until 10).map(::vanDerCorput))
        assertEquals(13 / 16.0, vanDerCorput(11)) // 1011 -> 0.1101
        assertEquals(1 / 1024.0, vanDerCorput(512))
        assertFailsWith<IllegalArgumentException> { vanDerCorput(-1) }
    }

    @Test
    fun incrementalColorHasTheRainbowParameters() {
        for (s in 0 until 20) {
            assertEquals(oklchToArgb(0.60, 0.16, 25 + 360 * vanDerCorput(s)), incrementalColor(s), "slot $s")
        }
        // slot 0 and 1 are the hues of rainbow for 2 circles (25 and 205 degrees)
        assertEquals(ColorPalette.RAINBOW.color(2, 0), incrementalColor(0))
        assertEquals(ColorPalette.RAINBOW.color(2, 1), incrementalColor(1))
        // slots 0..3 are rainbow's 4 hues in the order 0, 2, 1, 3
        assertEquals(listOf(0, 2, 1, 3).map { ColorPalette.RAINBOW.color(4, it) }, (0 until 4).map(::incrementalColor))
        // the first 64 slots all differ
        assertEquals(64, (0 until 64).map(::incrementalColor).toSet().size)
    }

    @Test
    fun aLoadGivesSlotsInOrder() {
        assertEquals(listOf(0, 1, 2, 3), initialSlots(4))
        assertEquals(emptyList(), initialSlots(0))
    }

    @Test
    fun removingKeepsTheOtherSlots() {
        // circle 0 goes: circle 1 (now 0) keeps slot 1, no shifting
        assertEquals(listOf(1, 2, 3, 4), slotsAfterRemove(initialSlots(5), 0))
        assertEquals(listOf(0, 1, 3, 4), slotsAfterRemove(initialSlots(5), 2))
        assertEquals(listOf(0, 1, 2, 3), slotsAfterRemove(initialSlots(5), 4))
        assertFailsWith<IllegalArgumentException> { slotsAfterRemove(initialSlots(3), 3) }
    }

    @Test
    fun addingTakesTheSmallestFreeSlot() {
        assertEquals(listOf(0, 1, 2, 3), slotsAfterAdd(initialSlots(3)))
        assertEquals(listOf(1, 2, 3, 0), slotsAfterAdd(listOf(1, 2, 3)))
        assertEquals(listOf(0, 4, 2, 1), slotsAfterAdd(listOf(0, 4, 2)))
        assertEquals(listOf(0), slotsAfterAdd(emptyList()))
    }

    @Test
    fun repeatedRemoveAndAdd() {
        var slots = initialSlots(6)
        slots = slotsAfterRemove(slots, 1) // [0, 2, 3, 4, 5]
        slots = slotsAfterRemove(slots, 2) // [0, 2, 4, 5]
        assertEquals(listOf(0, 2, 4, 5), slots)
        slots = slotsAfterAdd(slots)
        assertEquals(listOf(0, 2, 4, 5, 1), slots)
        slots = slotsAfterAdd(slots)
        assertEquals(listOf(0, 2, 4, 5, 1, 3), slots)
        slots = slotsAfterAdd(slots)
        assertEquals(listOf(0, 2, 4, 5, 1, 3, 6), slots)
        slots = slotsAfterRemove(slots, 0)
        slots = slotsAfterAdd(slots)
        assertEquals(listOf(2, 4, 5, 1, 3, 6, 0), slots)
        // never two circles on one slot
        assertEquals(slots.size, slots.toSet().size)
    }

    @Test
    fun aCircleKeepsItsColorWhenAnotherIsRemoved() {
        val before = initialSlots(5).map(::incrementalColor)
        val after = slotsAfterRemove(initialSlots(5), 1).map(::incrementalColor)
        // old circles 0, 2, 3, 4 are now 0, 1, 2, 3
        assertEquals(listOf(before[0], before[2], before[3], before[4]), after)
        // and an added circle takes the freed color
        assertEquals(before[1], slotsAfterAdd(slotsAfterRemove(initialSlots(5), 1)).map(::incrementalColor).last())
        assertNotEquals(before[1], after[1])
    }
}

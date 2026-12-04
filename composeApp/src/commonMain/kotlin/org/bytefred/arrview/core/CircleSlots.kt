package org.bytefred.arrview.core

/**
 * Color slots of the circles (scheme Incremental, Manfred 2026-12-04): circle i has slot
 * `slots[i]`, and the slot alone gives its color ([incrementalColor]). Slots stay with their
 * circle: removing a circle frees its slot, the others keep theirs; an added circle (the new
 * last index) takes the smallest free slot.
 */

/** The slots of a freshly loaded arrangement of [n] circles: 0..n-1. */
fun initialSlots(n: Int): List<Int> = List(n) { it }

/** The slots after removing circle [i]: its slot is freed, the other circles keep theirs. */
fun slotsAfterRemove(slots: List<Int>, i: Int): List<Int> {
    require(i in slots.indices) { "no circle ${i + 1} of ${slots.size}" }
    return slots.filterIndexed { c, _ -> c != i }
}

/** The slots after adding a circle as the new last index: it gets the smallest free slot. */
fun slotsAfterAdd(slots: List<Int>): List<Int> {
    val used = slots.toSet()
    return slots + generateSequence(0) { it + 1 }.first { it !in used }
}

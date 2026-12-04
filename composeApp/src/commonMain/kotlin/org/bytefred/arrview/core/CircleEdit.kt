package org.bytefred.arrview.core

/**
 * The arrangement without circle [c]. The other circles keep their order (index `> c` moves down
 * by one). Null if the rest is not a valid arrangement: disconnected, or fewer than 2 circles.
 */
fun Arrangement.removeCircle(c: Int): Arrangement? {
    require(c in 0 until n) { "no circle $c" }
    return try {
        subArrangement((0 until n).filter { it != c })
    } catch (_: InvalidArrangementException) {
        null
    }
}

package org.bytefred.arrview.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When model 1 can draw an arrangement: a 3-connected graph ([isThreeConnected], [hasModel1]). */
class Model1ConnectivityTest {
    /** The adjacency of the graph on [n] vertices with the given edges. */
    private fun graph(n: Int, vararg edges: Pair<Int, Int>): List<Set<Int>> {
        val nb = List(n) { HashSet<Int>() }
        for ((u, v) in edges) { nb[u] += v; nb[v] += u }
        return nb
    }

    private fun cycle(n: Int) = (0 until n).map { it to (it + 1) % n }.toTypedArray()

    @Test
    fun threeConnectivity() {
        // K4 and the wheels are 3-connected
        assertTrue(isThreeConnected(graph(4, 0 to 1, 0 to 2, 0 to 3, 1 to 2, 1 to 3, 2 to 3)))
        assertTrue(isThreeConnected(graph(6, *cycle(5), *(0 until 5).map { it to 5 }.toTypedArray())))
        // too small, a cycle (two vertices cut it), a cut vertex, disconnected
        assertFalse(isThreeConnected(graph(3, 0 to 1, 1 to 2, 2 to 0)))
        assertFalse(isThreeConnected(graph(6, *cycle(6))))
        assertFalse(isThreeConnected(graph(7, 0 to 1, 0 to 2, 0 to 3, 1 to 2, 1 to 3, 2 to 3, 3 to 4, 3 to 5, 3 to 6, 4 to 5, 4 to 6, 5 to 6)))
        assertFalse(isThreeConnected(graph(8, 0 to 1, 0 to 2, 0 to 3, 1 to 2, 1 to 3, 2 to 3, 4 to 5, 4 to 6, 4 to 7, 5 to 6, 5 to 7, 6 to 7)))
        // two K4 glued at two vertices: those two separate it
        assertFalse(isThreeConnected(graph(6, 0 to 1, 0 to 2, 0 to 3, 1 to 2, 1 to 3, 2 to 3, 2 to 4, 2 to 5, 3 to 4, 3 to 5, 4 to 5)))
        // the cube is 3-connected
        assertTrue(isThreeConnected(graph(8, 0 to 1, 1 to 2, 2 to 3, 3 to 0, 4 to 5, 5 to 6, 6 to 7, 7 to 4, 0 to 4, 1 to 5, 2 to 6, 3 to 7)))
    }

    @Test
    fun threeConnectivityAgreesWithRemovingEveryOneOrTwoVertices() {
        val random = kotlin.random.Random(5)
        repeat(400) {
            val n = 4 + random.nextInt(5)
            val edges = buildList { for (u in 0 until n) for (v in u + 1 until n) if (random.nextDouble() < 0.55) add(u to v) }
            val nb = graph(n, *edges.toTypedArray())
            /** Whether the graph without [gone] is connected. */
            fun connectedWithout(gone: Set<Int>): Boolean {
                val left = (0 until n).filter { it !in gone }
                val seen = hashSetOf(left.first())
                val stack = ArrayDeque(listOf(left.first()))
                while (stack.isNotEmpty()) for (w in nb[stack.removeLast()]) if (w !in gone && seen.add(w)) stack += w
                return seen.size == left.size
            }
            val brute = connectedWithout(emptySet()) &&
                (0 until n).all { x -> connectedWithout(setOf(x)) && (x + 1 until n).all { y -> connectedWithout(setOf(x, y)) } }
            assertEquals(brute, isThreeConnected(nb), "$n $edges")
        }
    }

    @Test
    fun model1ForIntersectingAndSomeConnectedArrangements() {
        // every intersecting arrangement of at least 3 circles (Felsner and Scheucher)
        for (name in listOf("n3-intersecting-all", "n4-intersecting-all", "n5-intersecting-all")) {
            val set = Examples.byName(name)!!
            for (i in 0 until set.size) assertTrue(set.arrangement(i).primalIsThreeConnected, set.memberName(i))
        }
        assertFalse(Arrangement.two().hasModel1)
        // connected ones: the chain of three is not 3-connected; of n4-connected-all 6 of the 13 that are not intersecting are
        assertFalse(ThreeCircles.chain.hasModel1)
        val four = Examples.byName("n4-connected-all")!!.let { s -> (0 until s.size).map(s::arrangement) }.filter { !it.isIntersecting }
        assertEquals(13, four.size)
        assertEquals(6, four.count { it.hasModel1 })
        // n5-connected-all #564 passes, though model 1 draws it wrong (AppState then falls back to model 2)
        assertTrue(Examples.byName("n5-connected-all")!!.arrangement(563).hasModel1)
    }
}

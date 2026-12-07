package org.bytefred.arrview.core

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/** Removing a circle ([removeCircle]) and threading in a new one ([CircleInsertion]). */
class CircleInsertionTest {
    private val two = Arrangement.two()
    private val chain = ThreeCircles.chain

    private fun all(name: String): List<Arrangement> = Examples.byName(name)!!.let { s -> (0 until s.size).map(s::arrangement) }

    /** One dart per edge: the forward darts. */
    private fun edges(arr: Arrangement) = (0 until arr.size).map { 2 * it }

    @Test
    fun removeCircle() {
        assertNull(two.removeCircle(0), "one circle is not an arrangement")
        assertNull(chain.removeCircle(1), "removing the middle of a chain disconnects it")
        assertEquals(two, chain.removeCircle(0))
        assertEquals(two, chain.removeCircle(2))
        val krupp = Arrangement.krupp()
        for (c in 0 until 3) assertEquals(krupp.subArrangement((0 until 3).filter { it != c }), krupp.removeCircle(c))
        // the others keep their order: circle 3 of the Krupp becomes circle 2
        assertEquals(Arrangement.of(listOf(listOf(-2, 2), listOf(1, -1))), krupp.removeCircle(0))
        assertFailsWith<IllegalArgumentException> { two.removeCircle(2) }
    }

    /** Checks a closed insertion: valid, the new circle crosses every old one 0 or 2 times, removing it gives [arr] back. */
    private fun checkResult(arr: Arrangement, state: CircleInsertion): Arrangement {
        assertTrue(state.isClosed)
        assertTrue(state.candidates.isEmpty())
        val result = state.result()!!
        assertEquals(null, LinhartOrtner.check(result.lists), "$result")
        assertEquals(arr.n + 1, result.n)
        for (c in 0 until arr.n) {
            val count = result.list(arr.n).count { abs(it) == c + 1 }
            assertTrue(count == 0 || count == 2, "new circle crosses circle ${c + 1} $count times in $result")
            assertEquals(count, state.crossings(c))
        }
        assertEquals(arr, result.removeCircle(arr.n), "insert then remove gives $arr back")
        return result
    }

    /** All closed insertions from [state] (depth first over the candidates), each checked if [check] (else only valid). */
    private fun enumerate(arr: Arrangement, state: CircleInsertion, check: Boolean = true, sink: (Arrangement) -> Unit) {
        if (state.isClosed) {
            sink(if (check) checkResult(arr, state) else state.result()!!)
            return
        }
        assertTrue(state.candidates.isNotEmpty(), "lookahead stranded the curve")
        for (move in state.candidates) enumerate(arr, state.step(move), check, sink)
    }

    /** Number of closed threadings from [state] using the moves without lookahead. */
    private fun countRaw(state: CircleInsertion): Int =
        if (state.isClosed) 1 else state.rawMoves.sumOf { countRaw(state.stepUnchecked(it)) }

    @Test
    fun lensAtTheStartEdge() {
        // two circles, start on the first edge of circle 1; crossing the same edge again next to P
        // and closing gives the lens (circle 3 crosses only circle 1)
        val start = CircleInsertion.start(two, 0)
        assertEquals(2, start.currentFaces.size)
        val lens = start.candidates.filterIsInstance<InsertionMove.Cross>().first { it.circle == 0 }
        val s1 = start.step(lens)
        assertEquals(2, s1.crossings(0))
        assertEquals(1, s1.currentFaces.size)
        // circle 1 is crossed twice: none of its parts is offered
        assertTrue(s1.candidates.none { it is InsertionMove.Cross && it.circle == 0 })
        assertTrue(InsertionMove.Close in s1.candidates)
        val result = checkResult(two, s1.step(InsertionMove.Close))
        // P is crossed from the right of the backward dart (-3 in list 1), Y right after it on the
        // forward dart from its right (+3); circle 3 has the opposite signs
        assertEquals(listOf(listOf(2, -3, 3, -2), listOf(1, -1), listOf(1, -1)), result.lists)
        assertTrue(result.list(1).none { abs(it) == 3 })
        // both new points lie on the start edge, in opposite order along its two darts
        assertEquals(setOf(0, 1), s1.pointsOn(0).toSet())
        assertEquals(s1.pointsOn(0).reversed(), s1.pointsOn(two.alpha(0)))
    }

    /**
     * Two circles: from P on edge 0 of circle 1 into face A, across circle 2 at Q and right back
     * into A. The chord P-Q split A, so only the part of edge 0 on this side of P is offered (the
     * other part would cross the curve), and which part depends on the side of Q re-entered.
     */
    @Test
    fun reenteredFaceOffersOnlyItsPart() {
        val faceA = two.faceOfDart[0]
        val start = CircleInsertion.start(two, 0)
        val q = start.candidates.filterIsInstance<InsertionMove.Cross>().single { it.circle == 1 && two.faceOfDart[it.dart] == faceA }
        val s1 = start.step(q)
        val back = s1.candidates.filterIsInstance<InsertionMove.Cross>().filter { it.circle == 1 && two.faceOfDart[two.alpha(it.dart)] == faceA }
        assertEquals(2, back.size, "both parts of the edge split at Q lead back into A")
        val parts = back.map { move ->
            val s2 = s1.step(move)
            assertEquals(listOf(faceA), s2.currentFaces)
            assertEquals(2, s2.crossings(1))
            val only = s2.rawMoves.single() as InsertionMove.Cross
            assertEquals(0, only.dart)
            assertEquals(listOf<InsertionMove>(only), s2.candidates)
            val s3 = s2.step(only)
            assertEquals(listOf(InsertionMove.Close), s3.candidates)
            checkResult(two, s3.step(InsertionMove.Close))
            only.part
        }
        assertEquals(setOf(0, 1), parts.toSet())
    }

    @Test
    fun undoRestoresCandidates() {
        val random = Random(7)
        for (arr in listOf(two, Arrangement.krupp(), ThreeCircles.nonKrupp)) {
            repeat(20) {
                val dart = random.nextInt(arr.dartCount)
                var state = CircleInsertion.start(arr, dart)
                val moves = ArrayList<Int>()
                while (!state.isClosed) {
                    val before = state.candidates
                    val i = random.nextInt(before.size)
                    val next = state.step(before[i])
                    assertEquals(state, next.undo())
                    moves += i
                    state = next
                }
                // undo step by step gives the states of a fresh replay of the same moves
                var replay = CircleInsertion.start(arr, dart)
                val history = ArrayList<CircleInsertion>()
                for (i in moves) {
                    history += replay
                    replay = replay.step(replay.candidates[i])
                }
                var back: CircleInsertion = state
                for (h in history.reversed()) {
                    back = back.undo()!!
                    assertEquals(h.candidates, back.candidates)
                    assertEquals(h.points, back.points)
                }
            }
        }
    }

    @Test
    fun insertingIntoTwoGivesAllThreeCircleArrangements() {
        val results = HashSet<Arrangement>()
        var count = 0
        for (dart in edges(two)) {
            val start = CircleInsertion.start(two, dart)
            enumerate(two, start) {
                results += it.canonical
                count++
            }
            assertEquals(countRaw(start), countOf(two, start), "lookahead keeps every closable threading")
        }
        assertEquals(all("n3-connected-all").map { it.canonical }.toSet(), results)
        println("2 circles: $count threadings, ${results.size} arrangements up to isomorphism")
    }

    private fun countOf(arr: Arrangement, start: CircleInsertion): Int {
        var c = 0
        enumerate(arr, start) { c++ }
        return c
    }

    @Test
    fun insertingIntoThreeGivesAllFourCircleArrangements() {
        val results = HashSet<Arrangement>()
        var count = 0
        for (arr in all("n3-connected-all")) {
            for (dart in edges(arr)) {
                val start = CircleInsertion.start(arr, dart)
                var here = 0
                enumerate(arr, start) {
                    results += it.canonical
                    here++
                }
                assertEquals(countRaw(start), here, "lookahead keeps every closable threading")
                count += here
            }
        }
        assertEquals(all("n4-connected-all").map { it.canonical }.toSet(), results)
        println("3 circles: $count threadings, ${results.size} arrangements up to isomorphism")
    }

    @Test
    fun insertingIntoFourGivesAllFiveCircleArrangements() {
        val mark = TimeSource.Monotonic.markNow()
        val distinct = HashSet<Arrangement>()
        var count = 0
        for (arr in all("n4-connected-all")) {
            // one start edge per edge orbit of the symmetries: the others give isomorphic results
            val edgeKey = { d: Int -> minOf(d, arr.alpha(d)) }
            val starts = edges(arr).distinctBy { d -> arr.automorphisms.minOf { edgeKey(it[d]) } }
            for (dart in starts) {
                enumerate(arr, CircleInsertion.start(arr, dart), check = false) {
                    distinct += it
                    count++
                }
            }
        }
        val results = distinct.map { it.canonical }.toSet()
        assertEquals(all("n5-connected-all").map { it.canonical }.toSet(), results)
        println("4 circles: $count threadings, ${results.size} arrangements up to isomorphism, ${mark.elapsedNow()}")
    }

    /** At every state, the candidates are exactly the moves after which some raw continuation closes. */
    @Test
    fun lookaheadIsExactOnSmallArrangements() {
        fun closable(s: CircleInsertion): Boolean = s.isClosed || s.rawMoves.any { closable(s.stepUnchecked(it)) }
        fun walk(s: CircleInsertion) {
            if (s.isClosed) return
            val expected = s.rawMoves.filter { closable(s.stepUnchecked(it)) }
            assertEquals(expected, s.candidates)
            for (it in s.candidates) walk(s.step(it))
        }
        for (arr in all("n3-connected-all")) for (dart in edges(arr)) walk(CircleInsertion.start(arr, dart))
        val four = all("n4-connected-all")
        for (arr in listOf(four.first(), four.last())) for (dart in edges(arr).take(4)) walk(CircleInsertion.start(arr, dart))
    }

    @Test
    fun isPossibleFromEveryEdge() {
        for (arr in all("n3-connected-all") + Arrangement.krupp()) {
            for (dart in 0 until arr.dartCount) assertTrue(CircleInsertion.isPossibleFrom(arr, dart))
        }
    }

    /** Random walks: the lookahead never strands, results are valid, removing the new circle gives the original. */
    @Test
    fun randomWalks() {
        val arrangements = all("n4-connected-all") + all("n5-connected-all").filterIndexed { i, _ -> i % 50 == 0 } +
            listOf("n8-great-all").mapNotNull { Examples.byName(it)?.arrangement(0) } + FurediPalastiFamily.generate(12)
        val random = Random(2026)
        val hitsBefore = CircleInsertion.searchLimitHits
        for (arr in arrangements) {
            repeat(8) {
                var state = CircleInsertion.start(arr, random.nextInt(arr.dartCount))
                while (!state.isClosed) {
                    val moves = state.candidates
                    assertTrue(moves.isNotEmpty(), "stranded in $arr after ${state.points}")
                    for (m in moves) {
                        if (m is InsertionMove.Cross) assertTrue(state.crossings(m.circle) < 2, "$m crosses a circle a third time")
                    }
                    state = state.step(moves.random(random))
                }
                checkResult(arr, state)
            }
        }
        assertEquals(hitsBefore, CircleInsertion.searchLimitHits, "the search limit was hit")
    }

    /** The largest bundled arrangements: candidate queries along random walks, timed. */
    @Test
    fun largeArrangementsTiming() {
        val arrangements = Examples.sets.filter { it.n >= 16 }.map { it.arrangement(0) }
        val random = Random(42)
        for (arr in arrangements) {
            CircleInsertion.largestSearch = 0
            var worst = 0L
            var total = 0L
            var queries = 0
            repeat(6) { walk ->
                var state = CircleInsertion.start(arr, random.nextInt(arr.dartCount))
                while (!state.isClosed) {
                    val mark = TimeSource.Monotonic.markNow()
                    val moves = state.candidates
                    val ms = mark.elapsedNow().inWholeMilliseconds
                    worst = maxOf(worst, ms)
                    total += ms
                    queries++
                    assertTrue(moves.isNotEmpty())
                    // never close early: long walks, where the lookahead has to reject most moves
                    // every other walk greedily crosses circles not crossed yet (the longest walks)
                    val crosses = moves.filterIsInstance<InsertionMove.Cross>()
                    val fresh = crosses.filter { state.crossings(it.circle) == 0 }
                    state = state.step(
                        when {
                            walk % 2 == 1 && fresh.isNotEmpty() -> fresh.random(random)
                            crosses.isNotEmpty() -> crosses.random(random)
                            else -> moves.single()
                        },
                    )
                }
                checkResult(arr, state)
            }
            println("n=${arr.n}: ${arr.crossingCount} crossings, $queries candidate queries, mean ${total / queries} ms, worst $worst ms, largest search ${CircleInsertion.largestSearch} states")
        }
    }
}

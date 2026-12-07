package org.bytefred.arrview.ui

import org.bytefred.arrview.core.FurediPalastiFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.InsertionPicture
import org.bytefred.arrview.core.LinhartOrtner
import org.bytefred.arrview.core.ThreeCircles
import org.bytefred.arrview.core.removeCircle
import org.bytefred.arrview.core.slotsAfterAdd
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Smoke test of insert mode through the state: random threading sessions (fixed seeds) on several
 * examples, with random undo steps, always close to a valid arrangement with one more circle; the
 * canvas picture of every state is computed too. Then removes and undo.
 */
class CircleEditSessionTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    private fun AppState.settle() = runBlocking { awaitLayout() }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun example(name: String, index: Int = 0): Arrangement = Examples.byName(name)!!.arrangement(index)

    private val arrangements = listOf(
        Arrangement.two(), ThreeCircles.chain, ThreeCircles.krupp, Examples.start.arrangement(),
        example("n4-connected-all", 3), example("n5-connected-all", 400), FurediPalastiFamily.generate(12),
    )

    @Test
    fun randomInsertSessionsAlwaysClose() {
        val random = Random(2026)
        val s = state()
        for (arr in arrangements) {
            s.load("test", arr)
            s.settle()
            val drawing = s.currentDrawing!!
            repeat(3) {
                val slots = s.circleSlots
                s.startInsertion(random.nextInt(arr.dartCount), random.nextDouble())
                var steps = 0
                var shown: InsertionPicture? = null
                while (true) {
                    val ins = s.insertion ?: break
                    val at = s.insertionAt
                    // the points stay where they were placed, in their order along every arc
                    assertEquals(at, InsertionPicture.fractions(ins, at).toList())
                    val pic = InsertionPicture(drawing, ins, at, shown)
                    shown?.let { assertEquals(it.points.take(pic.points.size), pic.points.take(it.points.size), "no point moves") }
                    shown = pic
                    assertTrue(ins.candidates.isNotEmpty(), "never stranded")
                    if (ins.previous != null && random.nextInt(5) == 0) s.undo()
                    else s.stepInsertion(ins.candidates.random(random), random.nextDouble().takeIf { random.nextBoolean() })
                    assertTrue(++steps <= 20 * arr.n, "closes")
                }
                val result = s.arrangement
                assertEquals(arr.n + 1, result.n)
                assertNull(LinhartOrtner.check(result.lists))
                assertEquals(arr, result.removeCircle(arr.n))
                assertEquals(slotsAfterAdd(slots), s.circleSlots)
                s.undo()
                assertEquals(arr, s.arrangement)
            }
            // removing every circle that can be, and undo
            for (c in 0 until arr.n) {
                val next = arr.removeCircle(c)
                s.removeCircle(c)
                assertEquals(next ?: arr, s.arrangement)
                if (next != null) s.undo()
                assertEquals(arr, s.arrangement)
            }
        }
    }
}

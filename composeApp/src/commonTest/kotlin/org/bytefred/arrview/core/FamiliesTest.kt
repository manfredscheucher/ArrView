package org.bytefred.arrview.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The generated families: what they claim for every offered n, and Füredi–Palásti against the bundled files. */
class FamiliesTest {
    @Test
    fun minTrianglesIsDigonFreeIntersectingWithCeil4nOver3Triangles() {
        val f = MinTrianglesFamily
        for (n in f.minN..f.maxN) {
            val arr = f.generate(n)
            assertEquals(n, arr.n, "n = $n")
            assertTrue(arr.isIntersecting, "n = $n intersecting")
            assertEquals(0, arr.digonCount, "n = $n digons")
            assertEquals((4 * n + 2) / 3, arr.triangleCount, "n = $n triangles")
        }
    }

    /** p3 of the line arrangement A_n, Table 1 of Füredi–Palásti (n ≥ 5); the great circles have twice as many. */
    private fun furediPalastiLineTriangles(n: Int): Int = when (n % 6) {
        0 -> n * n - 3 * n
        1, 5 -> n * n - 3 * n + 5
        2, 4 -> n * n - 3 * n + 8
        else -> n * n - 3 * n + 9
    } / 3

    @Test
    fun furediPalastiIsGreatWithTheTrianglesOfTable1() {
        val f = FurediPalastiFamily
        for (n in f.minN..f.maxN) {
            val arr = f.generate(n)
            assertEquals(n, arr.n, "n = $n")
            assertTrue(arr.isIntersecting, "n = $n intersecting")
            assertEquals(0, arr.digonCount, "n = $n digons")
            assertTrue(arr.isGreat, "n = $n great")
            // three lines: the Krupp arrangement; n = 4: 8 triangles as well
            val expected = when (n) {
                3, 4 -> 8
                else -> 2 * furediPalastiLineTriangles(n)
            }
            assertEquals(expected, arr.triangleCount, "n = $n triangles")
        }
    }

    @Test
    fun furediPalastiTrianglesTendToTwoThirdsNSquared() {
        var last = 0.0
        for (n in 6..42 step 6) {
            // p3 = 2n(n - 3)/3, so p3/n^2 = 2/3 - 2/n grows towards 2/3
            val ratio = FurediPalastiFamily.generate(n).triangleCount.toDouble() / (n * n)
            assertTrue(ratio > last && ratio < 2.0 / 3, "n = $n: $ratio")
            last = ratio
        }
    }

    @Test
    fun everyGeneratedArrangementHasTheFamilysProperties() {
        for (f in FAMILIES) for (n in f.minN..f.maxN) {
            val arr = f.generate(n)
            assertEquals(f.properties, propertiesOf(listOf(arr)), "${f.id} n = $n")
        }
    }

    @Test
    fun minTrianglesSixIsTheBundledN6Triangle() {
        assertTrue(MinTrianglesFamily.generate(6).isIsomorphicTo(Examples.start.arrangement()))
    }

    @Test
    fun nOutsideTheRangeIsRefused() {
        for (f in FAMILIES) {
            assertFailsWith<IllegalArgumentException> { f.generate(f.minN - 1) }
            assertFailsWith<IllegalArgumentException> { f.generate(f.maxN + 1) }
            assertFailsWith<IllegalArgumentException> { f.generate(-1) }
        }
    }

    @Test
    fun familyIdsAndNamesAreUnique() {
        assertEquals(FAMILIES.size, FAMILIES.map { it.id }.toSet().size)
        assertEquals(FAMILIES.size, FAMILIES.map { it.name }.toSet().size)
        for (f in FAMILIES) assertTrue(f.references.isNotEmpty() && f.minN <= f.maxN, f.id)
    }
}

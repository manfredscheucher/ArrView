package org.bytefred.arrview.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Wiring diagrams, Blanc's doubling and the view of a great-pseudocircle arrangement with a circle at infinity. */
class PseudolinesTest {
    private fun randomLines(n: Int, seed: Int): Pair<DoubleArray, DoubleArray> {
        val r = Random(seed)
        return DoubleArray(n) { r.nextDouble(-5.0, 5.0) } to DoubleArray(n) { r.nextDouble(-5.0, 5.0) }
    }

    @Test
    fun linesGiveTheGreatCirclesOfTheirNormals() {
        for (seed in 0 until 20) {
            val n = 3 + seed % 6
            val (s, b) = randomLines(n, seed)
            val wiring = WiringDiagram.ofLines(s, b).toGreat()
            // y = s x + b is s x - y + b = 0; the line at infinity has the normal (0, 0, 1)
            val circles = greatCircles(List(n) { doubleArrayOf(s[it], -1.0, b[it]) } + listOf(doubleArrayOf(0.0, 0.0, 1.0)))
            assertTrue(wiring.isGreat, "seed $seed great")
            assertTrue(wiring.isIsomorphicTo(circles), "seed $seed")
        }
    }

    @Test
    fun aWiringDiagramNeedsEveryPairToCrossOnce() {
        assertFailsWith<IllegalArgumentException> { WiringDiagram(3, intArrayOf(0, 1)) }
        assertFailsWith<IllegalArgumentException> { WiringDiagram(3, intArrayOf(0, 0, 1, 0)) }
        assertFailsWith<IllegalArgumentException> { WiringDiagram(3, intArrayOf(0, 2, 0)) }
    }

    @Test
    fun blancFamilyIsPerfect() {
        val f = BlancFamily
        // Blanc, Corollary 5.3 / Theorem 3: n = 4 and m 2^t + 2 for m = 4, 14, 20, 22, 26, up to maxN
        assertEquals(listOf(4, 6, 10, 16, 18, 22, 24, 28, 30, 34, 42), f.values)
        for (n in f.values) {
            val arr = f.generate(n)
            assertEquals(n, arr.n)
            assertTrue(arr.isIntersecting, "n = $n intersecting")
            assertTrue(arr.isGreat, "n = $n great")
            assertEquals(0, arr.digonCount, "n = $n digons")
            // simple: every crossing of exactly two circles, n(n - 1) crossings, n(n - 1) + 2 faces
            assertEquals(n * (n - 1) + 2, arr.faceCount, "n = $n faces")
            // n(n - 1)/3 projective triangles, doubled on the sphere
            assertEquals(2 * n * (n - 1) / 3, arr.triangleCount, "n = $n triangles")
        }
        assertFailsWith<IllegalArgumentException> { f.generate(12) }
    }

    @Test
    fun blancFigure7SeedsArePerfect() {
        // Figure 7: affine 3, 15, 21, 23, 27 pseudolines, with the line far away 4, 16, 22, 24, 28
        assertEquals(setOf(3, 15, 21, 23, 27), BlancFamily.SEEDS.keys)
        for (m in BlancFamily.SEEDS.keys) {
            val d = BlancFamily.seed(m)
            assertEquals(m * (m - 1) / 2, d.swaps.size, "m = $m")
            assertTrue(BlancFamily.isPerfect(d), "m = $m")
        }
    }

    @Test
    fun blancsDoublingWorksOnEveryWireWithOneParity() {
        // Lemma 4.1: any pseudoline touching n - 1 triangles (all of them here); the paper's geometry
        // fixes the parity of the rows, exactly one of the two reaches the bound
        for (m in BlancFamily.SEEDS.keys) {
            val d = BlancFamily.seed(m)
            for (w in 0 until m) {
                val perfect = (0..1).count { BlancFamily.isPerfect(d.doubled(w, it)) }
                assertEquals(1, perfect, "m = $m wire $w")
            }
        }
    }

    @Test
    fun blancSixteenIsSimmons() {
        val simmons = Examples.byName("n16-great-triangle-saturated-simmons")!!.arrangement(0)
        assertEquals(160, simmons.triangleCount)
        assertTrue(simmons.isIsomorphicTo(BlancFamily.generate(16)))
    }

    /** The arrangements the view is checked on: great ones of several sizes. */
    private fun greatSamples(): List<Pair<String, Arrangement>> =
        listOf(4, 6, 10).map { "blanc $it" to BlancFamily.generate(it) } +
            listOf(5, 9, 12).map { "fp $it" to FurediPalastiFamily.generate(it) } +
            listOf("n9-great-nonr-ringel", "n16-great-triangle-saturated-simmons").map { it to Examples.byName(it)!!.arrangement(0) }

    @Test
    fun theViewKeepsOneHemisphere() {
        for ((what, arr) in greatSamples()) for (c in 0 until arr.n) {
            val v = PseudolineView(arr, c)
            val n = arr.n
            assertEquals(2 * n - 2, v.boundarySize, what)
            // n - 1 pseudolines, every two cross once inside
            assertEquals(2 * n - 2 + (n - 1) * (n - 2) / 2, v.vertexCount, "$what c = $c vertices")
            for ((l, seq) in v.localSequences.withIndex()) {
                assertEquals((0 until n - 1).filter { it != l }.toSet(), seq.toSet(), "$what c = $c line $l")
                assertEquals(n - 2, seq.size)
                // its ends are opposite corners of the (2n - 2)-gon
                val path = v.lines[l]
                assertEquals(n - 1, (path.last() - path.first() + 2 * n - 2) % (2 * n - 2), "$what c = $c line $l ends")
            }
            // Euler on the sphere: V - E + F = 2 (the outer face included)
            assertEquals(2, v.vertexCount - v.edges.size + v.faces.size + 1, "$what c = $c Euler")
            // half of the faces of the arrangement (great: antipodal symmetry)
            assertEquals(arr.faceCount / 2, v.faces.size, "$what c = $c faces")
            // the boundary in the circle's order: each of its edges on one face, every other edge on two
            val onFaces = HashMap<Pair<Int, Int>, Int>()
            for (f in v.faces) for (i in f.indices) {
                val a = f[i]
                val b = f[(i + 1) % f.size]
                onFaces.merge(minOf(a, b) to maxOf(a, b), 1, Int::plus)
            }
            val boundary = (0 until v.boundarySize).map { minOf(it, (it + 1) % v.boundarySize) to maxOf(it, (it + 1) % v.boundarySize) }.toSet()
            assertEquals(v.edges.toSet(), onFaces.keys, "$what c = $c edges")
            for ((e, k) in onFaces) assertEquals(if (e in boundary) 1 else 2, k, "$what c = $c edge $e")
        }
    }

    @Test
    fun theViewOfTheLineAtInfinityGivesBackTheWiringDiagram() {
        for (seed in 0 until 10) {
            val n = 3 + seed % 5
            val (s, b) = randomLines(n, seed + 100)
            val d = WiringDiagram.ofLines(s, b)
            val v = PseudolineView(d.toGreat(), n)
            assertEquals(d.crossings.map { l -> l.map { it.first } }, v.localSequences, "seed $seed")
        }
    }

    @Test
    fun theTutteDrawingIsPlanar() {
        for ((what, arr) in greatSamples()) for (c in 0 until arr.n) {
            val v = PseudolineView(arr, c)
            val pos = v.layout(LayoutSettings())
            fun p(i: Int) = Point(pos[2 * i], pos[2 * i + 1])
            val segments = v.edges.map { (a, b) -> Triple(a, b, p(a) to p(b)) }
            for (i in segments.indices) for (j in i + 1 until segments.size) {
                val (a1, b1, s1) = segments[i]
                val (a2, b2, s2) = segments[j]
                if (a1 == a2 || a1 == b2 || b1 == a2 || b1 == b2) continue
                assertTrue(!properlyCross(s1.first, s1.second, s2.first, s2.second), "$what c = $c: edges $a1-$b1 and $a2-$b2 cross")
            }
            // the inner vertices lie strictly inside the polygon
            val polygon = (0 until v.boundarySize).map(::p)
            for (i in v.boundarySize until v.vertexCount) assertTrue(Drawing.contains(polygon, p(i)), "$what c = $c vertex $i")
        }
    }

    private fun properlyCross(a: Point, b: Point, c: Point, d: Point): Boolean {
        fun orient(p: Point, q: Point, r: Point) = (q.x - p.x) * (r.y - p.y) - (q.y - p.y) * (r.x - p.x)
        val o1 = orient(a, b, c)
        val o2 = orient(a, b, d)
        val o3 = orient(c, d, a)
        val o4 = orient(c, d, b)
        return o1 * o2 < 0 && o3 * o4 < 0
    }

    @Test
    fun theViewNeedsAGreatArrangement() {
        assertFailsWith<IllegalArgumentException> { PseudolineView(Examples.start.arrangement(), 0) }
    }
}

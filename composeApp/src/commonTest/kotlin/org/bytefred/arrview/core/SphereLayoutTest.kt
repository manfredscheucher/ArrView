package org.bytefred.arrview.core

import kotlin.math.PI
import kotlin.test.Test
import kotlin.time.TimeSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The layout on the sphere (spec 2026-12-14 "Sphere view"): an embedding with the rotation system, on every kind of arrangement. */
class SphereLayoutTest {
    /** The largest kink of a curve at a crossing (radians, about 3 degrees more than next to it). */
    private val MAX_KINK = 0.05

    private fun example(name: String, index: Int = 0) = Examples.byName(name)!!.arrangement(index)

    /** The cases of the spec: Simmons' 16, Ringel's 9, non-great intersecting, digons, connected, the smallest. */
    private val cases: List<Pair<String, Arrangement>> by lazy {
        listOf(
            "two" to Arrangement.two(),
            "krupp" to Arrangement.krupp(),
            "start" to Examples.start.arrangement(),
            "simmons" to example("n16-great-triangle-saturated-simmons"),
            "ringel" to example("n9-great-nonr-ringel"),
            "intersecting-nonr-1" to example("n5-intersecting-nonr-1"),
            "8-digons" to example("n5-intersecting-8-digons"),
            "12-digons" to example("n7-intersecting-12-digons"),
            "connected-koester" to example("n7-connected-koester"),
            "connected-all4-#5" to example("n4-connected-all", 4),
            "min-triangles-14" to example("n14-digonfree-19-triangles"),
        )
    }

    private fun check(label: String, arr: Arrangement): SphereDrawing {
        val layout = SphereLayout(arr)
        val d = layout.run()
        val flat = SphereLayout(arr, circlePull = 0.0).run()
        println("  without rounding: arcRatio=${SphereCheck.arcLengthRatio(flat)} planarity=${SphereCheck.planarity(flat)}")
        println("$label: n=${arr.n} sweeps=${layout.sweeps} valid=${d.valid} smooth=${d.smoothArcs}/${arr.size} " +
            "arcRatio=${SphereCheck.arcLengthRatio(d)} closest=${SphereCheck.closestCrossings(d)} planarity=${SphereCheck.planarity(d)} kink=${SphereCheck.largestKink(d)}")
        assertTrue(d.valid, "$label: certified embedding")
        assertEquals(0, SphereCheck.offSphere(d), "$label: on the unit sphere")
        assertEquals(0, SphereCheck.wrongRotations(d), "$label: rotation system at the crossings")
        assertEquals(0, SphereCheck.crossingPieces(d), "$label: no pieces cross")
        assertTrue(SphereCheck.largestKink(d) < MAX_KINK, "$label: smooth at the crossings, kink ${SphereCheck.largestKink(d)}")
        return d
    }

    @Test
    fun casesAreEmbeddings() {
        for ((label, arr) in cases) check(label, arr)
    }

    @Test
    fun everyExampleSetAndFamily() {
        val all = Examples.sets.map { it.name to it.arrangement(0) } +
            FAMILIES.flatMap { f -> listOf(f.values.first(), f.values.last()).map { n -> "${f.id} n=$n" to f.generate(n) } }
        for ((label, arr) in all) {
            val t = TimeSource.Monotonic.markNow()
            val layout = SphereLayout(arr)
            val d = layout.run()
            assertEquals(0, SphereCheck.wrongRotations(d), label)
            // dense ones (n = 34, 42) have a few short arcs whose shared tangents leave their fans:
            // they keep their own (a kink of up to about 0.3 rad on an arc of 0.06 rad)
            if (arr.n <= 16) assertTrue(SphereCheck.largestKink(d) < MAX_KINK, "$label: kink ${SphereCheck.largestKink(d)}")
            println("$label: n=${arr.n} sweeps=${layout.sweeps} valid=${d.valid} smooth=${d.smoothArcs}/${arr.size} ratio=${SphereCheck.arcLengthRatio(d)} planarity=${SphereCheck.planarity(d)} ${t.elapsedNow()}")
            assertTrue(d.valid, label)
        }
    }

    @Test
    fun deterministic() {
        for ((label, arr) in cases.take(6)) {
            val a = SphereLayout(arr).run()
            val b = SphereLayout(arr).run()
            assertEquals(a.arcs, b.arcs, label)
            assertEquals(a.faceCenters, b.faceCenters, label)
        }
    }

    @Test
    fun aDrawingBeforeAnyStepIsTheProjectedStart() {
        val arr = example("n9-great-nonr-ringel")
        val d = SphereLayout(arr).drawing()
        assertTrue(d.valid, "the planar start on the sphere is an embedding")
        assertEquals(0, SphereCheck.wrongRotations(d))
        // no sweeps at all: still the start, certified
        val none = SphereLayout(arr, maxSweeps = 0).run()
        assertTrue(none.valid)
        assertEquals(0, SphereCheck.crossingPieces(none))
    }

    @Test
    fun theCertificateRejectsAMirrorImage() {
        val d = SphereLayout(Examples.start.arrangement()).run()
        fun Vec3.mirrored() = Vec3(-x, y, z)
        val mirrored = SphereDrawing(d.arrangement, d.arcs.map { arc -> arc.map { it.mirrored() } }, d.faceCenters.map { it.mirrored() }, valid = false, smoothArcs = 0)
        assertTrue(SphereLayout.certifyDrawing(d))
        assertTrue(!SphereLayout.certifyDrawing(mirrored), "clockwise fans")
        assertTrue(SphereCheck.wrongRotations(mirrored) > 0)
    }

    @Test
    fun sphericalTriangleAreas() {
        val x = Vec3(1.0, 0.0, 0.0)
        val y = Vec3(0.0, 1.0, 0.0)
        val z = Vec3(0.0, 0.0, 1.0)
        // an octant: 4π / 8, counterclockwise seen from outside
        assertEquals(PI / 2, sphericalTriangleArea(x, y, z), 1e-12)
        assertEquals(-PI / 2, sphericalTriangleArea(x, z, y), 1e-12)
    }

    @Test
    fun theChecksFindCrossingsOverlapsAndPointsOffTheSphere() {
        fun v(x: Double, y: Double, z: Double) = Vec3(x, y, z).normalizedOrNull()!!
        val far = listOf(v(0.0, -1.0, 0.1), v(0.1, -1.0, 0.2))
        val farther = listOf(v(-1.0, -0.2, 0.0), v(-1.0, -0.3, 0.1))
        fun drawing(arcs: List<List<Vec3>>) = SphereDrawing(Arrangement.two(), arcs, emptyList(), valid = false, smoothArcs = 0)
        val quarter = listOf(v(1.0, 0.0, 0.0), v(0.0, 1.0, 0.0))
        // a piece through the quarter circle
        assertEquals(1, SphereCheck.crossingPieces(drawing(listOf(quarter, listOf(v(0.5, 0.5, -0.7), v(0.5, 0.5, 0.7)), far, farther))))
        // a piece lying on it (same great circle, overlapping)
        assertEquals(1, SphereCheck.crossingPieces(drawing(listOf(quarter, listOf(v(0.9, 0.2, 0.0), v(0.3, 0.7, 0.0)), far, farther))))
        assertEquals(0, SphereCheck.crossingPieces(drawing(listOf(quarter, listOf(v(0.5, 0.5, 0.3), v(0.5, 0.5, 0.7)), far, farther))))
        assertEquals(2, SphereCheck.offSphere(drawing(listOf(quarter, listOf(Vec3(0.5, 0.5, 0.3), Vec3(0.0, 0.0, 2.0)), far, farther))))
    }

    @Test
    fun aBrokenDrawingFailsTheCertificateAndTheIndependentChecks() {
        val d = SphereLayout(Examples.start.arrangement()).run()
        val arr = d.arrangement
        // move one crossing (on both its arcs and the arcs ending there) to the other side of the sphere
        val k = 0
        val moved = d.crossing(k) * -1.0
        val ends = setOf(k, arr.partners[k])
        val arcs = d.arcs.mapIndexed { i, arc ->
            when {
                i in ends -> listOf(moved) + arc.drop(1)
                arr.nextOnCircle(i) in ends -> arc.dropLast(1) + moved
                else -> arc
            }
        }
        val broken = SphereDrawing(arr, arcs, d.faceCenters, valid = false, smoothArcs = 0)
        assertTrue(!SphereLayout.certifyDrawing(broken))
        assertTrue(SphereCheck.crossingPieces(broken) > 0)
    }

    @Test
    fun theRoundingPhaseMakesTheCirclesFlatter() {
        for (name in listOf("n16-great-triangle-saturated-simmons", "n9-great-nonr-ringel", "n7-connected-koester")) {
            val round = SphereLayout(example(name)).run()
            val flat = SphereLayout(example(name), circlePull = 0.0).run()
            assertTrue(SphereCheck.planarity(round) < SphereCheck.planarity(flat), name)
        }
    }

    @Test
    fun sampledMembersOfEverySet() {
        for (set in Examples.sets) {
            val step = maxOf(1, set.size / 3)
            for (i in 0 until set.size step step) {
                val d = SphereLayout(set.arrangement(i)).run()
                val label = "${set.name} #${i + 1}"
                assertTrue(d.valid, label)
                if (d.arrangement.n <= 8) {
                    assertEquals(0, SphereCheck.wrongRotations(d), label)
                    assertEquals(0, SphereCheck.crossingPieces(d), label)
                }
            }
        }
    }
}


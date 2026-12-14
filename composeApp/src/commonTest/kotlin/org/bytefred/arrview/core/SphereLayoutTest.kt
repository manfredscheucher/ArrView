package org.bytefred.arrview.core

import kotlin.math.PI
import kotlin.test.Test
import kotlin.time.TimeSource
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The layout on the sphere (spec 2026-12-14 "Sphere view"): an embedding with the rotation system, on every kind of arrangement. */
class SphereLayoutTest {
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
        println("$label: n=${arr.n} sweeps=${layout.sweeps} valid=${d.valid} smooth=${d.smoothArcs}/${arr.size} " +
            "arcRatio=${SphereCheck.arcLengthRatio(d)} closest=${SphereCheck.closestCrossings(d)}")
        assertTrue(d.valid, "$label: certified embedding")
        assertEquals(0, SphereCheck.offSphere(d), "$label: on the unit sphere")
        assertEquals(0, SphereCheck.wrongRotations(d), "$label: rotation system at the crossings")
        assertEquals(0, SphereCheck.crossingPieces(d), "$label: no pieces cross")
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
            println("$label: n=${arr.n} sweeps=${layout.sweeps} valid=${d.valid} smooth=${d.smoothArcs}/${arr.size} ratio=${SphereCheck.arcLengthRatio(d)} ${t.elapsedNow()}")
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
}

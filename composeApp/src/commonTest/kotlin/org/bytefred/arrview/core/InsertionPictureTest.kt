package org.bytefred.arrview.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The picture of a pseudocircle being threaded in ([InsertionPicture]): where the canvas draws it and what a click picks. */
class InsertionPictureTest {
    private fun drawing(arr: Arrangement, model: DrawModel = DrawModel.MODEL2): Drawing =
        ArrangementLayout(arr, model, arr.defaultOuterFace(model)).layout(LayoutSettings())

    private val examples: List<Arrangement> = listOf(
        Arrangement.two(), ThreeCircles.krupp, ThreeCircles.nonKrupp, ThreeCircles.chain, Examples.start.arrangement(),
    ) + Examples.byName("n4-connected-all")!!.let { s -> (0 until s.size step 7).map(s::arrangement) }

    /** Where the segments ab and pq cross (strictly inside both), or null. */
    private fun cross(a: Point, b: Point, p: Point, q: Point): Point? {
        val r = b - a
        val s = q - p
        val den = r.x * s.y - r.y * s.x
        if (den == 0.0) return null
        val ap = p - a
        val u = (ap.x * s.y - ap.y * s.x) / den
        val v = (ap.x * r.y - ap.y * r.x) / den
        return if (u > 0.0 && u < 1.0 && v > 0.0 && v < 1.0) a + r * u else null
    }

    /** Number of crossings between two polylines away from the points of the curve [ends] (chords meet there). */
    private fun crossings(u: List<Point>, v: List<Point>, ends: List<Point>, eps: Double): Int {
        var count = 0
        for (i in 0 until u.size - 1) for (j in 0 until v.size - 1) {
            val at = cross(u[i], u[i + 1], v[j], v[j + 1]) ?: continue
            if (ends.none { (it - at).length < eps }) count++
        }
        return count
    }

    /** Checks the picture of [ins]: finite, one piece per candidate crossing, every piece and the start point pick their move. */
    private fun check(d: Drawing, ins: CircleInsertion): InsertionPicture {
        val pic = InsertionPicture(d, ins)
        assertEquals(ins.points.size, pic.points.size)
        for (line in pic.chords + pic.pieces.map { it.second } + listOf(pic.points)) {
            assertTrue(line.all { it.x.isFinite() && it.y.isFinite() }, "finite points")
        }
        assertEquals(ins.candidates.filterIsInstance<InsertionMove.Cross>(), pic.pieces.map { it.first })
        assertEquals(InsertionMove.Close in ins.candidates, pic.canClose)
        if (pic.canClose) assertEquals(InsertionMove.Close, pic.moveAt(pic.start, 1e-6))
        for ((move, line) in pic.pieces) {
            assertTrue(line.size >= 2)
            val mid = InsertionPicture.along(line, 0.5)
            val picked = pic.moveAt(mid, 1e-6)
            assertTrue(picked is InsertionMove.Cross, "$move picked $picked")
            // the same arc piece: the same edge, maybe in the other direction (at the start); model 1
            // draws the two arcs of a digon on top of each other
            if (d.model == DrawModel.MODEL2) assertEquals(d.arrangement.arcOfDart(move.dart), d.arrangement.arcOfDart(picked.dart))
        }
        assertEquals(if (ins.isClosed) ins.points.size else ins.points.size - 1, pic.chords.size)
        return pic
    }

    @Test
    fun randomSessionsGivePicturesThatPickTheirMoves() {
        val random = Random(7)
        for (arr in examples) for (model in listOf(DrawModel.MODEL2, DrawModel.MODEL1)) {
            if (model == DrawModel.MODEL1 && !arr.hasModel1) continue
            val d = drawing(arr, model)
            repeat(4) {
                var ins = CircleInsertion.start(arr, random.nextInt(arr.dartCount))
                var steps = 0
                while (!ins.isClosed) {
                    check(d, ins)
                    ins = ins.step(ins.candidates.random(random))
                    assertTrue(++steps <= 2 * arr.n + 1)
                }
                check(d, ins)
            }
        }
    }

    @Test
    fun theChordsOfTheNewCurveStayInTheirFacesAndDoNotCrossInModel2() {
        val random = Random(11)
        var chords = 0
        var crossing = 0
        var leaving = 0
        val five = Examples.byName("n5-connected-all")!!.let { s -> (0 until s.size step 97).map(s::arrangement) }
        for (arr in examples + five) {
            val d = drawing(arr)
            repeat(6) {
                var ins = CircleInsertion.start(arr, random.nextInt(arr.dartCount))
                while (!ins.isClosed) ins = ins.step(ins.candidates.random(random))
                val pic = InsertionPicture(d, ins)
                val eps = 1e-6 * (d.bounds[2] - d.bounds[0])
                for (i in pic.chords.indices) for (j in i + 1 until pic.chords.size) {
                    if (crossings(pic.chords[i], pic.chords[j], pic.points, eps) > 0) crossing++
                }
                // inside their faces: a chord meets the arcs only at the curve's points
                for (chord in pic.chords) for (arc in d.arcLines) if (crossings(chord, arc, pic.points, eps) > 0) leaving++
                chords += pic.chords.size
            }
        }
        assertTrue(chords > 100)
        assertEquals(0, crossing, "chord pairs that cross")
        assertEquals(0, leaving, "chords that cross an arc")
    }

    @Test
    fun pointsOnAnArcAreSpreadEvenly() {
        val line = listOf(Point(0.0, 0.0), Point(2.0, 0.0), Point(2.0, 2.0))
        assertEquals(Point(1.0, 0.0), InsertionPicture.along(line, 0.25))
        assertEquals(Point(2.0, 1.0), InsertionPicture.along(line, 0.75))
        assertEquals(listOf(Point(1.0, 0.0), Point(2.0, 0.0), Point(2.0, 1.0)), InsertionPicture.subLine(line, 0.25, 0.75))
    }
}

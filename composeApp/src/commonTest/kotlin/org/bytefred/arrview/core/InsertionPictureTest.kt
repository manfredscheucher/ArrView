package org.bytefred.arrview.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The picture of a pseudocircle being threaded in ([InsertionPicture]): where the canvas draws it and what a click picks. */
class InsertionPictureTest {
    private companion object {
        /** Canvas width (pixels) the label tests assume the drawing fills, and the label's offset and radius on it. */
        const val CANVAS = 700.0
        const val LABEL_OFFSET = 14.0
        const val LABEL_RADIUS = 10.0
    }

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
            // (boxes first: the chords have many points)
            if (maxOf(u[i].x, u[i + 1].x) < minOf(v[j].x, v[j + 1].x) || minOf(u[i].x, u[i + 1].x) > maxOf(v[j].x, v[j + 1].x)) continue
            if (maxOf(u[i].y, u[i + 1].y) < minOf(v[j].y, v[j + 1].y) || minOf(u[i].y, u[i + 1].y) > maxOf(v[j].y, v[j + 1].y)) continue
            val at = cross(u[i], u[i + 1], v[j], v[j + 1]) ?: continue
            if (ends.none { (it - at).length < eps }) count++
        }
        return count
    }

    /**
     * Checks the picture of [ins] (lending it the chords of [reuse], as the canvas does): finite,
     * one piece per candidate crossing, every piece and the start point pick their move.
     */
    private fun check(d: Drawing, ins: CircleInsertion, reuse: InsertionPicture? = null): InsertionPicture {
        val pic = InsertionPicture(d, ins, reuse = reuse)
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
                var last: InsertionPicture? = null
                while (!ins.isClosed) {
                    last = check(d, ins, last)
                    ins = ins.step(ins.candidates.random(random))
                    assertTrue(++steps <= 2 * arr.n + 1)
                }
                check(d, ins, last)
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
        // (outer face chords around each other: they crossed once)
        val nested = Examples.byName("n4-intersecting-digongraphs")!!.let { s -> (0 until s.size step 2).map(s::arrangement) }
        for (arr in examples + five + nested) {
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

    /** The largest turn (radians) between consecutive segments of [line], segments shorter than [tiny] skipped. */
    private fun sharpestTurn(line: List<Point>, tiny: Double): Double {
        val dirs = line.zipWithNext { a, b -> b - a }.filter { it.length > tiny }
        return dirs.zipWithNext { u, v -> abs(atan2(u.x * v.y - u.y * v.x, u.dot(v))) }.maxOrNull() ?: 0.0
    }

    /** A random closed walk from a random start on [arr], with random click points (fractions along the arcs). */
    private fun randomWalk(arr: Arrangement, random: Random): Pair<CircleInsertion, List<Double>> {
        var ins = CircleInsertion.start(arr, random.nextInt(arr.dartCount))
        val at = mutableListOf(random.nextDouble())
        while (!ins.isClosed) {
            val move = ins.candidates.random(random)
            if (move is InsertionMove.Cross) at += InsertionPicture.place(ins, at, move, random.nextDouble())
            ins = ins.step(move)
        }
        return ins to at
    }

    /** Random closed sessions on the examples in model 2, every chord with its face. */
    private fun sessions(seed: Int, perArrangement: Int): List<Triple<Drawing, InsertionPicture, List<Int>>> {
        val random = Random(seed)
        return (examples + ThreeCircles.nonKrupp.removeCircle(0)!!).flatMap { arr ->
            val d = drawing(arr)
            List(perArrangement) {
                val (ins, at) = randomWalk(arr, random)
                val pts = ins.points
                val faces = (1 until pts.size).map { arr.faceOfDart[pts[it].dart] } + arr.faceOfDart[pts[0].dart]
                Triple(d, InsertionPicture(d, ins, at), faces)
            }
        }
    }

    @Test
    fun chordsAreSmoothKeepAwayFromTheBoundaryAndStayOnTheCanvas() {
        var worstTurn = 0.0
        var worstClearance = Double.MAX_VALUE
        var outside = 0
        for ((d, pic, faces) in sessions(5, 6)) {
            val (minX, minY, maxX, maxY) = d.bounds.toList()
            val size = maxOf(maxX - minX, maxY - minY)
            val m = InsertionPicture.BOX_MARGIN * size
            for ((chord, f) in pic.chords.zip(faces)) {
                if (chord.any { it.x < minX - m || it.x > maxX + m || it.y < minY - m || it.y > maxY + m }) outside++
                if (f == d.outerFace) continue
                // away from the ends (an inradius of the face): smooth, and well off the face's boundary
                val poly = d.polygons[f]
                val r = d.inradius(f)
                val lengths = chord.zipWithNext { a, b -> (b - a).length }.runningFold(0.0) { x, y -> x + y }
                val inner = chord.filterIndexed { i, _ -> minOf(lengths[i], lengths.last() - lengths[i]) >= r }
                worstTurn = maxOf(worstTurn, sharpestTurn(inner, 2e-3 * size))
                for (p in inner) {
                    val clear = poly.indices.minOf { Drawing.distanceToSegment(p, poly[it], poly[(it + 1) % poly.size]) } / r
                    worstClearance = minOf(worstClearance, clear)
                }
            }
        }
        assertEquals(0, outside, "chords leaving the box around the drawing")
        // (the old radial chords had Z turns of 120 degrees and more)
        assertTrue(worstTurn < PI / 3, "sharpest turn ${worstTurn * 180 / PI} degrees")
        assertTrue(worstClearance > 0.1, "closest to the boundary: $worstClearance inradii")
    }

    /**
     * The sharpest corner (radians) of [line] as seen at [step]: the turn between consecutive pieces
     * of [step] length along it, not counting the first and last [skip] (where it leaves its ends).
     */
    private fun corner(line: List<Point>, step: Double, skip: Double): Double {
        val total = line.zipWithNext { a, b -> (b - a).length }.sum()
        val at = generateSequence(skip) { it + step }.takeWhile { it <= total - skip }.map { InsertionPicture.along(line, it / total) }.toList()
        val dirs = at.zipWithNext { a, b -> b - a }
        return dirs.zipWithNext { u, v -> abs(atan2(u.x * v.y - u.y * v.x, u.dot(v))) }.maxOrNull() ?: 0.0
    }

    @Test
    fun sharpCornersAreRare() {
        // random walks over small arrangements and a sample of n = 5, also in the outer face; corners
        // as seen at 2 pixels on a 700 pixel canvas, not within 7 pixels of a chord's ends
        val random = Random(23)
        val five = Examples.byName("n5-connected-all")!!.let { s -> (0 until s.size step 82).map(s::arrangement) }
        var chords = 0
        var sharp = 0
        var worst = 0.0
        for (arr in examples + five) {
            val d = drawing(arr)
            val size = maxOf(d.bounds[2] - d.bounds[0], d.bounds[3] - d.bounds[1])
            repeat(4) {
                val (ins, at) = randomWalk(arr, random)
                for (chord in InsertionPicture(d, ins, at, labels = labelDiscs(d)).chords) {
                    val turn = corner(chord, 2 * size / CANVAS, 7 * size / CANVAS)
                    worst = maxOf(worst, turn)
                    if (turn > PI / 4) sharp++
                    chords++
                }
            }
        }
        println("$chords chords, $sharp with a corner over 45 degrees, the sharpest ${worst * 180 / PI} degrees")
        assertTrue(chords > 500)
        // (14 of 506 before the points of the chords were spread evenly now and then, 2 after: tight
        // U-turns of a few pixels between close ends)
        assertTrue(sharp * 150 <= chords, "$sharp of $chords chords with a corner over 45 degrees")
    }

    /**
     * The label discs of [d] as on a canvas showing it [CANVAS] pixels wide: one digit numbers
     * [LABEL_OFFSET] pixels off their curve, [LABEL_RADIUS] pixels around.
     */
    private fun labelDiscs(d: Drawing): List<InsertionPicture.Disc> {
        val size = maxOf(d.bounds[2] - d.bounds[0], d.bounds[3] - d.bounds[1])
        return InsertionPicture.labelDiscs(d, CANVAS / size, LABEL_OFFSET, List(d.arrangement.n) { LABEL_RADIUS })
    }

    /** The chord segments of [pic] that run through one of [discs], not counting those within two radii of the chord's ends. */
    private fun throughLabels(pic: InsertionPicture, discs: List<InsertionPicture.Disc>): Int = pic.chords.sumOf { chord ->
        discs.sumOf { (center, radius) ->
            chord.zipWithNext().count { (p, q) ->
                Drawing.distanceToSegment(center, p, q) < radius &&
                    minOf((p - chord.first()).length, (p - chord.last()).length) > 2 * radius
            }
        }
    }

    @Test
    fun chordsKeepOutOfTheCircleNumbers() {
        val random = Random(17)
        var without = 0
        var with = 0
        var crossing = 0
        for (arr in examples) {
            val d = drawing(arr)
            val discs = labelDiscs(d)
            repeat(3) {
                val (ins, at) = randomWalk(arr, random)
                val plain = InsertionPicture(d, ins, at)
                val pic = InsertionPicture(d, ins, at, labels = discs)
                if (it == 0) {
                    // a picture with other labels lends no chords, one with the same labels all
                    assertEquals(pic.chords, InsertionPicture(d, ins, at, reuse = plain, labels = discs).chords)
                    val again = InsertionPicture(d, ins, at, reuse = pic, labels = discs)
                    assertTrue(again.chords.indices.all { k -> again.chords[k] === pic.chords[k] })
                }
                // still inside their faces and apart
                val eps = 1e-6 * (d.bounds[2] - d.bounds[0])
                for (k in pic.chords.indices) for (l in k + 1 until pic.chords.size) crossing += crossings(pic.chords[k], pic.chords[l], pic.points, eps)
                for (chord in pic.chords) for (arc in d.arcLines) crossing += crossings(chord, arc, pic.points, eps)
                without += throughLabels(plain, discs)
                with += throughLabels(pic, discs)
            }
        }
        println("chord segments through labels: $without without, $with with the labels as obstacles")
        assertEquals(0, crossing, "crossings of the chords with each other and the arcs")
        assertTrue(without > 0, "the sessions should run over labels without obstacles")
        assertTrue(with * 10 <= without, "with the labels as obstacles: $with segments through them, without: $without")
    }

    @Test
    fun labelDiscsSitWhereTheCanvasDrawsTheNumbers() {
        val d = drawing(ThreeCircles.krupp)
        val discs = InsertionPicture.labelDiscs(d, 50.0, 14.0, listOf(10.0, 10.0, 12.0))
        assertEquals(3, discs.size)
        for ((c, disc) in discs.withIndex()) {
            val (at, outward) = d.labels[c]
            assertTrue((disc.center - (at + outward * (14.0 / 50))).length < 1e-12)
        }
        assertEquals(12.0 / 50, discs[2].radius, 1e-12)
    }

    @Test
    fun pointsOnAnArcAreSpreadEvenly() {
        val line = listOf(Point(0.0, 0.0), Point(2.0, 0.0), Point(2.0, 2.0))
        assertEquals(Point(1.0, 0.0), InsertionPicture.along(line, 0.25))
        assertEquals(Point(2.0, 1.0), InsertionPicture.along(line, 0.75))
        assertEquals(listOf(Point(1.0, 0.0), Point(2.0, 0.0), Point(2.0, 1.0)), InsertionPicture.subLine(line, 0.25, 0.75))
    }
}

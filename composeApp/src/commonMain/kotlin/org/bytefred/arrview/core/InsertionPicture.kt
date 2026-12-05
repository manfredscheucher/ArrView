package org.bytefred.arrview.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where the canvas draws a [CircleInsertion] over a [drawing] of its arrangement (world
 * coordinates): the points of the new curve, its chords so far, and the arc pieces of the
 * candidate moves.
 *
 * The positions are the UI's choice (the insertion is combinatorial). Point i sits at fraction
 * `at[i]` of its arc's length, counted from the arc's crossing k ([Drawing.arcLines]); the UI keeps
 * where the user clicked ([startFraction], [place]). Without valid fractions for an arc (missing,
 * or not in the order of the points along it) the `m` points on it sit at `1/(m+1), .., m/(m+1)`.
 *
 * The chords of one face are drawn together, in two stages. First a route that stays inside: in a
 * bounded face the shortest path through the triangles of the face polygon (ear clipping made
 * Delaunay by flips), each chord through its own slot of every diagonal it crosses, the slots in
 * the order of the chords' ends, so routes do not cross ([triangleRoutes]). In the outer face, and
 * where that fails, a chord goes around a center c: in a bounded face the straight chord of a unit
 * disc mapped into it radially, in the outer face around the center of the outer boundary the
 * shorter way, between the outer boundary and a box [BOX_MARGIN] around the drawing (so it stays on
 * the fitted canvas), the farther out the more angle it spans ([route]). Then the routes are
 * relaxed ([relax]): the points move toward where the chord bends least, away from the boundary
 * and the other chords, and the chord leaves its ends square to the arcs (so the chords on both
 * sides of a point line up); at the end each chord is averaged and its corners cut. A step that
 * would make a chord cross the boundary, another chord or itself is not taken, so what the route
 * had right (inside, no crossings) stays right. A model 1 digon (no area) gets a straight chord.
 *
 * The circle number [labels] (discs, see [labelDiscs]) are obstacles: in the outer face the first
 * route runs outside the labels next to the drawing (the box grows to leave room beyond them), the
 * relaxation pushes a chord out of the labels and a bit away from them, and no step lets more of it
 * run through a label. A chord with an end under or next to a label ignores that label. During the
 * relaxation the points of a chord are spread evenly along it now and then (they bunch up, and
 * the needles cut between them left kinks).
 *
 * [reuse], a picture of an earlier state over the same drawing and labels, lends its relaxed chords
 * of faces whose chords did not change.
 */
class InsertionPicture(
    val drawing: Drawing,
    val insertion: CircleInsertion,
    at: List<Double> = emptyList(),
    reuse: InsertionPicture? = null,
    val labels: List<Disc> = emptyList(),
) {
    /** A disc (world coordinates) the chords keep out of: where a circle number is drawn. */
    data class Disc(val center: Point, val radius: Double)

    private val arr = insertion.arrangement

    init {
        require(drawing.arrangement == arr) { "the drawing shows another arrangement" }
        require(drawing.arcLines.size == arr.size && drawing.arcLines.all { it.size >= 2 }) { "the drawing has no arcs" }
    }

    /** Where every point of the curve lies along its arc, as a fraction of the arc's length from crossing k. */
    private val fractions: DoubleArray = fractions(insertion, at)

    /** The arc (index k) of the edge of dart [a]. */
    private fun arcOf(a: Int) = arr.arcOfDart(a)

    /** Every point of the curve ([CircleInsertion.points]); the first is the start point. */
    val points: List<Point> = insertion.points.mapIndexed { i, p -> along(drawing.arcLines[arcOf(p.dart)], fractions[i]) }

    /** The start point P. */
    val start: Point get() = points[0]

    /** The relaxed chords per face, keyed by the face and the ends of its chords in order. */
    private val faceChords = HashMap<Pair<Int, List<Point>>, List<List<Point>>>()

    /** The chords of the curve in order, each a polyline (closed: also the last one back to P). */
    val chords: List<List<Point>> = run {
        val pts = insertion.points
        // (face, from, to) of every chord
        val ends = buildList {
            for (i in 1 until pts.size) add(Triple(arr.faceOfDart[pts[i].dart], points[i - 1], points[i]))
            if (insertion.isClosed) add(Triple(arr.faceOfDart[pts[0].dart], points.last(), points[0]))
        }
        val result = arrayOfNulls<List<Point>>(ends.size)
        for ((f, indices) in ends.indices.groupBy { ends[it].first }) {
            val key = f to indices.flatMap { listOf(ends[it].second, ends[it].third) }
            val lines = reuse?.takeIf { it.drawing === drawing && it.labels == labels }?.faceChords?.get(key)
                ?: try {
                    chordsIn(f, indices.map { ends[it].second to ends[it].third })
                } catch (_: RuntimeException) {
                    // a face the geometry cannot handle (a bug) gets straight chords, the rest still works
                    indices.map { listOf(ends[it].second, ends[it].third) }
                }
            faceChords[key] = lines
            for ((j, i) in indices.withIndex()) result[i] = lines[j]
        }
        result.map { it!! }
    }

    /** The candidate crossings with their arc pieces (polylines). */
    val pieces: List<Pair<InsertionMove.Cross, List<Point>>> =
        insertion.candidates.filterIsInstance<InsertionMove.Cross>().map { it to piece(it) }

    /** Whether closing at the start point is a candidate. */
    val canClose: Boolean = InsertionMove.Close in insertion.candidates

    /** The piece of the edge of [move]'s dart between the curve points next to its part. */
    private fun piece(move: InsertionMove.Cross): List<Point> {
        val (s0, s1) = partBounds(insertion, fractions, move)
        return subLine(drawing.arcLines[arcOf(move.dart)], s0, s1)
    }

    /**
     * The move a click at [p] means: [InsertionMove.Close] within [radius] of the start point if it
     * is a candidate, else the candidate piece nearest to [p] within [radius]. An arc piece that is
     * a candidate in both directions (at the start, an edge of both faces) is crossed from the side
     * of [p].
     */
    fun moveAt(p: Point, radius: Double): InsertionMove? {
        if (canClose && (p - start).length <= radius) return InsertionMove.Close
        val near = pieces.map { (move, line) -> move to Drawing.distanceToPolyline(p, line) }.filter { it.second <= radius }
        val best = near.minByOrNull { it.second } ?: return null
        val same = near.filter { it.second <= best.second + 1e-9 }.map { it.first }
        if (same.size == 1) return best.first
        val side = drawing.faceAt(p, 0.0)
        return same.firstOrNull { arr.faceOfDart[it.dart] == side } ?: best.first
    }

    /** Where the new point of [move] goes for a click at [p] ([place] of its arc fraction). */
    fun placeAt(move: InsertionMove.Cross, p: Point): Double =
        place(insertion, fractions, move, fractionOn(drawing.arcLines[arcOf(move.dart)], p))

    /** The chords in face [f] from and to the given points, routed and relaxed together. */
    private fun chordsIn(f: Int, ends: List<Pair<Point, Point>>): List<List<Point>> {
        val outer = f == drawing.outerFace
        val poly = if (outer) Drawing.flatten(drawing.outerBoundary) else drawing.polygons.getOrNull(f).orEmpty()
        if (poly.size < 3) return ends.map { (a, b) -> listOf(a, b) }
        val c = when {
            outer -> Point(poly.sumOf { it.x } / poly.size, poly.sumOf { it.y } / poly.size)
            else -> drawing.faceCenters.getOrNull(f)?.takeIf { Drawing.contains(poly, it) } ?: drawing.interiorPoint(f)
                ?: return ends.map { (a, b) -> listOf(a, b) }
        }
        val (minX, minY, maxX, maxY) = drawing.bounds.toList()
        val size = maxOf(maxX - minX, maxY - minY)
        val margin = BOX_MARGIN * size
        // the labels in this face; the outer face's box leaves room beyond them
        val discs = labels.filter { (center, radius) ->
            Drawing.contains(poly, center) != outer || poly.indices.any { Drawing.distanceToSegment(center, poly[it], poly[(it + 1) % poly.size]) < radius }
        }
        val box = doubleArrayOf(minX - margin, minY - margin, maxX + margin, maxY + margin)
        if (outer) for ((center, radius) in discs) {
            val room = radius * (1 + LABEL_ROOM)
            box[0] = minOf(box[0], center.x - room)
            box[1] = minOf(box[1], center.y - room)
            box[2] = maxOf(box[2], center.x + room)
            box[3] = maxOf(box[3], center.y + room)
        }
        // a label over (or next to) an end of a chord cannot be avoided: that chord ignores it
        val own = ends.map { (a, b) -> discs.filter { (center, radius) -> minOf((a - center).length, (b - center).length) > radius * (1 + LABEL_ROOM) } }
        val walls = Walls(poly, if (outer) box else null, own)
        val eps = 1e-9 * size
        // a first route that stays inside: a bounded face through its triangles; else (or if that
        // fails) around c, finer where the coarse one leaves the face
        var first = (if (outer) null else triangleRoutes(poly, ends)) ?: ends.mapIndexed { i, (a, b) -> route(poly, c, outer, box, a, b, COARSE_SAMPLES, discs = own[i]) }
        // a straight route along the boundary (both ends on one segment of it) gets a bump into the face
        first = first.map { line ->
            val (a, b) = line.first() to line.last()
            if (line.size > 2 || valid(listOf(line), walls, eps)) return@map line
            val h = 0.25 * (b - a).length
            val bumped = listOf(a, a + normal(poly, outer, a) * h, b + normal(poly, outer, b) * h, b)
            if (valid(first.map { if (it === line) bumped else it }, walls, eps)) bumped else line
        }
        if (!valid(first, walls, eps)) first = ends.mapIndexed { i, (a, b) -> route(poly, c, outer, box, a, b, CHORD_SAMPLES, discs = own[i]) }
        // outer chords that still cross: each above the chords within its angle
        if (outer && !valid(first, walls, eps)) {
            val nested = ends.indices.zip(levels(c, ends)) { i, level -> route(poly, c, true, box, ends[i].first, ends[i].second, CHORD_SAMPLES, level, own[i]) }
            if (valid(nested, walls, eps)) first = nested
        }
        val lines = first.map { spread(it, ROUTE_POINTS) }
        val clearance = if (outer) OUTER_CLEARANCE * margin else CLEARANCE * drawing.inradius(f)
        // every chord leaves its ends square to the arc (the chords on both sides of a point line up)
        val normals = lines.map { normal(poly, outer, it.first()) to normal(poly, outer, it.last()) }
        return relax(lines, normals, walls, clearance, eps)
    }

    companion object {
        /** Points of a first route around c at least: coarse, then [CHORD_SAMPLES] where a coarse one leaves its face. */
        private const val COARSE_SAMPLES = 12
        private const val CHORD_SAMPLES = 32

        /** The routes' slots on a diagonal keep this fraction of it (of a slot) off its ends (the other slots). */
        private const val PORTAL_MARGIN = 0.12

        /** About this many points per first route when the relaxation starts (twice that and more after its levels). */
        private const val ROUTE_POINTS = 16

        /** The first route keeps this distance from the boundary, relative to its distance from c. */
        private const val GAP = 0.15

        /** How often a step of a first route is halved at most. */
        private const val MAX_REFINE = 6

        /** The box around the drawing that the outer face's chords stay in, relative to the drawing's size. */
        const val BOX_MARGIN = 0.04

        /** A chord keeps this many radii of a label off the label at least. */
        private const val LABEL_GAP = 0.3

        /** The box reaches at least this many radii of a label beyond the label (room for a chord around it). */
        private const val LABEL_ROOM = 0.8

        /** Distance a relaxed chord keeps from the boundary and the other chords, relative to the face's inradius. */
        private const val CLEARANCE = 0.4

        /** But at most this part of the distance between the chord's ends. */
        private const val BULGE = 0.3

        /** The same in the outer face, relative to the box's margin. */
        private const val OUTER_CLEARANCE = 0.3

        /** Relaxation sweeps of the first level, half as many each further one; after each level but the last the chords get twice the points. */
        private const val SWEEPS = 60
        private const val LEVELS = 2

        /** Every this many sweeps the points of a chord are spread evenly along it again. */
        private const val RESPACE = 10

        /**
         * Along the first and last [RAMP] clearances of a chord the clearance it keeps grows from 0,
         * so it leaves its ends at a steep angle.
         */
        private const val RAMP = 0.75

        /** Which part of its lack of clearance a point moves away in one sweep (damped: in a narrow part it settles in the middle). */
        private const val PUSH = 0.5

        /** A turn sharper than this (its cosine; 60 degrees) is a needle when the sweeps are done. */
        private const val SHARP_COS = 0.5

        /** How far a point moves toward where its chord bends least in one sweep. */
        private const val SMOOTH = 0.5

        /** A point a click places on an arc keeps this fraction of the arc from its neighbors at least (at most a quarter of the gap). */
        const val PLACE_MARGIN = 0.08

        /**
         * The discs of the circle numbers of [drawing] seen at [scale] (pixels per unit): number c sits
         * [offset] pixels outward of its point ([Drawing.labels]) and is [radii] (c) pixels around.
         */
        fun labelDiscs(drawing: Drawing, scale: Double, offset: Double, radii: List<Double>): List<Disc> =
            drawing.labels.mapIndexedNotNull { c, (at, outward) ->
                val r = radii.getOrNull(c) ?: return@mapIndexedNotNull null
                Disc(at + outward * (offset / scale), r / scale).takeIf { scale > 0.0 && it.center.x.isFinite() && it.center.y.isFinite() && it.radius.isFinite() }
            }

        /**
         * The fraction along its arc of every point of [insertion]: [at] where it holds one per point
         * and is in the order of the points along every arc; on other arcs the `m` points sit at
         * `1/(m+1), .., m/(m+1)`.
         */
        fun fractions(insertion: CircleInsertion, at: List<Double>): DoubleArray {
            val n = insertion.points.size
            val result = DoubleArray(n)
            for (k in 0 until insertion.arrangement.size) {
                val on = insertion.pointsOn(2 * k)
                if (on.isEmpty()) continue
                val given = if (at.size == n) on.map { at[it] } else null
                val ok = given != null && given.all { it > 0.0 && it < 1.0 } && given.zipWithNext().all { (x, y) -> x < y }
                for ((i, p) in on.withIndex()) result[p] = if (ok) given!![i] else (i + 1.0) / (on.size + 1)
            }
            return result
        }

        /** The fractions (along the arc from crossing k, smaller first) between which part [move] of its edge lies. */
        private fun partBounds(insertion: CircleInsertion, fractions: DoubleArray, move: InsertionMove.Cross): Pair<Double, Double> {
            val on = insertion.pointsOn(move.dart)
            val forward = move.dart % 2 == 0
            val s0 = if (move.part == 0) (if (forward) 0.0 else 1.0) else fractions[on[move.part - 1]]
            val s1 = if (move.part == on.size) (if (forward) 1.0 else 0.0) else fractions[on[move.part]]
            return minOf(s0, s1) to maxOf(s0, s1)
        }

        /**
         * Where on its arc (a fraction from crossing k) the point of [move] goes when the user asked
         * for [wanted]: inside its part, [PLACE_MARGIN] (at most a quarter of the part) away from the
         * points or crossings next to it; the middle of the part without a wish. The points so far
         * ([at], see [fractions]) do not move.
         */
        fun place(insertion: CircleInsertion, at: List<Double>, move: InsertionMove.Cross, wanted: Double?): Double =
            place(insertion, fractions(insertion, at), move, wanted)

        private fun place(insertion: CircleInsertion, fractions: DoubleArray, move: InsertionMove.Cross, wanted: Double?): Double {
            val (lo, hi) = partBounds(insertion, fractions, move)
            val m = minOf(PLACE_MARGIN, (hi - lo) / 4)
            return wanted?.coerceIn(lo + m, hi - m) ?: ((lo + hi) / 2)
        }

        /** Where the start point goes on its arc when the user asked for [wanted] (see [place]). */
        fun startFraction(wanted: Double?): Double = wanted?.coerceIn(PLACE_MARGIN, 1 - PLACE_MARGIN) ?: 0.5

        /** The fraction of the length of [line] at the point of [line] nearest to [p]. */
        fun fractionOn(line: List<Point>, p: Point): Double {
            var best = Double.MAX_VALUE
            var bestAt = 0.0
            var at = 0.0
            for (i in 0 until line.size - 1) {
                val a = line[i]
                val ab = line[i + 1] - a
                val len = ab.length
                val t = if (len > 0.0) ((p - a).dot(ab) / (len * len)).coerceIn(0.0, 1.0) else 0.0
                val d = (p - (a + ab * t)).length
                if (d < best) {
                    best = d
                    bestAt = at + t * len
                }
                at += len
            }
            return if (at > 0.0) bestAt / at else 0.0
        }

        /**
         * The first route of a chord from [a] to [b] in the face with boundary [poly] around [c] (see
         * the class comment), [samples] steps, a step halved where the boundary seen from c jumps. In
         * the outer face the route runs outside the [discs] (labels) as well.
         */
        private fun route(
            poly: List<Point>, c: Point, outer: Boolean, box: DoubleArray, a: Point, b: Point, samples: Int, level: Level? = null,
            discs: List<Disc> = emptyList(),
        ): List<Point> {
            val angleA = atan2(a.y - c.y, a.x - c.x)
            val angleB = atan2(b.y - c.y, b.x - c.x)
            val u = Point(cos(angleA), sin(angleA))
            val v = Point(cos(angleB), sin(angleB))
            // the outer face: the shorter way around, as far out as the angle it spans
            var span = angleB - angleA
            while (span > PI) span -= 2 * PI
            while (span < -PI) span += 2 * PI
            fun at(t: Double): Point? {
                val p = if (outer) {
                    val angle = angleA + span * t
                    val dir = Point(cos(angle), sin(angle))
                    val near = maxOf(ray(poly, c, dir, last = true) ?: return null, discs.maxOfOrNull { discRay(it, c, dir) } ?: 0.0)
                    val far = boxRay(box, c, dir)
                    if (far <= near) return null
                    val height = if (level == null) abs(span) / PI * sin(PI * t) else {
                        val r = minOf(1.0, abs(span) * minOf(t, 1 - t) / level.rise)
                        level.height * r * r * (3 - 2 * r)
                    }
                    c + dir * (near + (far - near) * (GAP + (1 - 2 * GAP) * height))
                } else {
                    val q = u + (v - u) * t
                    val angle = if (q.length < 1e-9) angleA else atan2(q.y, q.x)
                    val dir = Point(cos(angle), sin(angle))
                    val reach = ray(poly, c, dir, last = false) ?: return null
                    c + dir * (reach * q.length * (1 - GAP))
                }
                return p.takeIf { it.x.isFinite() && it.y.isFinite() }
            }
            // a step longer than this is halved (where the boundary seen from c jumps), a few times at most
            val step = (poly.maxOf { it.x } - poly.minOf { it.x } + poly.maxOf { it.y } - poly.minOf { it.y }) / samples
            val line = arrayListOf(a)
            fun refine(t0: Double, p0: Point?, t1: Double, p1: Point?, depth: Int) {
                if (depth < MAX_REFINE && (p0 == null || p1 == null || (p1 - p0).length > step)) {
                    val tm = (t0 + t1) / 2
                    val pm = at(tm)
                    refine(t0, p0, tm, pm, depth + 1)
                    refine(tm, pm, t1, p1, depth + 1)
                } else if (p1 != null) line += p1
            }
            var last = at(0.0)
            last?.let { line += it }
            for (i in 1..samples) {
                val t = i.toDouble() / samples
                val p = at(t)
                refine((i - 1.0) / samples, last, t, p, 0)
                last = p
            }
            line += b
            return line
        }

        /**
         * Routes in the simple polygon [poly] from and to the given points on its boundary (pairs
         * that do not interleave along it), through the triangles of an ear clipping: a route
         * crosses the diagonals between the triangles of its ends; on a diagonal the routes are
         * spread in the order of their ends on one side of it, so in every triangle their straight
         * pieces do not cross. Null if the polygon cannot be triangulated (not simple).
         */
        private fun triangleRoutes(poly: List<Point>, ends: List<Pair<Point, Point>>): List<List<Point>>? {
            val n = poly.size
            val triangles = triangulate(poly) ?: return null
            // triangles by edge (smaller index first); a polygon edge has one, a diagonal two
            val byEdge = HashMap<Long, MutableList<Int>>()
            fun key(u: Int, v: Int) = minOf(u, v).toLong() * n + maxOf(u, v)
            for ((t, tri) in triangles.withIndex()) for (i in 0 until 3) byEdge.getOrPut(key(tri[i], tri[(i + 1) % 3])) { ArrayList() } += t
            /** Position of [p] along the boundary: the index of its polygon edge plus the fraction along it. */
            fun position(p: Point): Double {
                val e = (0 until n).minBy { Drawing.distanceToSegment(p, poly[it], poly[(it + 1) % n]) }
                val a = poly[e]
                val ab = poly[(e + 1) % n] - a
                val len2 = ab.dot(ab)
                return e + if (len2 > 0.0) ((p - a).dot(ab) / len2).coerceIn(0.0, 1.0) else 0.0
            }
            val positions = ends.map { (a, b) -> position(a) to position(b) }
            // the triangles from one end to the other through the dual tree
            val paths = positions.map { (pa, pb) ->
                val ea = pa.toInt().coerceIn(0, n - 1)
                val eb = pb.toInt().coerceIn(0, n - 1)
                val from = byEdge[key(ea, (ea + 1) % n)]?.singleOrNull() ?: return null
                val to = byEdge[key(eb, (eb + 1) % n)]?.singleOrNull() ?: return null
                val back = IntArray(triangles.size) { -1 }
                back[from] = from
                val queue = ArrayDeque(listOf(from))
                while (queue.isNotEmpty() && back[to] < 0) {
                    val t = queue.removeFirst()
                    val tri = triangles[t]
                    for (i in 0 until 3) for (u in byEdge.getValue(key(tri[i], tri[(i + 1) % 3]))) {
                        if (back[u] < 0) { back[u] = t; queue += u }
                    }
                }
                if (back[to] < 0) return null
                generateSequence(to) { t -> back[t].takeIf { t != from } }.toList().reversed()
            }
            // the diagonals crossed by every route, and the routes crossing each diagonal
            val crossed = paths.map { path -> path.zipWithNext { t, u -> shared(triangles[t], triangles[u]) } }
            val byDiagonal = HashMap<Long, MutableList<Int>>()
            for ((r, diagonals) in crossed.withIndex()) for ((u, v) in diagonals) byDiagonal.getOrPut(key(u, v)) { ArrayList() } += r
            return ends.indices.map { r ->
                // the portals: on every diagonal crossed the route's own slot, in the order of the
                // routes' ends on one side of it, a margin off the polygon and the other slots
                val portals = ArrayList<Pair<Point, Point>>()
                portals += ends[r].first to ends[r].first
                for ((k, uv) in crossed[r].withIndex()) {
                    val u = minOf(uv.first, uv.second)
                    val v = maxOf(uv.first, uv.second)
                    fun onSide(i: Int) = positions[i].toList().firstOrNull { it >= u && it < v } ?: 0.0
                    val order = byDiagonal.getValue(key(u, v)).sortedBy(::onSide)
                    val j = order.indexOf(r)
                    val width = (1 - 2 * PORTAL_MARGIN) / order.size
                    val lo = PORTAL_MARGIN + width * (j + PORTAL_MARGIN)
                    val hi = PORTAL_MARGIN + width * (j + 1 - PORTAL_MARGIN)
                    val p = poly[u] + (poly[v] - poly[u]) * lo
                    val q = poly[u] + (poly[v] - poly[u]) * hi
                    // left and right seen from the triangle before the diagonal
                    val w = triangles[paths[r][k]].first { it != u && it != v }
                    val mid = (p + q) * 0.5
                    val d = mid - poly[w]
                    portals += if (d.x * (p.y - poly[w].y) - d.y * (p.x - poly[w].x) > 0) p to q else q to p
                }
                portals += ends[r].second to ends[r].second
                funnel(portals)
            }
        }

        /**
         * The shortest path through [portals] (left, right; the first and the last a single point),
         * by the "simple stupid funnel algorithm" (Mononen).
         */
        private fun funnel(portals: List<Pair<Point, Point>>): List<Point> {
            // > 0 if c is left of the line from a to b
            fun side(a: Point, b: Point, c: Point) = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
            val path = arrayListOf(portals.first().first)
            var apex = portals.first().first
            var left = apex
            var right = apex
            var apexIndex = 0
            var leftIndex = 0
            var rightIndex = 0
            var i = 1
            while (i < portals.size) {
                val (l, r) = portals[i]
                // the right side narrows the funnel
                if (side(apex, right, r) >= 0.0) {
                    if (apex == right || side(apex, left, r) < 0.0) {
                        right = r
                        rightIndex = i
                    } else {
                        // right crosses over left: left is a corner of the path
                        path += left
                        apex = left
                        apexIndex = leftIndex
                        right = apex
                        rightIndex = apexIndex
                        i = apexIndex + 1
                        continue
                    }
                }
                // the left side narrows the funnel
                if (side(apex, left, l) <= 0.0) {
                    if (apex == left || side(apex, right, l) > 0.0) {
                        left = l
                        leftIndex = i
                    } else {
                        path += right
                        apex = right
                        apexIndex = rightIndex
                        left = apex
                        leftIndex = apexIndex
                        i = apexIndex + 1
                        continue
                    }
                }
                i++
            }
            if (path.last() != portals.last().first) path += portals.last().first
            return path
        }

        /** The unit vector square to the boundary [poly] at its point [p], into the face (out of [poly] for the outer face). */
        private fun normal(poly: List<Point>, outer: Boolean, p: Point): Point {
            val n = poly.size
            val e = (0 until n).minBy { Drawing.distanceToSegment(p, poly[it], poly[(it + 1) % n]) }
            val a = poly[e]
            val b = poly[(e + 1) % n]
            val t = (b - a).normalized()
            val normal = Point(-t.y, t.x)
            val probe = (a - b).length * 1e-3
            return if (Drawing.contains(poly, p + normal * probe) != outer) normal else normal * -1.0
        }

        /** The two vertices the triangles [t] and [u] share (their diagonal). */
        private fun shared(t: IntArray, u: IntArray): Pair<Int, Int> {
            val both = t.filter { it in u }
            return both[0] to both[1]
        }

        /** Triangles (vertex indices) of the simple polygon [poly] by ear clipping; null if it finds no ear. */
        private fun triangulate(poly: List<Point>): List<IntArray>? {
            val n = poly.size
            if (n < 3) return null
            // counterclockwise
            val ccw = Drawing.area(poly) > 0
            val left = (0 until n).toMutableList().also { if (!ccw) it.reverse() }
            fun cross(o: Point, a: Point, b: Point) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
            val result = ArrayList<IntArray>(n - 2)
            var i = 0
            var misses = 0
            while (left.size > 3) {
                val k = left.size
                val ia = left[(i + k - 1) % k]
                val ib = left[i % k]
                val ic = left[(i + 1) % k]
                val a = poly[ia]
                val b = poly[ib]
                val c = poly[ic]
                // a convex corner with no other vertex in its triangle (a degenerate one only when nothing else is left)
                val ear = (cross(a, b, c) > 0.0 || misses > k) && left.none { j ->
                    j != ia && j != ib && j != ic && poly[j] != a && poly[j] != b && poly[j] != c &&
                        cross(a, b, poly[j]) >= 0.0 && cross(b, c, poly[j]) >= 0.0 && cross(c, a, poly[j]) >= 0.0
                }
                if (ear) {
                    result += intArrayOf(ia, ib, ic)
                    left.removeAt(i % k)
                    misses = 0
                } else {
                    i++
                    if (++misses > 2 * k) return null
                }
                i %= left.size
            }
            result += intArrayOf(left[0], left[1], left[2])
            return delaunay(poly, result)
        }

        /**
         * The counterclockwise [triangles] of the polygon [poly] made (constrained) Delaunay by edge
         * flips: no long fans, so the routes through them are short.
         */
        private fun delaunay(poly: List<Point>, triangles: List<IntArray>): List<IntArray> {
            val n = poly.size
            val tris = triangles.map { it.copyOf() }.toMutableList()
            val byEdge = HashMap<Long, MutableList<Int>>()
            fun key(u: Int, v: Int) = minOf(u, v).toLong() * n + maxOf(u, v)
            fun edges(t: Int) = (0 until 3).map { key(tris[t][it], tris[t][(it + 1) % 3]) }
            for (t in tris.indices) for (e in edges(t)) byEdge.getOrPut(e) { ArrayList(2) } += t
            fun cross(o: Point, a: Point, b: Point) = (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
            // d inside the circle through the counterclockwise a, b, c
            fun inCircle(a: Point, b: Point, c: Point, d: Point): Boolean {
                val ax = a.x - d.x
                val ay = a.y - d.y
                val bx = b.x - d.x
                val by = b.y - d.y
                val cx = c.x - d.x
                val cy = c.y - d.y
                return (ax * ax + ay * ay) * (bx * cy - cx * by) - (bx * bx + by * by) * (ax * cy - cx * ay) + (cx * cx + cy * cy) * (ax * by - bx * ay) > 0.0
            }
            val stack = ArrayDeque(byEdge.filterValues { it.size == 2 }.keys)
            var budget = 4 * n * n
            while (stack.isNotEmpty() && budget-- > 0) {
                val e = stack.removeLast()
                val ts = byEdge[e]?.takeIf { it.size == 2 } ?: continue
                val (t1, t2) = ts
                // t1 = (u, v, w1) and t2 = (v, u, w2), both counterclockwise
                val r = (0 until 3).first { key(tris[t1][it], tris[t1][(it + 1) % 3]) == e }
                val u = tris[t1][r]
                val v = tris[t1][(r + 1) % 3]
                val w1 = tris[t1][(r + 2) % 3]
                val w2 = tris[t2].first { it != u && it != v }
                if (!inCircle(poly[u], poly[v], poly[w1], poly[w2])) continue
                if (cross(poly[u], poly[w2], poly[w1]) <= 0.0 || cross(poly[w2], poly[v], poly[w1]) <= 0.0) continue
                for (t in listOf(t1, t2)) for (x in edges(t)) byEdge[x]?.remove(t)
                byEdge.remove(e)
                tris[t1] = intArrayOf(u, w2, w1)
                tris[t2] = intArrayOf(w2, v, w1)
                for (t in listOf(t1, t2)) for (x in edges(t)) byEdge.getOrPut(x) { ArrayList(2) } += t
                for (x in listOf(key(u, w1), key(w1, v), key(v, w2), key(w2, u))) if (byEdge[x]?.size == 2) stack += x
            }
            return tris
        }

        /** [line] with points added on its longer segments (it keeps its shape), about [count] points in all. */
        private fun spread(line: List<Point>, count: Int): List<Point> {
            val total = line.zipWithNext { a, b -> (b - a).length }.sum()
            if (!(total > 0.0)) return line
            val step = total / count
            val result = arrayListOf(line.first())
            for ((a, b) in line.zipWithNext()) {
                val parts = maxOf(1, ((b - a).length / step).toInt())
                for (j in 1..parts) result += a + (b - a) * (j.toDouble() / parts)
            }
            return result
        }

        /**
         * How high an outer face chord runs ([route]): [height] (0..1) of the room between the
         * outer boundary and the box, reached [rise] (radians) away from its ends.
         */
        private class Level(val height: Double, val rise: Double)

        /**
         * Levels for the outer face chords between the points [ends] around [c]: a chord runs above
         * every chord within its angle, and it rises within half the smallest angle between two
         * ends, so near its ends no other chord is there yet.
         */
        private fun levels(c: Point, ends: List<Pair<Point, Point>>): List<Level> {
            fun angle(p: Point) = atan2(p.y - c.y, p.x - c.x)
            fun turn(x: Double): Double {
                var y = x
                while (y > PI) y -= 2 * PI
                while (y < -PI) y += 2 * PI
                return y
            }
            val from = ends.map { angle(it.first) }
            val span = ends.map { (a, b) -> turn(angle(b) - angle(a)) }
            /** Whether angle [x] lies within the angle of chord [i]. */
            fun within(i: Int, x: Double): Boolean {
                val d = turn(x - from[i]) * (if (span[i] < 0) -1 else 1)
                return d > 0 && d < abs(span[i])
            }
            val order = ends.indices.sortedBy { abs(span[it]) }
            val height = IntArray(ends.size) { 1 }
            for ((k, i) in order.withIndex()) for (j in order.take(k)) {
                if (within(i, from[j]) && within(i, from[j] + span[j])) height[i] = maxOf(height[i], height[j] + 1)
            }
            val all = (from + from.zip(span) { x, s -> x + s })
            var gap = 0.3
            for (x in all.indices) for (y in x + 1 until all.size) gap = minOf(gap, abs(turn(all[x] - all[y])) / 2)
            val top = height.max().toDouble()
            return height.map { Level(it / top, maxOf(gap, 1e-3)) }
        }

        /** Distance from [c] along the unit vector [dir] to the first (or [last]) crossing with the closed polygon. */
        private fun ray(poly: List<Point>, c: Point, dir: Point, last: Boolean): Double? {
            var best: Double? = null
            for (i in poly.indices) {
                val a = poly[i]
                val b = poly[(i + 1) % poly.size]
                val e = b - a
                val den = dir.x * e.y - dir.y * e.x
                if (den == 0.0) continue
                val ac = a - c
                val s = (ac.x * e.y - ac.y * e.x) / den
                val t = (ac.x * dir.y - ac.y * dir.x) / den
                if (s <= 1e-12 || t < 0.0 || t > 1.0) continue
                if (best == null || (if (last) s > best else s < best)) best = s
            }
            return best
        }

        /** Distance from [c] along the unit vector [dir] to where it leaves the disc [d] (0 if it misses it). */
        private fun discRay(d: Disc, c: Point, dir: Point): Double {
            val m = d.center - c
            val along = m.dot(dir)
            val off2 = m.dot(m) - along * along
            val r2 = d.radius * d.radius
            return if (off2 < r2) maxOf(0.0, along + sqrt(r2 - off2)) else 0.0
        }

        /** Distance from [c] (inside) along the unit vector [dir] to the box (minX, minY, maxX, maxY). */
        private fun boxRay(box: DoubleArray, c: Point, dir: Point): Double {
            val tx = when {
                dir.x > 1e-12 -> (box[2] - c.x) / dir.x
                dir.x < -1e-12 -> (box[0] - c.x) / dir.x
                else -> Double.POSITIVE_INFINITY
            }
            val ty = when {
                dir.y > 1e-12 -> (box[3] - c.y) / dir.y
                dir.y < -1e-12 -> (box[1] - c.y) / dir.y
                else -> Double.POSITIVE_INFINITY
            }
            return minOf(tx, ty)
        }

        /**
         * The boundary of a face as segments: the closed polygon [poly], and for the outer face the
         * [box] around it; and per chord the [discs] (labels) in the face it keeps clear like the boundary.
         */
        private class Walls(private val poly: List<Point>, box: DoubleArray?, private val discs: List<List<Disc>> = emptyList()) {
            /** The labels chord [own] keeps clear. */
            fun discsOf(own: Int): List<Disc> = discs.getOrElse(own) { emptyList() }

            private val outer = box != null

            /** Whether [p] lies in the face (for the outer face: outside the polygon; the box is checked by crossings). */
            fun inside(p: Point): Boolean = Drawing.contains(poly, p) != outer

            /** x0, y0, x1, y1 per segment. */
            val segments: DoubleArray = run {
                val list = ArrayList<Double>()
                fun add(a: Point, b: Point) = list.addAll(listOf(a.x, a.y, b.x, b.y))
                for (i in poly.indices) add(poly[i], poly[(i + 1) % poly.size])
                if (box != null) {
                    val corners = listOf(Point(box[0], box[1]), Point(box[2], box[1]), Point(box[2], box[3]), Point(box[0], box[3]))
                    for (i in 0 until 4) add(corners[i], corners[(i + 1) % 4])
                }
                list.toDoubleArray()
            }
            val size: Int get() = segments.size / 4

            /** The length of the segment pq of chord [own] inside its discs. */
            fun covered(own: Int, p: Point, q: Point): Double {
                val d = q - p
                val len2 = d.dot(d)
                if (!(len2 > 0.0)) return 0.0
                var sum = 0.0
                for ((center, radius) in discsOf(own)) {
                    // p + t d on the circle: t^2 |d|^2 - 2 t (d . m) + |m|^2 - r^2 = 0, m = center - p
                    val m = center - p
                    val half = d.dot(m) / len2
                    val disc = half * half - (m.dot(m) - radius * radius) / len2
                    if (disc <= 0.0) continue
                    val root = sqrt(disc)
                    sum += maxOf(0.0, minOf(1.0, half + root) - maxOf(0.0, half - root))
                }
                return sum * sqrt(len2)
            }

            /** The length of chord [own], as [line], inside its discs. */
            fun covered(own: Int, line: List<Point>): Double = line.zipWithNext { p, q -> covered(own, p, q) }.sum()
        }

        /** Whether the segments pq and rs cross at a point inside both that is farther than [eps] from [a] and [b]. */
        private fun crosses(p: Point, q: Point, rx: Double, ry: Double, sx: Double, sy: Double, a: Point, b: Point, eps: Double): Boolean {
            val dx = q.x - p.x
            val dy = q.y - p.y
            val ex = sx - rx
            val ey = sy - ry
            val den = dx * ey - dy * ex
            if (den == 0.0) return false
            val px = rx - p.x
            val py = ry - p.y
            val u = (px * ey - py * ex) / den
            val w = (px * dy - py * dx) / den
            if (u <= 0.0 || u >= 1.0 || w <= 0.0 || w >= 1.0) return false
            val x = p.x + dx * u
            val y = p.y + dy * u
            return hypot(x - a.x, y - a.y) > eps && hypot(x - b.x, y - b.y) > eps
        }

        /**
         * Whether the segment pq crosses or touches the wall (x0, y0)-(x1, y1) farther than [eps]
         * from the chord's ends [a] and [b] (so a chord cannot slip along a wall out of its face).
         */
        private fun meets(p: Point, q: Point, x0: Double, y0: Double, x1: Double, y1: Double, a: Point, b: Point, eps: Double): Boolean {
            if (crosses(p, q, x0, y0, x1, y1, a, b, eps)) return true
            fun away(x: Point) = (x - a).length > eps && (x - b).length > eps
            val r = Point(x0, y0)
            val s = Point(x1, y1)
            return (away(p) && Drawing.distanceToSegment(p, r, s) <= eps) || (away(q) && Drawing.distanceToSegment(q, r, s) <= eps) ||
                (away(r) && Drawing.distanceToSegment(r, p, q) <= eps) || (away(s) && Drawing.distanceToSegment(s, p, q) <= eps)
        }

        /** Whether the segment pq of chord [own] of [lines] crosses the walls, another chord or [own] elsewhere ([skip]: its neighbors). */
        private fun free(p: Point, q: Point, own: Int, skip: IntRange, lines: List<List<Point>>, walls: Walls, eps: Double): Boolean {
            val line = lines[own]
            val a = line.first()
            val b = line.last()
            val minX = minOf(p.x, q.x)
            val maxX = maxOf(p.x, q.x)
            val minY = minOf(p.y, q.y)
            val maxY = maxOf(p.y, q.y)
            val s = walls.segments
            for (i in 0 until walls.size) {
                val x0 = s[4 * i]
                val y0 = s[4 * i + 1]
                val x1 = s[4 * i + 2]
                val y1 = s[4 * i + 3]
                if (maxOf(x0, x1) < minX || minOf(x0, x1) > maxX || maxOf(y0, y1) < minY || minOf(y0, y1) > maxY) continue
                if (meets(p, q, x0, y0, x1, y1, a, b, eps)) return false
            }
            for ((j, other) in lines.withIndex()) for (i in 0 until other.size - 1) {
                if (j == own && i in skip) continue
                val r = other[i]
                val t = other[i + 1]
                if (maxOf(r.x, t.x) < minX || minOf(r.x, t.x) > maxX || maxOf(r.y, t.y) < minY || minOf(r.y, t.y) > maxY) continue
                if (crosses(p, q, r.x, r.y, t.x, t.y, a, b, eps)) return false
            }
            return true
        }

        /** Whether every chord of [lines] leaves its ends into the face and crosses neither the walls nor another chord. */
        private fun valid(lines: List<List<Point>>, walls: Walls, eps: Double): Boolean = lines.indices.all { j ->
            val line = lines[j]
            val into = if (line.size > 2) walls.inside(line[1]) && walls.inside(line[line.size - 2]) else walls.inside((line.first() + line.last()) * 0.5)
            into && (0 until line.size - 1).all { i -> free(line[i], line[i + 1], j, i - 1..i + 1, lines, walls, eps) }
        }

        /**
         * [p] pushed away from the nearest point of the walls and of the other chords than [own]
         * that is closer than [need].
         */
        private fun pushed(p: Point, need: Double, own: Int, lines: List<List<Point>>, walls: Walls): Point {
            val discs = walls.discsOf(own)
            if (need <= 0.0 && discs.isEmpty()) return p
            var result = p
            fun away(d: Double, q: Point) {
                if (d < need && d > 1e-12) result += (p - q) * (PUSH * (need - d) / d)
            }
            // the nearest point of a segment closer than need (its box first)
            var best = need
            var nearX = 0.0
            var nearY = 0.0
            fun near(x0: Double, y0: Double, x1: Double, y1: Double) {
                if (maxOf(x0, x1) < p.x - best || minOf(x0, x1) > p.x + best || maxOf(y0, y1) < p.y - best || minOf(y0, y1) > p.y + best) return
                val ex = x1 - x0
                val ey = y1 - y0
                val len2 = ex * ex + ey * ey
                val t = if (len2 > 0.0) (((p.x - x0) * ex + (p.y - y0) * ey) / len2).coerceIn(0.0, 1.0) else 0.0
                val x = x0 + ex * t
                val y = y0 + ey * t
                val d = hypot(p.x - x, p.y - y)
                if (d < best) { best = d; nearX = x; nearY = y }
            }
            val s = walls.segments
            for (i in 0 until walls.size) near(s[4 * i], s[4 * i + 1], s[4 * i + 2], s[4 * i + 3])
            if (best < need) away(best, Point(nearX, nearY))
            // out of a label, as far from it as from the boundary and a bit more
            for ((center, radius) in discs) {
                val off = p - center
                val d = off.length
                val keep = radius * (1 + LABEL_GAP) + need
                if (d < keep && d > 1e-12) result += off * (PUSH * (keep - d) / d)
            }
            best = need
            for ((j, other) in lines.withIndex()) {
                if (j == own) continue
                for (i in 0 until other.size - 1) near(other[i].x, other[i].y, other[i + 1].x, other[i + 1].y)
            }
            if (best < need) away(best, Point(nearX, nearY))
            return result
        }

        /**
         * The chords [lines] of one face relaxed (ends fixed). In every sweep each inner point moves
         * halfway to where the chord bends least (with points beyond the ends square to the arcs,
         * [normals], so it leaves them that way), then away from the walls and the other chords
         * closer than [clearance] (at most [BULGE] of the distance between the ends, less near them),
         * unless the move, or half or a quarter of it, makes a segment cross the walls, another chord
         * or the chord itself. After a level the points double. Then a needle the sweeps could not
         * undo is cut off, every chord is averaged over the widest window that crosses nothing, and
         * its corners are cut where that crosses nothing. So the chords never get worse than [lines].
         */
        private fun relax(lines: List<List<Point>>, normals: List<Pair<Point, Point>>, walls: Walls, clearance: Double, eps: Double): List<List<Point>> {
            val work = lines.map { it.toMutableList() }.toMutableList()
            if (!(clearance > 0.0) || !clearance.isFinite()) return work
            /** Whether chord [j] of [work] may become [line]. */
            fun fits(j: Int, line: List<Point>): Boolean {
                if (line.size < 3) return true
                if (!walls.inside(line[1]) || !walls.inside(line[line.size - 2])) return false
                if (walls.discsOf(j).isNotEmpty() && walls.covered(j, line) > walls.covered(j, work[j]) + eps) return false
                val trial = work.toMutableList().also { it[j] = line.toMutableList() }
                return (0 until line.size - 1).all { i -> free(line[i], line[i + 1], j, i - 1..i + 1, trial, walls, eps) }
            }
            for (level in 0 until LEVELS) {
                repeat(SWEEPS shr level) { sweep ->
                    // the sweeps also move points along a chord, they bunch up (and cutting the needles
                    // between them left kinks): now and then they are spread evenly again
                    if (sweep % RESPACE == RESPACE - 1) for (j in work.indices) {
                        val even = evenlySpaced(work[j])
                        if (fits(j, even)) work[j] = even.toMutableList()
                    }
                    for ((own, line) in work.withIndex()) {
                        if (line.size < 3) continue
                        val from = DoubleArray(line.size)
                        for (i in 1 until line.size) from[i] = from[i - 1] + (line[i] - line[i - 1]).length
                        val total = from.last()
                        val (startNormal, endNormal) = normals[own]
                        val last = line.size - 1
                        // a chord between close points bulges less
                        val clear = minOf(clearance, BULGE * (line[last] - line[0]).length)
                        // the points before and after the chord that make it leave its ends square to the arcs
                        fun at(j: Int): Point = when {
                            j < 0 -> line[0] - startNormal * (line[1] - line[0]).length
                            j > last -> line[last] - endNormal * (line[last - 1] - line[last]).length
                            else -> line[j]
                        }
                        for (i in 1 until last) {
                            val p = line[i]
                            // where the bending of the chord around p is least
                            val mid = (at(i - 1) * 4.0 + at(i + 1) * 4.0 - at(i - 2) - at(i + 2)) * (1.0 / 6)
                            val ramp = minOf(1.0, minOf(from[i], total - from[i]) / (RAMP * clear))
                            val need = clear * ramp * ramp * (3 - 2 * ramp)
                            val target = pushed(p + (mid - p) * SMOOTH, need, own, work, walls)
                            if (!target.x.isFinite() || !target.y.isFinite()) continue
                            // the whole move, else half or a quarter of it
                            // (the part of the chord in the labels must not grow)
                            val labels = walls.discsOf(own).isNotEmpty()
                            val covered = if (labels) walls.covered(own, line[i - 1], p) + walls.covered(own, p, line[i + 1]) else 0.0
                            for (scale in listOf(1.0, 0.5, 0.25)) {
                                val next = p + (target - p) * scale
                                // (next to an end into the face: a crossing at the end itself is not seen)
                                if ((i != 1 && i != last - 1 || walls.inside(next)) &&
                                    free(line[i - 1], next, own, i - 2..i, work, walls, eps) && free(next, line[i + 1], own, i - 1..i + 1, work, walls, eps) &&
                                    (!labels || walls.covered(own, line[i - 1], next) + walls.covered(own, next, line[i + 1]) <= covered + eps)
                                ) {
                                    line[i] = next
                                    break
                                }
                            }
                        }
                    }
                }
                if (level < LEVELS - 1) for (j in work.indices) work[j] = work[j].zipWithNext { p, q -> listOf(p, (p + q) * 0.5) }.flatten().toMutableList().also { it += work[j].last() }
            }
            // a point the sweeps could not move out of a sharp turn (a needle) is cut off where that crosses nothing
            for ((own, line) in work.withIndex()) {
                var i = 1
                while (i < line.size - 1) {
                    val u = line[i] - line[i - 1]
                    val v = line[i + 1] - line[i]
                    val sharp = u.dot(v) < SHARP_COS * u.length * v.length
                    val labels = walls.discsOf(own).isNotEmpty()
                    if (sharp && free(line[i - 1], line[i + 1], own, i - 2..i + 1, work, walls, eps) &&
                        (!labels || walls.covered(own, line[i - 1], line[i + 1]) <= walls.covered(own, line[i - 1], line[i]) + walls.covered(own, line[i], line[i + 1]) + eps)
                    ) {
                        line.removeAt(i)
                        i = maxOf(1, i - 1)
                    } else i++
                }
            }
            // then every chord averaged over as many neighbors as crosses nothing (the widest
            // window first: rounds what is left of corners), and its corners cut
            for (j in work.indices) {
                var window = work[j].size / 4
                while (window >= 2) {
                    val averaged = averaged(averaged(work[j], normals[j], window), normals[j], window)
                    if (fits(j, averaged)) {
                        work[j] = averaged.toMutableList()
                        break
                    }
                    window /= 2
                }
            }
            repeat(2) {
                for (j in work.indices) {
                    val rounded = chaikin(work[j])
                    if (fits(j, rounded)) work[j] = rounded.toMutableList()
                }
            }
            return work
        }

        /**
         * Every inner point of [line] the mean of the [window] points before and after it; before
         * and after the chord the points continue square to the arcs ([normals]), so it still leaves
         * its ends that way.
         */
        private fun averaged(line: List<Point>, normals: Pair<Point, Point>, window: Int): List<Point> {
            val last = line.size - 1
            fun at(j: Int): Point = when {
                j < 0 -> line[0] - normals.first * (line[minOf(-j, last)] - line[0]).length
                j > last -> line[last] - normals.second * (line[maxOf(2 * last - j, 0)] - line[last]).length
                else -> line[j]
            }
            return List(line.size) { i ->
                if (i == 0 || i == last) line[i]
                else {
                    var sum = Point.ZERO
                    for (j in i - window..i + window) sum += at(j)
                    sum * (1.0 / (2 * window + 1))
                }
            }
        }

        /** As many points as [line] has, evenly spaced along it (the same ends). */
        private fun evenlySpaced(line: List<Point>): List<Point> {
            if (line.size < 3) return line
            val lengths = line.zipWithNext { a, b -> (b - a).length }
            val total = lengths.sum()
            if (!(total > 0.0)) return line
            val step = total / (line.size - 1)
            val result = arrayListOf(line.first())
            var seg = 0
            var before = 0.0
            for (k in 1 until line.size - 1) {
                val at = k * step
                while (seg < lengths.size - 1 && before + lengths[seg] < at) before += lengths[seg++]
                val l = lengths[seg]
                result += if (l > 0.0) line[seg] + (line[seg + 1] - line[seg]) * ((at - before) / l).coerceIn(0.0, 1.0) else line[seg]
            }
            result += line.last()
            return result
        }

        /** [line] with its corners cut (Chaikin), the end points kept. */
        private fun chaikin(line: List<Point>): List<Point> {
            if (line.size < 3) return line
            val result = ArrayList<Point>(2 * line.size)
            result += line.first()
            for (i in 0 until line.size - 1) {
                val p = line[i]
                val q = line[i + 1]
                if (i > 0) result += p * 0.75 + q * 0.25
                if (i < line.size - 2) result += p * 0.25 + q * 0.75
            }
            result += line.last()
            return result
        }

        /** The point at fraction [t] of the length of [line]. */
        fun along(line: List<Point>, t: Double): Point {
            val lengths = line.zipWithNext { a, b -> (b - a).length }
            var rest = lengths.sum() * t.coerceIn(0.0, 1.0)
            for ((i, l) in lengths.withIndex()) {
                if (rest <= l && l > 0.0) return line[i] + (line[i + 1] - line[i]) * (rest / l)
                rest -= l
            }
            return line.last()
        }

        /** The part of [line] between the fractions [from] <= [to] of its length. */
        fun subLine(line: List<Point>, from: Double, to: Double): List<Point> {
            val lengths = line.zipWithNext { a, b -> (b - a).length }
            val total = lengths.sum()
            val a = total * from
            val b = total * to
            val result = arrayListOf(along(line, from))
            var at = 0.0
            for ((i, l) in lengths.withIndex()) {
                at += l
                if (at > a && at < b) result += line[i + 1]
            }
            result += along(line, to)
            return result
        }
    }
}

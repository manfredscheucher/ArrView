package org.bytefred.arrview.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where the canvas draws a [CircleInsertion] over a [drawing] of its arrangement (world
 * coordinates): the points of the new curve, its chords so far, and the arc pieces of the
 * candidate moves.
 *
 * The positions are the UI's choice (the insertion is combinatorial): the `m` points on an arc
 * sit at lengths `1/(m+1), .., m/(m+1)` of it. A chord through a bounded face F is the straight
 * chord of a unit disc mapped into F: the disc point at radius r and angle a goes to
 * `c + (1 - GAP) r (B(a) - c)`, c the face's center ([Drawing.faceCenters], else its
 * [Drawing.interiorPoint]) and B(a) the first boundary point on the ray from c at angle a. The map
 * is one-to-one, so chords whose ends do not interleave around c do not cross, and they stay
 * inside F. In the outer face a chord goes around the center of the outer boundary the shorter way,
 * at `c + (1 + GAP + h) (B(a) - c)` with B the last boundary point on the ray and h a bump
 * proportional to the angle spanned; so a chord inside the angle of another one stays below it.
 * A chord leaves its end points straight along the ray from c. Where the boundary seen from c
 * jumps (a face not star-shaped around c) a step is halved a few times; then the corners are
 * rounded. A model 1 digon (no area) gets a straight chord.
 */
class InsertionPicture(val drawing: Drawing, val insertion: CircleInsertion) {
    private val arr = insertion.arrangement

    init {
        require(drawing.arrangement == arr) { "the drawing shows another arrangement" }
        require(drawing.arcLines.size == arr.size && drawing.arcLines.all { it.size >= 2 }) { "the drawing has no arcs" }
    }

    /** Where every point of the curve lies along its arc, as a fraction of the arc's length from crossing k. */
    private val fractions: DoubleArray = DoubleArray(insertion.points.size).also { f ->
        for (k in 0 until arr.size) {
            val on = insertion.pointsOn(2 * k)
            for ((i, p) in on.withIndex()) f[p] = (i + 1.0) / (on.size + 1)
        }
    }

    /** The arc (index k) of the edge of dart [a]. */
    private fun arcOf(a: Int) = arr.arcOfDart(a)

    /** Every point of the curve ([CircleInsertion.points]); the first is the start point. */
    val points: List<Point> = insertion.points.mapIndexed { i, p -> along(drawing.arcLines[arcOf(p.dart)], fractions[i]) }

    /** The start point P. */
    val start: Point get() = points[0]

    /** The chords of the curve in order, each a polyline (closed: also the last one back to P). */
    val chords: List<List<Point>> = buildList {
        val pts = insertion.points
        for (i in 1 until pts.size) add(chord(arr.faceOfDart[pts[i].dart], points[i - 1], points[i]))
        if (insertion.isClosed) add(chord(arr.faceOfDart[pts[0].dart], points.last(), points[0]))
    }

    /** The candidate crossings with their arc pieces (polylines). */
    val pieces: List<Pair<InsertionMove.Cross, List<Point>>> =
        insertion.candidates.filterIsInstance<InsertionMove.Cross>().map { it to piece(it) }

    /** Whether closing at the start point is a candidate. */
    val canClose: Boolean = InsertionMove.Close in insertion.candidates

    /** The piece of the edge of [move]'s dart between the curve points next to its part. */
    private fun piece(move: InsertionMove.Cross): List<Point> {
        val on = insertion.pointsOn(move.dart)
        val forward = move.dart % 2 == 0
        val s0 = if (move.part == 0) (if (forward) 0.0 else 1.0) else fractions[on[move.part - 1]]
        val s1 = if (move.part == on.size) (if (forward) 1.0 else 0.0) else fractions[on[move.part]]
        return subLine(drawing.arcLines[arcOf(move.dart)], minOf(s0, s1), maxOf(s0, s1))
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

    /** The chord from [a] to [b] through face [f] (see the class comment). */
    private fun chord(f: Int, a: Point, b: Point): List<Point> {
        val outer = f == drawing.outerFace
        val poly = if (outer) Drawing.flatten(drawing.outerBoundary) else drawing.polygons.getOrNull(f).orEmpty()
        if (poly.size < 3) return listOf(a, b)
        val c = when {
            outer -> Point(poly.sumOf { it.x } / poly.size, poly.sumOf { it.y } / poly.size)
            else -> drawing.faceCenters.getOrNull(f)?.takeIf { Drawing.contains(poly, it) } ?: drawing.interiorPoint(f) ?: return listOf(a, b)
        }
        val angleA = atan2(a.y - c.y, a.x - c.x)
        val angleB = atan2(b.y - c.y, b.x - c.x)
        val u = Point(cos(angleA), sin(angleA))
        val v = Point(cos(angleB), sin(angleB))
        // the outer face: the shorter way around, as far out as the angle it spans
        var span = angleB - angleA
        while (span > PI) span -= 2 * PI
        while (span < -PI) span += 2 * PI
        fun at(t: Double): Point? {
            val angle: Double
            val factor: Double
            if (outer) {
                angle = angleA + span * t
                factor = 1 + GAP + OUTWARD * abs(span) / PI * sin(PI * t)
            } else {
                val q = u + (v - u) * t
                angle = if (q.length < 1e-9) angleA else atan2(q.y, q.x)
                factor = q.length * (1 - GAP)
            }
            val dir = Point(cos(angle), sin(angle))
            val reach = ray(poly, c, dir, last = outer) ?: return null
            return (c + dir * (reach * factor)).takeIf { it.x.isFinite() && it.y.isFinite() }
        }
        // a step longer than this is halved (where the boundary seen from c jumps), a few times at most
        val step = (poly.maxOf { it.x } - poly.minOf { it.x } + poly.maxOf { it.y } - poly.minOf { it.y }) / CHORD_SAMPLES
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
        for (i in 1..CHORD_SAMPLES) {
            val t = i.toDouble() / CHORD_SAMPLES
            val p = at(t)
            refine((i - 1.0) / CHORD_SAMPLES, last, t, p, 0)
            last = p
        }
        line += b
        return smooth(line)
    }

    companion object {
        /** Points per chord at least. */
        private const val CHORD_SAMPLES = 32

        /**
         * The chords keep this distance from the boundary, relative to its distance from c; they
         * leave their points straight along the ray from c.
         */
        private const val GAP = 0.15

        /** How often a step of a chord is halved at most. */
        private const val MAX_REFINE = 6

        /** How far a chord in the outer face spanning half a turn reaches out, relative to the boundary's distance from the center. */
        private const val OUTWARD = 0.35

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

        /** [line] with its corners rounded (Chaikin's corner cutting, twice), the end points kept. */
        private fun smooth(line: List<Point>): List<Point> {
            var result = line
            repeat(2) {
                val next = ArrayList<Point>(2 * result.size)
                next += result.first()
                for (i in 0 until result.size - 1) {
                    val p = result[i]
                    val q = result[i + 1]
                    next += p * 0.75 + q * 0.25
                    next += p * 0.25 + q * 0.75
                }
                next += result.last()
                result = next
            }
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

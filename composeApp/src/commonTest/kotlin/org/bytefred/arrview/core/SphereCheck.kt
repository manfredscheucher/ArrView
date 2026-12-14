package org.bytefred.arrview.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/** Independent checks of a [SphereDrawing]: crossing pieces and the order of the arcs at every crossing. */
object SphereCheck {
    /** Points that are not on the unit sphere (up to [tolerance]). */
    fun offSphere(d: SphereDrawing, tolerance: Double = 1e-9): Int =
        d.arcs.sumOf { arc -> arc.count { abs(it.length - 1) > tolerance } } + d.faceCenters.count { abs(it.length - 1) > tolerance }

    /**
     * Pairs of pieces (great-circle segments of the arcs) that meet anywhere but at a common end
     * (brute force over all pairs with overlapping caps): 0 for an embedding.
     */
    fun crossingPieces(d: SphereDrawing): Int {
        class Piece(val a: Vec3, val b: Vec3) {
            val center = (a + b).normalizedOrNull() ?: a
            val radius = angleBetween(a, b) / 2 + 1e-9
            val normal = a.cross(b)
        }
        val pieces = d.arcs.flatMap { arc -> arc.zipWithNext().map { (a, b) -> Piece(a, b) } }
        fun same(p: Vec3, q: Vec3) = (p - q).length < 1e-12
        fun within(x: Vec3, s: Piece) = s.a.cross(x).dot(s.normal) >= 0 && x.cross(s.b).dot(s.normal) >= 0
        var count = 0
        for (i in pieces.indices) for (j in i + 1 until pieces.size) {
            val s = pieces[i]
            val t = pieces[j]
            if (angleBetween(s.center, t.center) > s.radius + t.radius) continue
            if (same(s.a, t.a) || same(s.a, t.b) || same(s.b, t.a) || same(s.b, t.b)) continue
            val line = s.normal.cross(t.normal).normalizedOrNull()
            if (line == null) {
                // on the same great circle: they overlap if an end of one lies inside the other
                if (listOf(t.a, t.b).any { within(it, s) } || listOf(s.a, s.b).any { within(it, t) }) count++
            } else if (listOf(line, line * -1.0).any { within(it, s) && within(it, t) }) count++
        }
        return count
    }

    /**
     * Crossings where the four arcs do not leave in the arrangement's counterclockwise order
     * ([Arrangement.sigma]) seen from outside the sphere: 0 if the drawing keeps the rotation system.
     */
    fun wrongRotations(d: SphereDrawing): Int {
        val arr = d.arrangement
        var wrong = 0
        for (k in 0 until arr.size) {
            if (arr.partners[k] < k) continue
            val x = d.crossing(k)
            val e1 = (d.side(2 * k)[1] - x).let { it - x * it.dot(x) }.normalizedOrNull() ?: return -1
            val e2 = x.cross(e1)
            val angles = ArrayList<Double>()
            var a = 2 * k
            repeat(4) {
                val dir = d.side(a)[1] - x
                angles += atan2(dir.dot(e2), dir.dot(e1)).let { if (it < -1e-12) it + 2 * PI else maxOf(it, 0.0) }
                a = arr.sigma(a)
            }
            if (!(angles[0] < angles[1] && angles[1] < angles[2] && angles[2] < angles[3])) wrong++
        }
        return wrong
    }

    /** The ratio of the longest to the shortest arc (crossing to crossing, along the curve): how even the drawing is. */
    fun arcLengthRatio(d: SphereDrawing): Double {
        val lengths = d.arcs.map { arc -> arc.zipWithNext().sumOf { (a, b) -> angleBetween(a, b) } }
        return lengths.max() / lengths.min()
    }

    /** How far the drawn circles are from real circles: the largest RMS distance of a circle's curve points from its best-fit plane. */
    fun planarity(d: SphereDrawing): Double = (0 until d.arrangement.n).maxOf { c ->
        val pts = d.circle(c)
        val (n, off) = bestFitPlane(pts) ?: return@maxOf 0.0
        sqrt(pts.sumOf { (n.dot(it) - off).let { e -> e * e } } / pts.size)
    }

    /** The smallest angle between two crossings, in radians. */
    fun closestCrossings(d: SphereDrawing): Double {
        val pts = (0 until d.arrangement.size).filter { d.arrangement.partners[it] > it }.map { d.crossing(it) }
        var best = PI
        for (i in pts.indices) for (j in i + 1 until pts.size) best = minOf(best, angleBetween(pts[i], pts[j]))
        return best
    }

    /**
     * The largest kink of a curve at a crossing: how much more the curve turns there than at the
     * sample points next to it (0 for a smooth curve; a polyline turns a little everywhere).
     */
    fun largestKink(d: SphereDrawing): Double {
        val arr = d.arrangement
        // the turn at b between the directions a -> b and b -> c, in the tangent plane at b
        fun turn(a: Vec3, b: Vec3, c: Vec3): Double {
            fun dir(v: Vec3) = (v - b).let { it - b * it.dot(b) }.normalizedOrNull()
            val back = dir(a) ?: return PI
            val ahead = dir(c) ?: return PI
            return angleBetween(back * -1.0, ahead)
        }
        return (0 until arr.size).maxOf { k ->
            val before = d.arcs[arr.previousOnCircle(k)]
            val after = d.arcs[k]
            val x = after[0]
            val atCrossing = turn(before[before.size - 2], x, after[1])
            val nextTo = maxOf(
                if (before.size >= 3) turn(before[before.size - 3], before[before.size - 2], x) else 0.0,
                if (after.size >= 3) turn(x, after[1], after[2]) else 0.0,
            )
            atCrossing - nextTo
        }
    }
}

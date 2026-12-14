package org.bytefred.arrview.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.math.sqrt

/** A vector in space; the points of a [SphereDrawing] are on the unit sphere. */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Double) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length: Double get() = sqrt(dot(this))
    val isFinite: Boolean get() = x.isFinite() && y.isFinite() && z.isFinite()

    /** This vector scaled to length 1, or null for the zero vector or a non-finite one. */
    fun normalizedOrNull(): Vec3? = length.let { if (it > 0.0 && it.isFinite()) times(1 / it) else null }

    companion object {
        val NORTH = Vec3(0.0, 0.0, 1.0)
    }
}

/** The angle between the unit vectors [a] and [b] (the length of the shorter great-circle arc). */
fun angleBetween(a: Vec3, b: Vec3): Double = atan2(a.cross(b).length, a.dot(b))

/**
 * The signed area of the spherical triangle [a], [b], [c] (unit vectors, sides the shorter great-circle
 * arcs): positive when the corners are counterclockwise seen from outside the sphere, in (-2π, 2π)
 * (Van Oosterom and Strackee: `tan(E / 2) = det(a, b, c) / (1 + a·b + b·c + c·a)`).
 */
fun sphericalTriangleArea(a: Vec3, b: Vec3, c: Vec3): Double =
    2 * atan2(a.dot(b.cross(c)), 1 + a.dot(b) + b.dot(c) + c.dot(a))

/** [count] points on the shorter great-circle arc from [a] to [b], [a] excluded, [b] included. */
private fun greatArc(a: Vec3, b: Vec3, count: Int): List<Vec3> {
    val angle = angleBetween(a, b)
    if (count <= 1 || angle <= 0.0) return listOf(b)
    val s = sin(angle)
    return (1..count).map { i ->
        if (i == count) b else {
            val t = i.toDouble() / count
            (a * (sin((1 - t) * angle) / s) + b * (sin(t * angle) / s)).normalizedOrNull() ?: b
        }
    }
}

/**
 * The arrangement drawn on the unit sphere (spec 2026-12-14 "Sphere view"): every arc from crossing
 * `k` to the next crossing on its circle is the polyline [arcs]`[k]` (both crossings included),
 * every face has a point [faceCenters]`[f]` inside. [valid] says that the drawing is an embedding
 * with the arrangement's rotation system (checked by [SphereLayout.certify]: every face is covered
 * by triangles from its center to its sides, all counterclockwise, and they cover the sphere
 * exactly once). [smoothArcs] counts the arcs drawn as smooth curves (the others are two great-circle
 * pieces through the arc's middle vertex).
 */
class SphereDrawing(
    val arrangement: Arrangement,
    val arcs: List<List<Vec3>>,
    val faceCenters: List<Vec3>,
    val valid: Boolean,
    val smoothArcs: Int,
) {
    /** The point of crossing entry [k] (the first point of its arc). */
    fun crossing(k: Int): Vec3 = arcs[k].first()

    /** The polyline along dart [a] (its arc, reversed for a backward dart), both crossings included. */
    fun side(a: Int): List<Vec3> = arcs[arrangement.arcOfDart(a)].let { if (a % 2 == 0) it else it.asReversed() }

    /** The closed boundary of face [f] (each crossing once), with the face to the right, i.e. clockwise seen from outside. */
    fun boundary(f: Int): List<Vec3> = arrangement.faces[f].flatMap { a -> side(a).dropLast(1) }

    /** The closed curve of circle [c] (each point once), in its direction. */
    fun circle(c: Int): List<Vec3> = (arrangement.offset(c) until arrangement.offset(c + 1)).flatMap { arcs[it].dropLast(1) }
}

/**
 * The layout of an arrangement on the sphere (spec 2026-12-14 "Sphere view"), for every arrangement
 * ArrView handles. The graph is model 2's vertex-edge-face graph, here with a vertex for every face
 * (the outer one too): crossings, arc vertices (one per arc, adjacent to its two crossings and its
 * two faces) and face vertices.
 *
 * 1. Start: the planar model 2 drawing ([ArrangementLayout] with [IteratedTutte] and the given
 *    settings, default outer face), mapped to the sphere by the inverse stereographic projection,
 *    scaled so that the vertices are centered in height; the outer face's vertex is the north pole.
 * 2. Spread: a spherical Tutte iteration. Every vertex moves halfway towards the normalized sum of
 *    its neighbors, then all are moved by minus their centroid (scaled like the step) and normalized again (the centering
 *    keeps them from collapsing to one point). A sweep is kept only if the drawing stays an
 *    embedding ([certify]); otherwise the step is halved (and doubled again, up to one half, after a
 *    kept sweep). It stops when nothing moves any more or
 *    after [maxSweeps] sweeps.
 * 3. Curves: every arc is a smooth curve through its two crossings (cubic Hermite pieces in space,
 *    tangents along the circle, projected to the sphere). If that curve leaves the triangle fans of
 *    its two faces, the curve also passes through its arc vertex; if that one leaves them too, the
 *    arc is two great-circle pieces through its arc vertex.
 *
 * One [step] does a part of the work, so a caller can stop in between (cancellation).
 */
class SphereLayout(
    val arrangement: Arrangement,
    settings: LayoutSettings = LayoutSettings(),
    private val maxSweeps: Int = MAX_SWEEPS,
) {
    private val arr = arrangement
    private val primal = PrimalGraph(arr)
    private val crossingCount = primal.graph.vertexCount

    /** Number of vertices: crossings, arcs, faces. */
    val vertexCount: Int = crossingCount + arr.size + arr.faceCount

    private fun crossingVertex(k: Int) = primal.vertexOfCrossing[k]
    private fun arcVertex(k: Int) = crossingCount + k
    private fun faceVertex(f: Int) = crossingCount + arr.size + f

    /** The head crossing (entry) of dart [a]: the tail of the next dart along its face. */
    private fun headCrossing(a: Int) = arr.faceSuccessors[a] / 2

    private val neighbors: List<IntArray> = run {
        val adj = List(vertexCount) { ArrayList<Int>(4) }
        fun edge(u: Int, v: Int) { adj[u] += v; adj[v] += u }
        for (k in 0 until arr.size) {
            val a = arcVertex(k)
            edge(a, crossingVertex(k))
            edge(a, crossingVertex(arr.nextOnCircle(k)))
            edge(a, faceVertex(arr.faceOfDart[2 * k]))
            edge(a, faceVertex(arr.faceOfDart[arr.alpha(2 * k)]))
        }
        adj.map { it.toIntArray() }
    }

    /**
     * The certifying triangles of the drawing with the arcs bent at their arc vertices: per face and
     * side (crossing, arc vertex, crossing) the triangles (face, next point, point), as vertex triples.
     */
    private val fans: IntArray = run {
        val list = ArrayList<Int>()
        for ((f, darts) in arr.faces.withIndex()) for (a in darts) {
            val t = crossingVertex(a / 2)
            val m = arcVertex(arr.arcOfDart(a))
            val h = crossingVertex(headCrossing(a))
            list += listOf(faceVertex(f), m, t, faceVertex(f), h, m)
        }
        list.toIntArray()
    }

    private val outerFace = arr.defaultOuterFace(DrawModel.MODEL2)
    private val planar = ArrangementLayout(arr, DrawModel.MODEL2, outerFace)
    private val tutte = IteratedTutte(planar.problem, settings)

    /** `x, y, z` of vertex `v` at `3v .. 3v + 2`; set once the planar start is mapped to the sphere. */
    private var positions = DoubleArray(0)

    /** The current sweep's step (a fraction of the way to the neighbors' direction). */
    private var lambda = START_STEP

    /** Number of sweeps done (kept or not). */
    var sweeps = 0
        private set

    /** Whether the drawing is an embedding (after the start: the planar start mapped to the sphere is checked). */
    var valid = false
        private set

    var done = false
        private set

    /** Does a part of the work; returns true when the layout is finished. */
    fun step(): Boolean {
        if (done) return true
        if (positions.isEmpty()) {
            if (!tutte.step()) return false
            positions = project(tutte.positions)
            valid = certify(positions)
            return false
        }
        repeat(SWEEPS_PER_STEP) {
            if (sweeps >= maxSweeps || lambda < MIN_STEP) { done = true; return true }
            sweeps++
            val next = sweep(positions, lambda)
            val ok = next != null && certify(next)
            when {
                ok -> {
                    // the move of a full step (a short step moves less without being converged)
                    val moved = maxMove(positions, next) * START_STEP / lambda
                    positions = next
                    valid = true
                    lambda = minOf(START_STEP, lambda * 2)
                    if (moved < CONVERGED) { done = true; return true }
                }
                // a start that is no embedding (not seen so far): spread anyway
                !valid && next != null -> positions = next
                else -> lambda /= 2
            }
        }
        return false
    }

    /** Runs all remaining steps and returns the drawing. */
    fun run(): SphereDrawing {
        while (!step()) Unit
        return drawing()
    }

    private fun at(p: DoubleArray, v: Int) = Vec3(p[3 * v], p[3 * v + 1], p[3 * v + 2])

    /**
     * The planar positions on the sphere: inverse stereographic projection of the plane scaled by s
     * (the origin to the south pole), s chosen so that the mean height is 0 (bisection); the outer
     * face's vertex is the north pole. If the result is mirrored (its fans clockwise), x is negated.
     * If it is no embedding, s is halved (near the south pole the projection is almost affine, so the
     * planar embedding carries over) until it is one, at most [MAX_HALVINGS] times.
     */
    private fun project(plane: DoubleArray): DoubleArray {
        // the sphere vertex of every vertex of the planar problem (which has no outer face vertex)
        val vertexOfPlanar = IntArray(plane.size / 2)
        for (k in 0 until arr.size) {
            vertexOfPlanar[planar.vertexOfCrossing(k)] = crossingVertex(k)
            vertexOfPlanar[planar.arcVertex(k)] = arcVertex(k)
        }
        for (f in arr.faces.indices) if (f != outerFace) vertexOfPlanar[planar.faceVertex(f)] = faceVertex(f)
        fun map(s: Double): DoubleArray {
            val out = DoubleArray(3 * vertexCount)
            for (i in 0 until plane.size / 2) {
                val u = s * plane[2 * i]
                val w = s * plane[2 * i + 1]
                val r2 = u * u + w * w
                val v = vertexOfPlanar[i]
                out[3 * v] = 2 * u / (1 + r2)
                out[3 * v + 1] = 2 * w / (1 + r2)
                out[3 * v + 2] = (r2 - 1) / (1 + r2)
            }
            val north = faceVertex(outerFace)
            out[3 * north + 2] = 1.0
            return out
        }
        fun meanHeight(s: Double): Double { val p = map(s); return (0 until vertexCount).sumOf { p[3 * it + 2] } / vertexCount }
        var lo = 1e-3
        var hi = 1e3
        repeat(60) { val mid = sqrt(lo * hi); if (meanHeight(mid) < 0) lo = mid else hi = mid }
        var s = sqrt(lo * hi)
        var best = map(s)
        if (fanArea(best).let { it != null && it < 0 }) mirror(best)
        var tries = 0
        while (!certify(best) && tries < MAX_HALVINGS) {
            s /= 2
            best = map(s)
            if (fanArea(best).let { it != null && it < 0 }) mirror(best)
            tries++
        }
        return best
    }

    private fun mirror(p: DoubleArray) { for (v in 0 until vertexCount) p[3 * v] = -p[3 * v] }

    /** The signed total area of the fans, if they are all oriented alike (all positive or all negative), else null. */
    private fun fanArea(p: DoubleArray): Double? {
        var total = 0.0
        var pos = 0
        var neg = 0
        for (i in 0 until fans.size / 3) {
            val e = sphericalTriangleArea(at(p, fans[3 * i]), at(p, fans[3 * i + 1]), at(p, fans[3 * i + 2]))
            if (e > 0) pos++ else neg++
            total += e
        }
        return if (pos == 0 || neg == 0) total else null
    }

    /**
     * Whether [p] is an embedding with the arrangement's rotation system (arcs bent at their arc
     * vertices): every fan triangle counterclockwise and not degenerate, and together they cover the
     * sphere once (area 4π). Triangles that are all counterclockwise make a branched covering of the
     * sphere; with area 4π it has degree 1, so it is a homeomorphism.
     */
    private fun certify(p: DoubleArray): Boolean {
        if (p.any { !it.isFinite() }) return false
        var total = 0.0
        for (i in 0 until fans.size / 3) {
            val a = at(p, fans[3 * i])
            val b = at(p, fans[3 * i + 1])
            val c = at(p, fans[3 * i + 2])
            if (a.dot(b.cross(c)) <= MIN_DET) return false
            total += sphericalTriangleArea(a, b, c)
        }
        return abs(total - 4 * PI) < AREA_TOLERANCE
    }

    /** One sweep with step [lambda] and the centering; null if a point degenerates. */
    private fun sweep(p: DoubleArray, lambda: Double): DoubleArray? {
        val next = DoubleArray(p.size)
        var cx = 0.0
        var cy = 0.0
        var cz = 0.0
        for (v in 0 until vertexCount) {
            var sx = 0.0
            var sy = 0.0
            var sz = 0.0
            for (u in neighbors[v]) { sx += p[3 * u]; sy += p[3 * u + 1]; sz += p[3 * u + 2] }
            val target = Vec3(sx, sy, sz).normalizedOrNull() ?: return null
            val here = at(p, v)
            val moved = (here + (target - here) * lambda).normalizedOrNull() ?: return null
            next[3 * v] = moved.x; next[3 * v + 1] = moved.y; next[3 * v + 2] = moved.z
            if (v < crossingCount) { cx += moved.x; cy += moved.y; cz += moved.z }
        }
        // the crossings' centroid; a shorter step centers less too
        val c = Vec3(cx, cy, cz) * (lambda / START_STEP / crossingCount)
        for (v in 0 until vertexCount) {
            val q = (at(next, v) - c).normalizedOrNull() ?: return null
            next[3 * v] = q.x; next[3 * v + 1] = q.y; next[3 * v + 2] = q.z
        }
        return next
    }

    private fun maxMove(a: DoubleArray, b: DoubleArray): Double {
        var m = 0.0
        for (i in a.indices) m = maxOf(m, abs(a[i] - b[i]))
        return m
    }

    /** The drawing of the current positions (see [SphereLayout] point 3). */
    fun drawing(): SphereDrawing {
        // before any step: the planar start, finished, on the sphere
        if (positions.isEmpty()) positions = project(tutte.run()).also { valid = certify(it) }
        val p = positions
        val faceCenters = arr.faces.indices.map { at(p, faceVertex(it)) }
        val bent = (0 until arr.size).map { k ->
            val x0 = at(p, crossingVertex(k))
            val m = at(p, arcVertex(k))
            val x1 = at(p, crossingVertex(arr.nextOnCircle(k)))
            listOf(x0) + greatArc(x0, m, pieces(x0, m)) + greatArc(m, x1, pieces(m, x1))
        }
        // an arc is drawn as the first of its curves whose two fans stay counterclockwise: through its
        // crossings only, through its arc vertex too, or bent at the arc vertex
        fun fits(k: Int, curve: List<Vec3>): Boolean {
            val right = faceCenters[arr.faceOfDart[2 * k]]
            val left = faceCenters[arr.faceOfDart[arr.alpha(2 * k)]]
            return curve.all { it.isFinite } && curve.zipWithNext().all { (a, b) ->
                right.dot(b.cross(a)) > MIN_DET && left.dot(a.cross(b)) > MIN_DET
            }
        }
        val arcs = (0 until arr.size).map { k ->
            val prev = arr.previousOnCircle(k)
            val next = arr.nextOnCircle(k)
            val viaCrossings = smoothCurve(listOf(crossingVertex(prev), crossingVertex(k), crossingVertex(next), crossingVertex(arr.nextOnCircle(next))).map { at(p, it) })
            if (fits(k, viaCrossings)) return@map viaCrossings
            val viaArc = smoothCurve(listOf(arcVertex(prev), crossingVertex(k), arcVertex(k), crossingVertex(next), arcVertex(next)).map { at(p, it) })
            if (fits(k, viaArc)) viaArc else bent[k]
        }
        val smoothCount = arcs.indices.count { arcs[it] !== bent[it] }
        val drawing = SphereDrawing(arr, arcs, faceCenters, valid = false, smoothArcs = smoothCount)
        if (valid && certifyDrawing(drawing)) return SphereDrawing(arr, arcs, faceCenters, valid = true, smoothArcs = smoothCount)
        // the smooth arcs together do not cover the sphere once (not seen so far): all bent
        val all = SphereDrawing(arr, bent, faceCenters, valid = false, smoothArcs = 0)
        return SphereDrawing(arr, bent, faceCenters, valid = valid && certifyDrawing(all), smoothArcs = 0)
    }

    /**
     * A smooth curve from `window[1]` through the inner points to `window[size - 2]`: cubic Hermite
     * pieces in space, the tangent at every point parallel to the chord of its two neighbors and as
     * long as the piece's chord (as the plane drawing's curves), projected to the sphere.
     */
    private fun smoothCurve(window: List<Vec3>): List<Vec3> {
        val out = arrayListOf(window[1])
        for (i in 1 until window.size - 2) {
            val a = window[i]
            val b = window[i + 1]
            val len = (b - a).length
            val ta = tangent(window[i - 1], a, b) * len
            val tb = tangent(a, b, window[i + 2]) * len
            val count = pieces(a, b)
            for (j in 1..count) {
                if (j == count) { out += b; continue }
                val t = j.toDouble() / count
                val t2 = t * t
                val t3 = t2 * t
                val q = a * (2 * t3 - 3 * t2 + 1) + ta * (t3 - 2 * t2 + t) + b * (-2 * t3 + 3 * t2) + tb * (t3 - t2)
                out += q.normalizedOrNull() ?: Vec3(Double.NaN, Double.NaN, Double.NaN)
            }
        }
        return out
    }

    /** The unit tangent at [b] parallel to the chord from [a] to [c], in the tangent plane at [b]. */
    private fun tangent(a: Vec3, b: Vec3, c: Vec3): Vec3 {
        val d = c - a
        return (d - b * d.dot(b)).normalizedOrNull() ?: Vec3(0.0, 0.0, 0.0)
    }

    /** Number of pieces for a curve from [a] to [b]: at most [MAX_PIECE] radians each. */
    private fun pieces(a: Vec3, b: Vec3): Int = ceil(angleBetween(a, b) / MAX_PIECE).toInt().coerceIn(1, 64)

    companion object {
        /** At most this many spreading sweeps. */
        const val MAX_SWEEPS = 400

        /** Sweeps per [step]. */
        private const val SWEEPS_PER_STEP = 10

        /** The first sweep goes halfway (the graph is bipartite: full steps would oscillate). */
        private const val START_STEP = 0.5

        /** Below this step the spreading stops. */
        private const val MIN_STEP = 1.0 / 1024

        /** Converged when no coordinate moves more than this in a sweep. */
        private const val CONVERGED = 1e-7

        /** How often the projection's scale is halved at most to get an embedding. */
        private const val MAX_HALVINGS = 40

        /** Smallest determinant of a fan triangle that counts as counterclockwise (not degenerate). */
        private const val MIN_DET = 1e-15

        /** How far the fans' total area may be from 4π. */
        private const val AREA_TOLERANCE = 1e-6

        /** Longest piece of a drawn curve, in radians (about 2.3 degrees). */
        private const val MAX_PIECE = 0.04

        /**
         * Whether [d] is an embedding with the arrangement's rotation system: every face is covered
         * by the triangles from its center to the pieces of its boundary, all counterclockwise, and
         * together they cover the sphere once (see [certify]).
         */
        fun certifyDrawing(d: SphereDrawing): Boolean {
            val arr = d.arrangement
            var total = 0.0
            for (f in arr.faces.indices) {
                val c = d.faceCenters[f]
                for (a in arr.faces[f]) {
                    for ((p, q) in d.side(a).zipWithNext()) {
                        if (!p.isFinite || !q.isFinite || c.dot(q.cross(p)) <= MIN_DET) return false
                        total += sphericalTriangleArea(c, q, p)
                    }
                }
            }
            return abs(total - 4 * PI) < AREA_TOLERANCE
        }
    }
}

/** Independent checks of a [SphereDrawing] (tests): crossing pieces and the order of the arcs at every crossing. */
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
            val line = s.normal.cross(t.normal).normalizedOrNull() ?: continue
            if (listOf(line, line * -1.0).any { within(it, s) && within(it, t) }) count++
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

    /** The smallest angle between two crossings, in radians. */
    fun closestCrossings(d: SphereDrawing): Double {
        val pts = (0 until d.arrangement.size).filter { d.arrangement.partners[it] > it }.map { d.crossing(it) }
        var best = PI
        for (i in pts.indices) for (j in i + 1 until pts.size) best = minOf(best, angleBetween(pts[i], pts[j]))
        return best
    }
}

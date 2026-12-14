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
        val X_AXIS = Vec3(1.0, 0.0, 0.0)
        val Y_AXIS = Vec3(0.0, 1.0, 0.0)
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
 * The plane closest to [points] (least squares): its unit normal `n` and offset `d` (the plane is
 * `n·x = d`), by the eigenvector of the smallest eigenvalue of the points' covariance (Jacobi
 * rotations). On the sphere the plane cuts out the real circle closest to the points. Null for fewer
 * than 3 points or non-finite ones.
 */
fun bestFitPlane(points: List<Vec3>): Pair<Vec3, Double>? {
    if (points.size < 3 || points.any { !it.isFinite }) return null
    val c = points.fold(Vec3(0.0, 0.0, 0.0)) { acc, q -> acc + q } * (1.0 / points.size)
    val a = Array(3) { DoubleArray(3) }
    for (q in points) {
        val d = doubleArrayOf(q.x - c.x, q.y - c.y, q.z - c.z)
        for (i in 0..2) for (j in 0..2) a[i][j] += d[i] * d[j]
    }
    val v = Array(3) { i -> DoubleArray(3) { j -> if (i == j) 1.0 else 0.0 } }
    repeat(JACOBI_SWEEPS) {
        for ((p, q) in listOf(0 to 1, 0 to 2, 1 to 2)) {
            if (abs(a[p][q]) < 1e-300) continue
            val theta = (a[q][q] - a[p][p]) / (2 * a[p][q])
            val t = (if (theta >= 0) 1.0 else -1.0) / (abs(theta) + sqrt(theta * theta + 1))
            val cs = 1 / sqrt(t * t + 1)
            val sn = t * cs
            for (k in 0..2) {
                val akp = a[k][p]
                val akq = a[k][q]
                a[k][p] = cs * akp - sn * akq
                a[k][q] = sn * akp + cs * akq
            }
            for (k in 0..2) {
                val apk = a[p][k]
                val aqk = a[q][k]
                a[p][k] = cs * apk - sn * aqk
                a[q][k] = sn * apk + cs * aqk
            }
            for (k in 0..2) {
                val vkp = v[k][p]
                val vkq = v[k][q]
                v[k][p] = cs * vkp - sn * vkq
                v[k][q] = sn * vkp + cs * vkq
            }
        }
    }
    val smallest = (0..2).minBy { a[it][it] }
    val n = Vec3(v[0][smallest], v[1][smallest], v[2][smallest]).normalizedOrNull() ?: return null
    return n to n.dot(c)
}

private const val JACOBI_SWEEPS = 8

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
 * 2. Spread: a spherical Tutte iteration (uniform weights). Every vertex moves halfway towards the
 *    normalized sum of its neighbors, then all are moved by minus the crossings' centroid (scaled
 *    like the step) and normalized again (the centering keeps them from collapsing to one point). A
 *    sweep is kept only if the drawing stays an embedding ([certify]); otherwise the step is halved
 *    (and doubled again, up to one half, after a kept sweep). The phase ends when nothing moves any
 *    more, after [maxSweeps] sweeps, or when the step has become tiny (ten rejected sweeps in a row).
 * 2b. Rounding: the same sweeps once more, now every vertex on a circle is also pulled (by
 *    [circlePull]) to the circle's best-fit plane ([bestFitPlane]), so the circles come out closer to
 *    real circles on the sphere. Again only certified sweeps are kept.
 * 3. Curves: every arc is a smooth curve through its two crossings (cubic Hermite pieces in space,
 *    tangents along the circle, projected to the sphere). If that curve leaves the triangle fans of
 *    its two faces, the curve also passes through its arc vertex (same tangents at the crossings);
 *    then with its own tangents there; if all leave them, the arc is two great-circle pieces through
 *    its arc vertex.
 *
 * One [step] does a part of the work, so a caller can stop in between (cancellation).
 */
class SphereLayout(
    val arrangement: Arrangement,
    settings: LayoutSettings = LayoutSettings(),
    private val maxSweeps: Int = MAX_SWEEPS,
    /** The pull towards real circles in the second phase (0: only the Tutte phase). */
    private val circlePull: Double = CIRCLE_PULL,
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

    /** The vertices along every circle: its crossings and arc vertices alternately. */
    private val circleVertices: List<IntArray> = (0 until arr.n).map { c ->
        (arr.offset(c) until arr.offset(c + 1)).flatMap { k -> listOf(crossingVertex(k), arcVertex(k)) }.toIntArray()
    }

    /** The circles through every vertex (two at a crossing, one at an arc vertex, none at a face vertex). */
    private val circlesOf: List<IntArray> = run {
        val lists = List(vertexCount) { ArrayList<Int>(2) }
        for ((c, vs) in circleVertices.withIndex()) for (v in vs) if (c !in lists[v]) lists[v] += c
        lists.map { it.toIntArray() }
    }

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

    /** Sweeps per [step]: about the same work per step for every size (the web has one thread). */
    private val sweepsPerStep = (WORK_PER_STEP / vertexCount).coerceIn(1, 10)

    /** Whether the second phase runs, which pulls the circles towards real circles. */
    private var rounding = false

    private var phaseSweeps = 0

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
        repeat(sweepsPerStep) {
            if (phaseSweeps >= maxSweeps || lambda < MIN_STEP) return endPhase()
            sweeps++
            phaseSweeps++
            val next = sweep(positions, lambda, if (rounding) circlePull else 0.0)
            val ok = next != null && certify(next)
            when {
                ok -> {
                    // the move of a full step (a short step moves less without being converged)
                    val moved = maxMove(positions, next) * START_STEP / lambda
                    positions = next
                    valid = true
                    lambda = minOf(START_STEP, lambda * 2)
                    if (moved < CONVERGED) return endPhase()
                }
                // a start that is no embedding (not seen so far): spread anyway
                !valid && next != null -> positions = next
                else -> lambda /= 2
            }
        }
        return false
    }

    /** After the Tutte phase the rounding phase (if [circlePull] > 0), after that the end. */
    private fun endPhase(): Boolean {
        if (rounding || circlePull <= 0.0) {
            done = true
            return true
        }
        rounding = true
        phaseSweeps = 0
        lambda = START_STEP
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

    /**
     * One sweep with step [lambda] and the centering; null if a point degenerates. The target of a
     * vertex is the direction of its neighbors' sum; on a circle it is mixed (by [pull]) with
     * the vertex projected to the circle's best-fit plane, which rounds the circles towards real ones.
     */
    private fun sweep(p: DoubleArray, lambda: Double, pull: Double): DoubleArray? {
        val planes = if (pull > 0) circleVertices.map { vs -> bestFitPlane(vs.map { at(p, it) }) } else emptyList()
        val next = DoubleArray(p.size)
        var cx = 0.0
        var cy = 0.0
        var cz = 0.0
        for (v in 0 until vertexCount) {
            var sx = 0.0
            var sy = 0.0
            var sz = 0.0
            for (u in neighbors[v]) { sx += p[3 * u]; sy += p[3 * u + 1]; sz += p[3 * u + 2] }
            val here = at(p, v)
            var target = Vec3(sx, sy, sz).normalizedOrNull() ?: return null
            // the vertex projected to the planes of its circles, back on the sphere
            var rx = 0.0
            var ry = 0.0
            var rz = 0.0
            if (pull > 0) for (c in circlesOf[v]) {
                val (n, d) = planes[c] ?: continue
                val q = (here - n * (n.dot(here) - d)).normalizedOrNull() ?: continue
                rx += q.x; ry += q.y; rz += q.z
            }
            val round = Vec3(rx, ry, rz).normalizedOrNull()
            if (round != null) target = (target * (1 - pull) + round * pull).normalizedOrNull() ?: target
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
            // the tangent at a crossing: from its neighbor crossings ([tangent]), the same for both
            // curves through it, so tier changes do not kink (a circle with two crossings has none: prev = next)
            val atStart = if (prev != next) tangent(at(p, crossingVertex(prev)), at(p, crossingVertex(k)), at(p, crossingVertex(next))) else null
            val atEnd = if (prev != next) tangent(at(p, crossingVertex(k)), at(p, crossingVertex(next)), at(p, crossingVertex(arr.nextOnCircle(next)))) else null
            if (prev != next) {
                val viaCrossings = smoothCurve(listOf(crossingVertex(prev), crossingVertex(k), crossingVertex(next), crossingVertex(arr.nextOnCircle(next))).map { at(p, it) })
                if (fits(k, viaCrossings)) return@map viaCrossings
            }
            val viaArc = smoothCurve(listOf(arcVertex(prev), crossingVertex(k), arcVertex(k), crossingVertex(next), arcVertex(next)).map { at(p, it) }, atStart, atEnd)
            if (fits(k, viaArc)) return@map viaArc
            // its own tangents (a small kink at the crossings rather than at the arc vertex)
            val free = smoothCurve(listOf(arcVertex(prev), crossingVertex(k), arcVertex(k), crossingVertex(next), arcVertex(next)).map { at(p, it) })
            if (fits(k, free)) free else bent[k]
        }
        val smoothCount = arcs.indices.count { arcs[it] !== bent[it] }
        if (valid && certifyArcs(arr, arcs, faceCenters)) return SphereDrawing(arr, arcs, faceCenters, valid = true, smoothArcs = smoothCount)
        // the smooth arcs together do not cover the sphere once (not seen so far): all bent
        return SphereDrawing(arr, bent, faceCenters, valid = valid && certifyArcs(arr, bent, faceCenters), smoothArcs = 0)
    }

    /**
     * A smooth curve from `window[1]` through the inner points to `window[size - 2]`: cubic Hermite
     * pieces in space, the tangent at every point along the bisector of the directions from and to its
     * neighbors ([tangent]) and as long as the piece's chord (as the plane drawing's curves), projected to the sphere. [startTangent]
     * and [endTangent] (unit vectors), if given, replace the directions at the two ends.
     */
    private fun smoothCurve(window: List<Vec3>, startTangent: Vec3? = null, endTangent: Vec3? = null): List<Vec3> {
        val out = arrayListOf(window[1])
        for (i in 1 until window.size - 2) {
            val a = window[i]
            val b = window[i + 1]
            val len = (b - a).length
            val ta = (startTangent?.takeIf { i == 1 } ?: tangent(window[i - 1], a, b)) * len
            val tb = (endTangent?.takeIf { i == window.size - 3 } ?: tangent(a, b, window[i + 2])) * len
            fun at(t: Double): Vec3 {
                val t2 = t * t
                val t3 = t2 * t
                val q = a * (2 * t3 - 3 * t2 + 1) + ta * (t3 - 2 * t2 + t) + b * (-2 * t3 + 3 * t2) + tb * (t3 - t2)
                return q.normalizedOrNull() ?: Vec3(Double.NaN, Double.NaN, Double.NaN)
            }
            // halves a piece until it is at most MAX_PIECE long on the sphere (the projection
            // spreads uniform parameters unevenly when the chord passes near the center), and at
            // least MIN_DEPTH times (short arcs may still bend)
            fun sample(t0: Double, p0: Vec3, t1: Double, p1: Vec3, depth: Int) {
                if (depth < MIN_DEPTH || depth < MAX_DEPTH && !(angleBetween(p0, p1) <= MAX_PIECE)) {
                    val tm = (t0 + t1) / 2
                    val pm = at(tm)
                    sample(t0, p0, tm, pm, depth + 1)
                    sample(tm, pm, t1, p1, depth + 1)
                } else out += p1
            }
            sample(0.0, a, 1.0, b, 0)
        }
        return out
    }

    /**
     * The unit tangent at [b] between [a] and [c]: along the sum of the unit directions from [a] to
     * [b] and from [b] to [c] (the bisector, which does not lean towards the longer side as the chord
     * from [a] to [c] does), in the tangent plane at [b].
     */
    private fun tangent(a: Vec3, b: Vec3, c: Vec3): Vec3 {
        val d = ((c - b).normalizedOrNull() ?: Vec3(0.0, 0.0, 0.0)) + ((b - a).normalizedOrNull() ?: Vec3(0.0, 0.0, 0.0))
        return (d - b * d.dot(b)).normalizedOrNull() ?: Vec3(0.0, 0.0, 0.0)
    }

    /** Number of great-circle pieces from [a] to [b]: at most [MAX_PIECE] radians each. */
    private fun pieces(a: Vec3, b: Vec3): Int = ceil(angleBetween(a, b) / MAX_PIECE).toInt().coerceIn(1, 64)

    companion object {
        /** How strongly a vertex on a circle is pulled to the circle's best-fit plane in the rounding phase. */
        const val CIRCLE_PULL = 0.3

        /** At most this many sweeps per phase. */
        const val MAX_SWEEPS = 400

        /** Vertex updates per [step] (a sweep updates every vertex once). */
        private const val WORK_PER_STEP = 20_000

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

        /** At most 2^10 pieces per Hermite piece of a smooth curve, at least 2^3. */
        private const val MAX_DEPTH = 10
        private const val MIN_DEPTH = 3

        /**
         * Whether [d] is an embedding with the arrangement's rotation system: every face is covered
         * by the triangles from its center to the pieces of its boundary, all counterclockwise, and
         * together they cover the sphere once (see [certify]).
         */
        fun certifyDrawing(d: SphereDrawing): Boolean = certifyArcs(d.arrangement, d.arcs, d.faceCenters)

        /** [certifyDrawing] for the [arcs] (per crossing entry) and [faceCenters] of [arr]. */
        private fun certifyArcs(arr: Arrangement, arcs: List<List<Vec3>>, faceCenters: List<Vec3>): Boolean {
            var total = 0.0
            for (f in arr.faces.indices) {
                val c = faceCenters[f]
                for (a in arr.faces[f]) {
                    val arc = arcs[arr.arcOfDart(a)]
                    for ((p, q) in (if (a % 2 == 0) arc else arc.asReversed()).zipWithNext()) {
                        if (!p.isFinite || !q.isFinite || c.dot(q.cross(p)) <= MIN_DET) return false
                        total += sphericalTriangleArea(c, q, p)
                    }
                }
            }
            return abs(total - 4 * PI) < AREA_TOLERANCE
        }
    }
}

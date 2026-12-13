package org.bytefred.arrview.core

/**
 * An arrangement of pseudolines in the affine plane as a wiring diagram: [n] wires, wire `i` starts
 * on track `i` (track 0 on top), and [swaps] lists the crossings from left to right, each as the
 * upper track `t` of the two adjacent tracks `t`, `t + 1` whose wires cross there. Every two wires
 * cross exactly once (checked).
 */
class WiringDiagram(val n: Int, val swaps: IntArray) {
    /** For every wire its crossings from left to right: (other wire, whether the other one comes from below). */
    val crossings: List<List<Pair<Int, Boolean>>>

    init {
        require(n >= 1) { "a wiring diagram needs a wire" }
        val wireOn = IntArray(n) { it }
        val crossed = HashSet<Long>()
        val lists = List(n) { ArrayList<Pair<Int, Boolean>>() }
        for (t in swaps) {
            require(t in 0 until n - 1) { "track $t out of range" }
            val upper = wireOn[t]
            val lower = wireOn[t + 1]
            require(crossed.add(minOf(upper, lower).toLong() * n + maxOf(upper, lower))) { "wires $upper and $lower cross twice" }
            lists[upper] += lower to true
            lists[lower] += upper to false
            wireOn[t] = lower
            wireOn[t + 1] = upper
        }
        require(crossed.size == n * (n - 1) / 2) { "not every two wires cross" }
        crossings = lists
    }

    /**
     * The arrangement of n + 1 great pseudocircles on the sphere: every wire doubled (the projective
     * plane's double cover), plus the line at infinity as circle `n`. Wire `i` runs left to right, so
     * its left side is above it; the line at infinity runs counter-clockwise around the plane.
     * On the second half of a circle (the antipodal copy) the crossings come in the same order with
     * the opposite signs, since the antipodal map reverses the orientation of the sphere.
     */
    fun toGreat(): Arrangement {
        val inf = n + 1
        val lists = (0 until n).map { i ->
            // the other wire comes from below = from the right side of wire i to its left: +
            val half = crossings[i].map { (j, fromBelow) -> if (fromBelow) j + 1 else -(j + 1) }
            listOf(-inf) + half + listOf(inf) + half.map { -it }
        }
        // counter-clockwise: the right ends from bottom to top (the reversed order: wire 0 first), then the left ends from top to bottom
        val infinity = (1..n).map { -it } + (1..n).toList()
        return Arrangement.of(lists + listOf(infinity))
    }

    /**
     * Blanc's doubling (Lemma 4.0.1 of "The best polynomial bounds for the number of triangles in a
     * simple arrangement of n pseudo-lines"): wire [w] is replaced by a bundle of n wires that runs
     * along it. Each other wire crosses the bundle where it crossed [w]; in each of the n gaps (before
     * the first of these crossings, between two of them, after the last one) the bundle does one row
     * of crossings of adjacent bundle wires, all but one wire, the rows alternating between the two
     * parities, starting with [firstParity]. After n rows the bundle is reversed, so every two bundle
     * wires cross once. Needs n odd. The result has 2n - 1 wires: the others in their order, then the bundle.
     */
    fun doubled(w: Int, firstParity: Int): WiringDiagram {
        require(n % 2 == 1) { "the doubling needs an odd number of wires" }
        require(w in 0 until n)
        val out = ArrayList<Int>()
        val wireOn = IntArray(n) { it }
        var p = w // the track of w, the top of the bundle
        var row = 0
        fun bundleRow() {
            val start = (firstParity + row) % 2
            var q = start
            while (q + 1 < n) { out += p + q; q += 2 }
            row++
        }
        bundleRow()
        for (t in swaps) {
            when {
                wireOn[t] == w -> {
                    // the wire below the bundle moves up through it
                    for (x in p + n - 1 downTo p) out += x
                    p++
                    wireOn[t] = wireOn[t + 1]; wireOn[t + 1] = w
                    bundleRow()
                }
                wireOn[t + 1] == w -> {
                    for (x in p - 1..p + n - 2) out += x
                    p--
                    wireOn[t + 1] = wireOn[t]; wireOn[t] = w
                    bundleRow()
                }
                else -> {
                    out += if (t < p) t else t + n - 1
                    val a = wireOn[t]; wireOn[t] = wireOn[t + 1]; wireOn[t + 1] = a
                }
            }
        }
        check(row == n) { "$row bundle rows instead of $n" }
        return WiringDiagram(2 * n - 1, out.toIntArray())
    }

    companion object {
        /**
         * The wiring diagram of the lines `y = slopes[i] x + intercepts[i]` (no two parallel, no three
         * through a point, crossings at distinct x where they share a wire); the wires are the lines
         * sorted by slope (top at the far left = smallest slope).
         */
        fun ofLines(slopes: DoubleArray, intercepts: DoubleArray): WiringDiagram {
            val n = slopes.size
            val order = (0 until n).sortedBy { slopes[it] }
            val s = DoubleArray(n) { slopes[order[it]] }
            val b = DoubleArray(n) { intercepts[order[it]] }
            val events = ArrayList<Triple<Double, Int, Int>>()
            for (i in 0 until n) for (j in i + 1 until n) {
                require(s[i] != s[j]) { "parallel lines" }
                events += Triple((b[j] - b[i]) / (s[i] - s[j]), i, j)
            }
            events.sortBy { it.first }
            val trackOf = IntArray(n) { it }
            val wireOn = IntArray(n) { it }
            val swaps = events.map { (_, i, j) ->
                val t = minOf(trackOf[i], trackOf[j])
                require(maxOf(trackOf[i], trackOf[j]) == t + 1) { "crossings too close together" }
                val upper = wireOn[t]
                val lower = wireOn[t + 1]
                wireOn[t] = lower; wireOn[t + 1] = upper
                trackOf[lower] = t; trackOf[upper] = t + 1
                t
            }
            return WiringDiagram(n, swaps.toIntArray())
        }
    }
}

/**
 * The pseudoline arrangement of a great-pseudocircle arrangement [arr] with circle [c] as the line at
 * infinity (Felsner and Scheucher, "Arrangements of Pseudocircles: Triangles and Drawings"): the
 * hemisphere to the left of [c] is the projective plane's affine part. Every other circle `j` gives
 * the pseudoline from the crossing where `j` enters that side (entry `+(j+1)` in the list of [c]) to
 * the one where it leaves; only the crossings on that side are kept. The 2n - 2 crossings on [c] are
 * the outer face, which [problem] pins on a regular (2n - 2)-gon (a Tutte embedding); the two ends
 * of a pseudoline are opposite corners of it.
 *
 * Vertices: `0 until 2n - 2` the crossings of [c] in its order, then the inner crossings.
 */
class PseudolineView(val arr: Arrangement, val c: Int) {
    /** The crossing indices (entries of [arr]) of the vertices, one entry per crossing. */
    val vertexCrossing: IntArray

    /** The vertex of every crossing entry of [arr], -1 for crossings on the other side. */
    private val vertexOf = IntArray(arr.size) { -1 }

    /** The circles other than [c], in order: pseudoline `l` is circle `lineCircle[l]`. */
    val lineCircle: List<Int> = (0 until arr.n).filter { it != c }

    /** The vertex path of every pseudoline, from where it enters the side to where it leaves it. */
    val lines: List<IntArray>

    /** The faces on the side (vertex cycles), without the outer face. */
    val faces: List<IntArray>

    /** Number of vertices on [c] (2n - 2). */
    val boundarySize: Int get() = arr.lengthOf(c)

    init {
        require(c in 0 until arr.n) { "no circle ${c + 1}" }
        require(arr.isGreat) { "needs a great-pseudocircle arrangement" }
        val crossings = ArrayList<Int>()
        fun add(k: Int) {
            if (vertexOf[k] >= 0) return
            vertexOf[k] = crossings.size
            vertexOf[arr.partners[k]] = crossings.size
            crossings += k
        }
        for (k in arr.offset(c) until arr.offset(c + 1)) add(k)
        lines = lineCircle.map { j ->
            val enter = (arr.offset(c) until arr.offset(c + 1)).single { arr.entry(it) == j + 1 }
            val path = arrayListOf(vertexOf[enter])
            var k = arr.nextOnCircle(arr.partners[enter])
            while (arr.otherCircle(k) != c) {
                add(k)
                path += vertexOf[k]
                k = arr.nextOnCircle(k)
            }
            path += vertexOf[k]
            path.toIntArray()
        }
        vertexCrossing = crossings.toIntArray()
        val inner = BooleanArray(arr.size) { vertexOf[it] >= boundarySize }
        // a face on the side: it has a crossing inside, or it lies left of a forward arc of c
        val leftOfC = (arr.offset(c) until arr.offset(c + 1)).map { arr.faceOfDart[arr.alpha(2 * it)] }.toSet()
        faces = arr.faces.indices
            .filter { f -> f in leftOfC || arr.faces[f].any { inner[it / 2] } }
            .map { f -> arr.faces[f].map { vertexOf[it / 2] }.toIntArray() }
        require(faces.all { cycle -> cycle.all { it >= 0 } }) { "a face reaches the other side" }
    }

    /** Number of vertices: the boundary, then the inner crossings. */
    val vertexCount: Int get() = vertexCrossing.size

    /** The edges: consecutive vertices of every pseudoline and of the boundary cycle. */
    val edges: List<Pair<Int, Int>> by lazy {
        val set = LinkedHashSet<Pair<Int, Int>>()
        fun edge(a: Int, b: Int) { set += minOf(a, b) to maxOf(a, b) }
        for (path in lines) for (i in 0 until path.size - 1) edge(path[i], path[i + 1])
        for (i in 0 until boundarySize) edge(i, (i + 1) % boundarySize)
        set.toList()
    }

    /** The boundary cycle, the outer face. */
    val outer: IntArray get() = IntArray(boundarySize) { it }

    /** The Tutte problem: the outer face on a regular (2n - 2)-gon. */
    val problem: TutteProblem by lazy {
        TutteProblem(vertexCount, edges.flatMap { listOf(it.first, it.second) }.toIntArray(), faces + listOf(outer), outer, areaFactor = 1.0)
    }

    /** The pseudolines' local sequences: for every pseudoline the pseudolines it crosses, in order (0-based). */
    val localSequences: List<List<Int>> by lazy {
        lines.mapIndexed { l, path ->
            val j = lineCircle[l]
            path.drop(1).dropLast(1).map { v ->
                val k = vertexCrossing[v]
                lineCircle.indexOf(if (arr.circleOfCrossing(k) == j) arr.otherCircle(k) else arr.circleOfCrossing(k))
            }
        }
    }

    /** The drawing: the iterated Tutte embedding's positions (`x` at `2i`, `y` at `2i + 1`). */
    fun layout(settings: LayoutSettings): DoubleArray = IteratedTutte(problem, settings).run()
}

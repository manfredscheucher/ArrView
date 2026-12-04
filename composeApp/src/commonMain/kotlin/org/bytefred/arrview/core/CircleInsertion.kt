package org.bytefred.arrview.core

/** A move while threading a new circle through an arrangement (see [CircleInsertion]). */
sealed interface InsertionMove {
    /**
     * Cross part [part] of the edge of [dart] (a dart of the original arrangement), from the face
     * to the right of [dart] to the face on its left. The parts of an edge are its pieces between
     * crossings of the new curve, counted from 0 along [dart] (see [CircleInsertion.pointsOn]);
     * [circle] is the circle of the edge.
     */
    data class Cross(val dart: Int, val part: Int, val circle: Int) : InsertionMove

    /** Close the curve at its start point. */
    data object Close : InsertionMove
}

/**
 * A crossing of the new curve with [circle], on the edge of [dart] (a dart of the original
 * arrangement); the curve crosses from the face to the right of [dart] to its left.
 */
data class CurvePoint(val circle: Int, val dart: Int)

/**
 * Threading a new pseudocircle through an arrangement, one crossing at a time. Immutable: every
 * [step] returns a new state, [previous] is the state before it (undo).
 *
 * The curve starts at a point P inside an edge (an arc of a circle between two consecutive
 * crossings), first goes into either face of that edge, then crosses edge after edge, each time
 * into the face on the other side, and closes when it comes back to P from the side it did not
 * start into. It stays simple, never passes through a crossing and crosses every circle 0 or 2
 * times, so [result] is a valid arrangement with the new circle as index `n` (orientation: the
 * direction of travel).
 *
 * The curve so far is kept in a planar map (the arrangement plus the curve's points and chords):
 * a chord splits its face, and an edge carrying points of the curve is split into parts. The
 * moves offered are the parts of circles on the boundary of the current part of the face (not
 * chords, not circles crossed twice), and [InsertionMove.Close] when P is on it.
 *
 * Lookahead: [candidates] only offers moves after which the curve can still be closed. See
 * [completable] for the exact search behind it.
 */
class CircleInsertion private constructor(
    /** The arrangement the new circle is threaded through. */
    val arrangement: Arrangement,
    private val sides: Sides,
    private val map: CurveMap,
    private val used: IntArray,
    /**
     * The crossings of the new curve in order; the first is the start point P (its dart, the
     * crossing direction, is fixed by the first move).
     */
    val points: List<CurvePoint>,
    /** False until the first move chose the side of the start edge. */
    private val started: Boolean,
    /** True once the curve is closed; then [result] is the new arrangement. */
    val isClosed: Boolean,
    /** The state before the last [step], null at the start. */
    val previous: CircleInsertion?,
) {
    /** Number of crossings of the new curve with circle [c] so far. */
    fun crossings(c: Int): Int = used[c]

    /** Darts of the map arriving at the curve's end, with the current face on their right. */
    private val tips: IntArray =
        when {
            isClosed -> IntArray(0)
            started -> intArrayOf(map.tip)
            else -> intArrayOf(map.tip, map.corner)
        }

    /**
     * The faces of [arrangement] the curve continues in: both faces of the start edge at the start,
     * then one, none when closed. The curve may already have split it; [candidates] are on the
     * boundary of the current part.
     */
    val currentFaces: List<Int> get() = tips.map { arrangement.faceOfDart[map.along[it]] }

    /**
     * The points of the curve (indices into [points]) on the edge of [dart], in the order along
     * [dart]. Part `p` of the edge lies between the points `p - 1` and `p` of this list.
     */
    fun pointsOn(dart: Int): List<Int> {
        require(dart in 0 until arrangement.dartCount) { "no dart $dart" }
        val result = ArrayList<Int>()
        var d = map.succ[dart]
        while (d >= 0) {
            result += map.origin[d] - firstPoint
            d = map.succ[d]
        }
        return result
    }

    private val firstPoint: Int get() = arrangement.size

    /** The moves without the lookahead, each with its tip index and map dart (-1 for Close). */
    private val raw: Map<InsertionMove, Pair<Int, Int>> by lazy {
        val result = LinkedHashMap<InsertionMove, Pair<Int, Int>>()
        for ((i, tip) in tips.withIndex()) {
            var closable = false
            var y = map.next[tip]
            while (true) {
                val c = map.circle[y]
                if (c >= 0 && used[c] < 2) result[InsertionMove.Cross(map.along[y], partOf(y), c)] = i to y
                if (started && y == map.corner) closable = true
                if (y == tip) break
                y = map.next[y]
            }
            if (closable) result[InsertionMove.Close] = i to -1
        }
        result
    }

    /** Part index of map dart [y] along its original dart. */
    private fun partOf(y: Int): Int {
        var d = map.along[y]
        var p = 0
        while (d != y) {
            d = map.succ[d]
            p++
        }
        return p
    }

    /** The moves allowed without the lookahead (for tests). */
    internal val rawMoves: List<InsertionMove> get() = raw.keys.toList()

    /**
     * The allowed moves: the parts of circles on the boundary of the current part of the face (at
     * the start of both faces of the start edge) after which the curve can still be closed, in
     * boundary order from the curve's end, then [InsertionMove.Close] if possible. Empty when closed.
     */
    val candidates: List<InsertionMove> by lazy {
        rawMoves.filter { it is InsertionMove.Close || stepUnchecked(it).completable() }
    }

    /** The state after [move], which must be one of the [candidates]. */
    fun step(move: InsertionMove): CircleInsertion {
        require(move in candidates) { "$move is not an allowed move" }
        return stepUnchecked(move)
    }

    /** The state before the last step (undo), null at the start. */
    fun undo(): CircleInsertion? = previous

    /** [move] without the lookahead check (it must be one of the [rawMoves]). */
    internal fun stepUnchecked(move: InsertionMove): CircleInsertion {
        val (tipIndex, y) = raw[move] ?: throw IllegalArgumentException("$move is not a move here")
        val m = map.copy()
        val pts = points.toMutableList()
        if (!started && tipIndex == 1) m.tip = m.corner.also { m.corner = m.tip }
        // P is crossed from the side the curve returns from (right of the corner dart) to the other
        pts[0] = CurvePoint(pts[0].circle, m.along[m.corner])
        if (move == InsertionMove.Close) {
            m.chord(m.tip, m.corner)
            return CircleInsertion(arrangement, sides, m, used, pts, true, true, this)
        }
        val c = m.circle[y]
        val y2 = m.split(y, firstPoint + pts.size)
        m.chord(m.tip, y)
        m.tip = m.twin[y2]
        pts += CurvePoint(c, m.along[y])
        val counts = used.copyOf().also { it[c]++ }
        return CircleInsertion(arrangement, sides, m, counts, pts, true, false, this)
    }

    /**
     * The new arrangement (the new circle has index `n`), null while not closed.
     * @throws InvalidArrangementException never for a closed curve (a bug otherwise)
     */
    fun result(): Arrangement? {
        if (!isClosed) return null
        val arr = arrangement
        val label = arr.n + 1
        fun sign(p: CurvePoint) = if (p.dart % 2 == 0) 1 else -1
        val lists = (0 until arr.n).map { c ->
            val list = ArrayList<Int>()
            for (k in arr.offset(c) until arr.offset(c + 1)) {
                list += arr.entry(k)
                for (p in pointsOn(2 * k)) list += sign(points[p]) * label
            }
            list
        }
        // the new circle's entry is minus the circle's entry at the same crossing
        return Arrangement.of(lists + listOf(points.map { -sign(it) * (it.circle + 1) }))
    }

    /**
     * Whether the curve can still be closed (from a state after the first move).
     *
     * Exact. With the curve so far fixed, a completion is a walk through the faces of the map from
     * the current face T to the face Z of P's free corner, crossing parts of circles. A walk that
     * visits a face twice can be shortcut: the loop between the visits is a closed curve, so it
     * crosses every circle an even number of times, and leaving it out keeps all parities and only
     * lowers counts. So a completion exists iff some walk T -> Z crosses every circle `c` at most
     * `2 - crossings(c)` times; a walk visiting every face once is a simple curve.
     *
     * The search runs over states (face, S), S the circles the walk crossed twice. The count of
     * every other circle is its side parity (its side of the face against T's), so (face, S)
     * determines all counts. A state is dominated by one at the same face with a subset of S (it
     * allows every move the other allows), states are processed by increasing |S| and dominated
     * ones dropped. If more than [SEARCH_LIMIT] states are stored, the search gives up and answers
     * true (the move is offered, it may turn out to strand the curve).
     */
    internal fun completable(): Boolean {
        check(started && !isClosed)
        val m = map
        val faceOf = IntArray(m.size) { -1 }
        val first = ArrayList<Int>()
        for (d in 0 until m.size) {
            if (faceOf[d] >= 0) continue
            var e = d
            do {
                faceOf[e] = first.size
                e = m.next[e]
            } while (e != d)
            first += d
        }
        val t = faceOf[m.tip]
        val z = faceOf[m.corner]
        if (t == z) return true
        val faceCount = first.size
        val sideOf = arrayOfNulls<LongArray>(faceCount)
        for (d in 0 until m.size) if (m.circle[d] >= 0) sideOf[faceOf[d]] = sides.of(arrangement.faceOfDart[m.along[d]])
        val sideT = sideOf[t]!!
        val words = sideT.size
        val stored = arrayOfNulls<ArrayList<LongArray>>(faceCount)
        val buckets = ArrayList<ArrayDeque<Pair<Int, LongArray>>>()
        var storedCount = 0
        fun add(f: Int, set: LongArray, size: Int) {
            val list = stored[f] ?: ArrayList<LongArray>().also { stored[f] = it }
            if (list.any { s -> (0 until words).all { s[it] and set[it].inv() == 0L } }) return
            list += set
            storedCount++
            if (storedCount > largestSearch) largestSearch = storedCount
            while (buckets.size <= size) buckets.add(ArrayDeque())
            buckets[size].addLast(f to set)
        }
        add(t, LongArray(words), 0)
        var size = 0
        while (size < buckets.size) {
            val queue = buckets[size]
            while (queue.isNotEmpty()) {
                if (storedCount > SEARCH_LIMIT) {
                    searchLimitHits++
                    return true
                }
                val (f, set) = queue.removeFirst()
                val sideF = sideOf[f]!!
                val start = first[f]
                var d = start
                do {
                    val c = m.circle[d]
                    if (c >= 0) {
                        val w = c ushr 6
                        val bit = 1L shl (c and 63)
                        if (set[w] and bit == 0L) {
                            // count of c so far: 1 if f is on the other side of c than T, else 0
                            val count = if ((sideF[w] xor sideT[w]) and bit != 0L) 2 else 1
                            if (count <= 2 - used[c]) {
                                val g = faceOf[m.twin[d]]
                                if (g == z) return true
                                if (count == 2) add(g, set.copyOf().also { it[w] = it[w] or bit }, size + 1) else add(g, set, size)
                            }
                        }
                    }
                    d = m.next[d]
                } while (d != start)
            }
            size++
        }
        return false
    }

    companion object {
        /** The lookahead search gives up (answers "possible") above this many stored states. */
        const val SEARCH_LIMIT = 200_000

        /** How often the lookahead hit [SEARCH_LIMIT] (for tests and measurements). */
        internal var searchLimitHits = 0

        /** The most states one lookahead search stored (for measurements). */
        internal var largestSearch = 0

        /**
         * Starts a new circle at a point P inside the edge of [dart]; the first move goes into
         * either face of the edge (the other dart of the edge gives the same moves, the face to the
         * right of [dart] first).
         */
        fun start(arr: Arrangement, dart: Int): CircleInsertion {
            require(dart in 0 until arr.dartCount) { "no dart $dart" }
            val map = CurveMap.of(arr)
            val second = map.split(dart, arr.size)
            map.tip = dart
            map.corner = map.twin[second]
            val c = arr.circleOfDart(dart)
            return CircleInsertion(
                arr, Sides(arr), map, IntArray(arr.n).also { it[c] = 1 }, listOf(CurvePoint(c, dart)),
                started = false, isClosed = false, previous = null,
            )
        }

        /**
         * Whether a new circle can be threaded starting on the edge of [dart]. Always true: the
         * curve can cross the start edge a second time next to P and come back (a digon).
         */
        fun isPossibleFrom(arr: Arrangement, dart: Int): Boolean = start(arr, dart).candidates.isNotEmpty()
    }
}

/** For every face of the arrangement, its side of every circle (bit c) relative to face 0. */
private class Sides(arr: Arrangement) {
    private val words = (arr.n + 63) / 64
    private val side = arrayOfNulls<LongArray>(arr.faceCount)

    init {
        side[0] = LongArray(words)
        val queue = ArrayDeque(listOf(0))
        while (queue.isNotEmpty()) {
            val f = queue.removeFirst()
            for (a in arr.faces[f]) {
                val g = arr.faceOfDart[arr.alpha(a)]
                if (side[g] != null) continue
                val c = arr.circleOfDart(a)
                side[g] = side[f]!!.copyOf().also { it[c ushr 6] = it[c ushr 6] xor (1L shl (c and 63)) }
                queue.addLast(g)
            }
        }
    }

    fun of(face: Int): LongArray = side[face]!!
}

/**
 * The planar map of the arrangement plus the curve: darts with face successor [next] (the face is
 * on the right), [twin] and [origin] vertex. Circle darts carry their [circle] and the original
 * dart they run along ([along], a part of it), and [succ], the next part along it (-1 at the end;
 * an original dart stays the first part). Chord darts have circle and along -1. [tip] arrives at
 * the curve's end and [corner] at P, both with a circle dart after them.
 */
private class CurveMap(
    val next: IntArray,
    val twin: IntArray,
    val origin: IntArray,
    val circle: IntArray,
    val along: IntArray,
    val succ: IntArray,
    var size: Int,
    var tip: Int,
    var corner: Int,
) {
    fun copy() = CurveMap(
        next.copyOf(), twin.copyOf(), origin.copyOf(), circle.copyOf(), along.copyOf(), succ.copyOf(),
        size, tip, corner,
    )

    /** Splits dart [d] and its twin at the new vertex [v]; returns the second part of [d]. */
    fun split(d: Int, v: Int): Int {
        val t = twin[d]
        val d2 = size
        val t2 = size + 1
        size += 2
        origin[d2] = v
        origin[t2] = v
        circle[d2] = circle[d]
        along[d2] = along[d]
        circle[t2] = circle[t]
        along[t2] = along[t]
        twin[d] = t2
        twin[t2] = d
        twin[d2] = t
        twin[t] = d2
        next[d2] = next[d]
        next[d] = d2
        next[t2] = next[t]
        next[t] = t2
        succ[d2] = succ[d]
        succ[d] = d2
        succ[t2] = succ[t]
        succ[t] = t2
        // a tracked dart arrives at its vertex with its second part now
        if (tip == d) tip = d2 else if (tip == t) tip = t2
        if (corner == d) corner = d2 else if (corner == t) corner = t2
        return d2
    }

    /** Adds a chord from the end of [x] to the end of [y], both on the same face; it splits the face. */
    fun chord(x: Int, y: Int) {
        val e = size
        val e2 = size + 1
        size += 2
        val nx = next[x]
        val ny = next[y]
        origin[e] = origin[nx]
        origin[e2] = origin[ny]
        circle[e] = -1
        circle[e2] = -1
        along[e] = -1
        along[e2] = -1
        succ[e] = -1
        succ[e2] = -1
        twin[e] = e2
        twin[e2] = e
        next[x] = e
        next[e] = ny
        next[y] = e2
        next[e2] = nx
    }

    companion object {
        fun of(arr: Arrangement): CurveMap {
            val darts = arr.dartCount
            // the curve has at most 2n points: a split and a chord each, plus the closing chord
            val capacity = darts + 8 * arr.n + 8
            val next = IntArray(capacity)
            val twin = IntArray(capacity)
            val origin = IntArray(capacity)
            val circle = IntArray(capacity)
            val along = IntArray(capacity)
            val succ = IntArray(capacity) { -1 }
            for (d in 0 until darts) {
                val k = d / 2
                next[d] = arr.faceSuccessors[d]
                twin[d] = arr.alpha(d)
                origin[d] = minOf(k, arr.partners[k])
                circle[d] = arr.circleOfCrossing(k)
                along[d] = d
            }
            return CurveMap(next, twin, origin, circle, along, succ, darts, -1, -1)
        }
    }
}

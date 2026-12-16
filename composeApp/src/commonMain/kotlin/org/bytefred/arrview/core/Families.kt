package org.bytefred.arrview.core

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A family of arrangements with a generator (as PoCoView's point set families): the user enters n,
 * the family produces an arrangement of n pseudocircles, for every n in [minN]..[maxN].
 */
interface ArrangementFamily {
    val id: String
    val name: String

    /** One or two short sentences. */
    val description: String

    /** Its literature: papers (the info's "Literature:" lines). */
    val references: List<ExampleLink>

    /** What every generated arrangement is (`FamiliesTest` checks them). */
    val properties: Set<ExampleProperty>

    /** Not yet approved by Manfred (doc/CHECK_NEEDED.md): its leaf carries the "check needed" tag. */
    val checkNeeded: Boolean get() = false

    /** Smallest n of the construction. */
    val minN: Int

    /** Largest n offered: the app still draws it without problems (doc/SPEC.md). */
    val maxN: Int

    /** The name of the generated arrangement for [n], `n<N>-<class>-<id>` as the bundled examples. */
    fun arrangementName(n: Int): String

    /** Whether the construction exists for [n] (some families skip values between [minN] and [maxN]). */
    fun accepts(n: Int): Boolean = n in minN..maxN

    /** @throws IllegalArgumentException if n is not [accepts]ed. */
    fun generate(n: Int): Arrangement
}

/** The accepted n of [this], in order. */
val ArrangementFamily.values: List<Int> get() = (minN..maxN).filter(::accepts)

val FAMILIES: List<ArrangementFamily> = listOf(FurediPalastiFamily, BlancFamily, MinTrianglesFamily)

private fun ArrangementFamily.checkN(n: Int) =
    require(accepts(n)) { "$name: n must be one of ${values.joinToString()}; $n requested" }

/**
 * Füredi–Palásti (1984), Example 1: the lines `L((2i + 1)π/n)`, `i = 0..n-1`, where `L(α)` is the line
 * through `P(α)` and `P(π - 2α)` on the unit circle (the tangent at `P(α)` if the two coincide). By
 * their Lemma three of them never meet in a point, so the arrangement is simple for every n. Each line
 * becomes a great circle on the sphere (its two halves in the projective plane), so the number of
 * triangles is twice theirs: `2n(n - 3)/3` for `n ≡ 0 (mod 6)` (their Table 1 for the other n).
 */
object FurediPalastiFamily : ArrangementFamily {
    override val id = "fueredi-palasti"
    override val name = "Füredi–Palásti"
    override val description =
        "Great pseudocircles from the Füredi–Palásti line arrangement, many triangles: 2n(n - 3)/3 for n divisible by 6."
    override val references = listOf(
        ExampleLink(
            "Arrangements of lines with a large number of triangles", "https://doi.org/10.1090/S0002-9939-1984-0760946-2",
            "Füredi, Palásti", 1984,
        ),
        ExampleLink("Arrangements of pseudocircles: triangles and drawings", "https://arxiv.org/abs/1708.06449", "Felsner, Scheucher", 2017),
    )
    override val properties = setOf(ExampleProperty.GREAT, ExampleProperty.INTERSECTING, ExampleProperty.DIGON_FREE)
    override val minN = 3
    override val maxN = 42

    override fun arrangementName(n: Int) = "n$n-great-$id"

    override fun generate(n: Int): Arrangement {
        checkN(n)
        return greatCircles(List(n) { line((2 * it + 1) * PI / n) })
    }

    /** `L(α)` in homogeneous coordinates (`a x + b y + c = 0`). */
    private fun line(alpha: Double): DoubleArray {
        val beta = PI - 2 * alpha
        val p = doubleArrayOf(cos(alpha), sin(alpha), 1.0)
        val q = doubleArrayOf(cos(beta), sin(beta), 1.0)
        val l = cross(p, q)
        // P(α) = P(π - 2α): the tangent x cos α + y sin α = 1
        return if (norm(l) < 1e-9) doubleArrayOf(cos(alpha), sin(alpha), -1.0) else l
    }
}

/**
 * Perfect arrangements of n great pseudocircles, `2n(n - 1)/3` triangles: twice the `n(n - 1)/3` of a
 * projective pseudoline arrangement (the bound of Blanc's Theorem 2 for n ≡ 0, 4 mod 6), as in Blanc,
 * "The best polynomial bounds for the number of triangles in a simple arrangement of n pseudo-lines"
 * (arXiv 0801.2845). Seeds: the affine arrangements of 3, 15, 21, 23 and 27 pseudolines of his
 * Figure 7 (with a line far away the projective n = 4, 16, 22, 24, 28 of Proposition 5.1), read from
 * the paper's vector drawing (`scripts/probe/blanc_figure7_seeds.py`). Each is doubled by Lemma 4.1
 * ([WiringDiagram.doubled]): n becomes 2n - 2 (Corollary 4.2, 5.3: n = m 2^t + 2 for m = 4, 14, 20,
 * 22, 26, and n = 4). Every member is checked (great, `2n(n - 1)/3` triangles); one that fails is
 * not offered. Figure 4's n = 26 has (n(n - 1) - 5)/3 triangles, not perfect, so it is not a seed.
 */
object BlancFamily : ArrangementFamily {
    override val id = "blanc"
    override val name = "Blanc"
    override val description =
        "Great pseudocircles with 2n(n - 1)/3 triangles, the maximum: Blanc's Figure 7 (n = 4, 16, 22, 24, 28) and his " +
            "doubling n -> 2n - 2; offered for n = 4, 6, 10, 16, 18, 22, 24, 28, 30, 34, 42 (up to the cap 42)."
    override val references = listOf(
        ExampleLink(
            "The best polynomial bounds for the number of triangles in a simple arrangement of n pseudo-lines",
            "https://arxiv.org/abs/0801.2845", "Blanc", 2008,
        ),
    )
    override val properties = setOf(ExampleProperty.GREAT, ExampleProperty.INTERSECTING, ExampleProperty.DIGON_FREE)
    override val checkNeeded = true
    override val minN = 4
    override val maxN = 42

    /**
     * Figure 7's affine arrangements of m pseudolines as wiring diagrams: the tracks of the swaps from
     * left to right, one base-36 digit each (`scripts/probe/blanc_figure7_seeds.py`).
     */
    internal val SEEDS: Map<Int, String> = mapOf(
        3 to "010",
        15 to "02432102468a98765432102468765432468a98765468acba98765432102468acba98765432468acdcba9876543" +
            "2102468a98768ac",
        21 to "13579bdcba9bdfedcba9876579bdfhgfedcba9876543213543579bdfhgfedcba9876579879ba9bdcbdfedfhjih" +
            "gfedcba987654321013579bdfhjihgfedcba9876543213543576579879ba9bdcba9876579879bdfedcba9bdfhg" +
            "fedcba9bdfhjihgfedcbdfhgfedfhj",
        23 to "02465468768a98acbacedcegfedcba98765432102465432468765468a98768acba98acedcbacegfegihgikjihg" +
            "fedcba98765432102468acegfedcba98765432468acegihgfedcba98765468768a98acbacedcegfegikjihgfed" +
            "cba98acbacedcegfegiklkjihgfedcba98765432102468765432468a98768a98acbacegik",
        27 to "02102468765432465468768acedcba98acbacedcegikjihgfegihgikjikmlkmonmlkjihgfedcba987654321024" +
            "68acegikmoponmlkjihgfedcba98765432102468acedcba98765432468acegfedcba98765468acegihgfedcba9" +
            "8768acegikjihgfedcba98765432468acegikmlkjihgfedcba98765468acegikmonmlkjihgfedcba9876543246" +
            "8acegikjihgfedcba98acegikmlkjihgfedcbacegikmonmlkjihgfedcba98acegihgfegikmonmlkmo",
    )

    internal fun seed(m: Int): WiringDiagram = WiringDiagram(m, SEEDS.getValue(m).map { it.digitToInt(36) }.toIntArray())

    /** The affine wiring diagrams (n - 1 wires) by n, only the perfect ones (a seed or doubling that fails or throws ends its chain). */
    private val diagrams: Map<Int, WiringDiagram> by lazy {
        val result = HashMap<Int, WiringDiagram>()
        for (m in SEEDS.keys) {
            var d: WiringDiagram? = runCatching { seed(m) }.getOrNull()?.takeIf(::isPerfect)
            while (d != null && d.n + 1 <= maxN) {
                result[d.n + 1] = d
                d = if (2 * d.n <= maxN) double(d) else null
            }
        }
        result
    }

    override fun accepts(n: Int) = n in diagrams

    override fun arrangementName(n: Int) = "n$n-great-$id"

    override fun generate(n: Int): Arrangement {
        checkN(n)
        return diagrams.getValue(n).toGreat()
    }

    /** The great pseudocircles of [n] pseudolines plus infinity have [target] triangles when perfect. */
    internal fun target(n: Int) = 2 * n * (n - 1) / 3

    /**
     * Great (intersecting, every triple a Krupp), simple (n(n - 1) + 2 faces; a wiring diagram has one
     * swap per crossing anyway) and `2n(n - 1)/3` triangles.
     */
    internal fun isPerfect(d: WiringDiagram): Boolean = d.toGreat().let {
        val n = d.n + 1
        it.isGreat && it.faceCount == n * (n - 1) + 2 && it.triangleCount == target(n)
    }

    /**
     * Lemma 4.1 on wire 0 (in a perfect arrangement every pseudoline touches n - 1 triangles, as the
     * lemma needs). The parity of the first row is the paper's choice by the side where s_1 and s_2
     * meet; we take the parity that gives a perfect arrangement (the other does not), null if neither does.
     */
    private fun double(d: WiringDiagram): WiringDiagram? =
        (0..1).firstNotNullOfOrNull { p -> runCatching { d.doubled(0, p) }.getOrNull()?.takeIf(::isPerfect) }
}

/**
 * The arrangement of the great circles with the given normals: on circle i the crossings with circle j
 * are `±(N_i × N_j)`, in the order of their angle on circle i; j crosses i to the left (+) if the
 * tangents `N_i × p`, `N_j × p` turn counter-clockwise seen from outside at p. Throws if three circles
 * meet in a point (two crossings too close on a circle).
 */
internal fun greatCircles(normals: List<DoubleArray>): Arrangement {
    val unit = normals.map { v -> norm(v).let { l -> DoubleArray(3) { v[it] / l } } }
    val lists = unit.mapIndexed { i, ni ->
        val u = cross(ni, doubleArrayOf(0.3, 0.7, 0.11)).let { v -> norm(v).let { l -> DoubleArray(3) { v[it] / l } } }
        val w = cross(ni, u)
        val crossings = ArrayList<Pair<Double, Int>>()
        for ((j, nj) in unit.withIndex()) {
            if (j == i) continue
            val p = cross(ni, nj)
            for (q in listOf(p, DoubleArray(3) { -p[it] })) {
                val left = dot(cross(cross(ni, q), cross(nj, q)), q) > 0
                crossings += atan2(dot(q, w), dot(q, u)) to if (left) j + 1 else -(j + 1)
            }
        }
        crossings.sortBy { it.first }
        val gaps = crossings.zipWithNext { a, b -> b.first - a.first } + (crossings.first().first + 2 * PI - crossings.last().first)
        require(gaps.min() > 1e-9) { "three great circles through one point" }
        crossings.map { it.second }
    }
    return Arrangement.of(lists)
}

private fun cross(a: DoubleArray, b: DoubleArray) =
    doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

private fun norm(a: DoubleArray) = sqrt(dot(a, a))

/**
 * Digon-free intersecting arrangements with the minimum number of triangles, `⌈4n/3⌉` (Felsner, Roch,
 * Scheucher, Theorem 4), ported from the Lean proof `Pca.Arrangement.trimin` (lean-proofs,
 * `CombinatorialGeometry/Pca/TriMin/`): the Krupp arrangement, then rounds that replace the newest
 * curve by a bundle of four, one curve at a time (walks `t2N`, `t3N`, `t4N`); n = 6 + 3k + r is k
 * rounds after the first one, plus r curves of the next.
 */
object MinTrianglesFamily : ArrangementFamily {
    override val id = "min-triangles"
    override val name = "Digon-free, ⌈4n/3⌉ triangles"
    override val description =
        "Intersecting and digon-free with ⌈4n/3⌉ triangles, the minimum: every curve of the Krupp arrangement " +
            "is replaced by bundles of 4, one after another."
    override val references = listOf(
        ExampleLink("Arrangements of pseudocircles: on digons and triangles", "https://arxiv.org/abs/2208.12110", "Felsner, Roch, Scheucher", 2022),
    )
    override val properties = setOf(ExampleProperty.INTERSECTING, ExampleProperty.DIGON_FREE)
    override val minN = 6
    override val maxN = 42

    override fun arrangementName(n: Int) = "n$n-digonfree-$id"

    override fun generate(n: Int): Arrangement {
        checkN(n)
        val k = (n - 6) / 3
        val r = (n - 6) % 3
        var w = Walk(TWO, doubleWalk(TWO, 0))
        var s = intArrayOf(0, 1, 2)
        repeat(k + 1) { round(w, s).let { (_, _, w4, next) -> w = w4; s = next } }
        val a = if (r == 0) w.ins else round(w, s).let { if (r == 1) it.w2.ins else it.w3.ins }
        return a.toArrangement()
    }

    /**
     * An arrangement in the dart model of the Lean proof (`Pca/Model.lean`): darts `0 until size`, the
     * rotation [sig] at a crossing, the reverse dart [al] and the [cur]ve of every dart.
     */
    private class Darts(val n: Int, val sig: IntArray, val al: IntArray, val cur: IntArray) {
        val size get() = sig.size

        fun straight(d: Int) = sig[sig[al[d]]]

        /** Crossing sequences in ArrView's convention (+(e+1) if `sig` turns from c forward to e forward). */
        fun toArrangement(): Arrangement {
            val forward = BooleanArray(size)
            val orbits = (0 until n).map { c ->
                val start = (0 until size).first { cur[it] == c }
                val orbit = mutableListOf(start)
                var d = straight(start)
                while (d != start) { orbit += d; d = straight(d) }
                orbit.forEach { forward[it] = true }
                orbit
            }
            return Arrangement.of(orbits.map { o -> o.map { d -> sig[d].let { e -> if (forward[e]) cur[e] + 1 else -(cur[e] + 1) } } })
        }

        /** `Pca.Great.InsWalk.ins`: a new curve crossing the darts [t] in order; new darts `size + 4i + r`. */
        fun insert(t: IntArray): Darts {
            val k = t.size
            val nn = size + 4 * k
            val s = sig.copyOf(nn)
            val a = al.copyOf(nn)
            val c = cur.copyOf(nn)
            for (i in 0 until k) {
                val base = size + 4 * i
                for (r in 0 until 4) {
                    s[base + r] = base + S4[r]
                    c[base + r] = if (r < 2) cur[t[i]] else n
                }
                a[t[i]] = base; a[base] = t[i]
                a[al[t[i]]] = base + 1; a[base + 1] = al[t[i]]
                val next = size + 4 * ((i + 1) % k) + 3
                a[base + 2] = next; a[next] = base + 2
            }
            return Darts(n + 1, s, a, c)
        }
    }

    private val S4 = intArrayOf(3, 2, 0, 1)

    /** `two` (`Pca/TriMin/Base.lean`): two crossing curves, 8 darts. */
    private val TWO = Darts(2, intArrayOf(1, 2, 3, 0, 5, 6, 7, 4), intArrayOf(7, 6, 5, 4, 3, 2, 1, 0), intArrayOf(1, 0, 1, 0, 0, 1, 0, 1))

    /** An `InsWalk`: [a0] and the crossed darts [t]; [ins] has the newest curve. The darts of `Api.lean`. */
    private class Walk(val a0: Darts, val t: IntArray) {
        val ins = a0.insert(t)
        val k get() = t.size
        private fun dart(i: Int, r: Int) = a0.size + 4 * (i % k) + r
        fun p(i: Int) = dart(i, 2)
        fun q(i: Int) = dart(i, 3)
        fun v(i: Int) = dart(i, 1)
        fun tn(i: Int) = t[i % k]
    }

    /** `Dbl.t` (`Pca/Great/Dbl_Walk.lean`): doubling the curve of [y0]. */
    private fun doubleWalk(a: Darts, y0: Int): IntArray {
        val n = a.n
        val y = IntArray(2 * (n - 1)).also { it[0] = y0; for (i in 1 until it.size) it[i] = a.straight(it[i - 1]) }
        fun y(i: Int) = y[i % y.size]
        val s = a.sig
        return IntArray(2 * n) { i ->
            when {
                i == 0 -> y(0)
                i <= n - 1 -> s[y(2 * (n - 1) + 1 - i)]
                i == n -> a.al[y(n - 1)]
                else -> a.al[s[s[s[y(2 * n - i)]]]]
            }
        }
    }

    private data class Round(val w2: Walk, val w3: Walk, val w4: Walk, val next: IntArray)

    /** One round (`W2`, `W3`, `W4` with `t2N`, `t3N`, `t4N`) at the twists `s = (s3, s4, s1)`, `s2 = K0 - 1`. */
    private fun round(w0: Walk, s: IntArray): Round {
        val (s3, s4, s1) = s
        val k0 = w0.k
        val w2 = Walk(w0.ins, IntArray(k0 + 2) { i ->
            when {
                i == 0 -> w0.p(k0 - 1)
                i <= s1 + 1 -> w0.tn(i - 1)
                i == s1 + 2 -> w0.q(s1 + 1)
                else -> w0.v(i - 2)
            }
        })
        val w3 = Walk(w2.ins, IntArray(k0 + 4) { j ->
            when {
                j == 0 -> w0.p(s3)
                j == 1 -> w2.p(s3 + 1)
                j + s3 <= k0 + 1 -> w2.tn(j + s3)
                j + s3 == k0 + 2 -> w2.q(0)
                else -> w0.v(j + s3 - (k0 + 3))
            }
        })
        val w4 = Walk(w3.ins, IntArray(k0 + 6) { j ->
            when {
                j == 0 -> w0.p(s4)
                j == 1 -> w2.p(s4 + 1)
                j == 2 -> w3.p(s4 + 1 - s3)
                j + s4 <= k0 + 4 + s3 -> w3.tn(j + s4 - s3 - 1)
                j + s4 == k0 + 5 + s3 -> w3.q(0)
                else -> w0.v(j + s4 - (k0 + 5))
            }
        })
        return Round(w2, w3, w4, intArrayOf(2, s1 + 3 - s4, k0 + 4 + s3 - s4))
    }
}

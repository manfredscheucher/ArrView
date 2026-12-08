package org.bytefred.arrview.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SymmetryTest {
    @Test
    fun kruppHasTheSymmetriesOfTheOctahedron() {
        val krupp = Arrangement.krupp()
        assertEquals(48, krupp.automorphisms.size)
        for (phi in krupp.automorphisms) {
            assertEquals(phi.size, phi.toSet().size, "a permutation")
            for (a in phi.indices) assertEquals(phi[krupp.alpha(a)], krupp.alpha(phi[a]))
        }
    }

    @Test
    fun twoCirclesHaveTheSymmetriesOfTheSquare() {
        // 4 darts per crossing, 2 crossings, mirror images: 16
        assertEquals(16, Arrangement.two().automorphisms.size)
    }

    @Test
    fun symmetryCountsOfKnownArrangements() {
        // the Krupp is the octahedron's great circles, the two circles the square's equator and a meridian
        assertEquals(Symmetries(24, 24), Arrangement.krupp().symmetries)
        assertEquals(Symmetries(8, 8), Arrangement.two().symmetries)
        // the great circles of the icosahedron (6 through opposite vertices): the full icosahedral group
        val icosahedral = Examples.byName("n6-great-triangle-saturated-1")!!.arrangement(0)
        assertTrue(icosahedral.isGreat)
        assertEquals(Symmetries(60, 60), icosahedral.symmetries)
        // the start example (8 triangles): 24 rotations, but it is not its own mirror image
        assertEquals(Symmetries(24, 0), Examples.start.arrangement().symmetries)
        // the website's names say the symmetry group order
        val named = mapOf(
            "n6-connected-nonr-sym24" to Symmetries(12, 12), "n6-connected-nonr-sym8-1" to Symmetries(8, 0),
            "n6-connected-nonr-sym8-2" to Symmetries(4, 4), "n6-connected-nonr-sym4-1" to Symmetries(4, 0),
            "n6-connected-nonr-sym4-2" to Symmetries(4, 0), "n6-intersecting-nonr-sym6-2" to Symmetries(3, 3),
            "n6-intersecting-nonr-sym6-3" to Symmetries(3, 3),
        )
        for ((name, sym) in named) {
            assertEquals(sym, Examples.byName(name)!!.arrangement(0).symmetries, name)
            assertEquals(Regex("sym(\\d+)").find(name)!!.groupValues[1].toInt(), sym.total, name)
        }
    }

    @Test
    fun symmetriesShowTheirSplit() {
        assertEquals("12 (6 rotations, 6 mirrored)", Symmetries(6, 6).toString())
        assertEquals("3 (3 rotations)", Symmetries(3, 0).toString())
        assertEquals("2 (1 rotation, 1 mirrored)", Symmetries(1, 1).toString())
        assertEquals("1", Symmetries(1, 0).toString())
    }

    /**
     * Brute force: the symmetries are the relabelings, reorientations of the circles and mirror images
     * (all n! 2^n 2 of them) that give the same sequences up to the start of every list; one per
     * symmetry, since a symmetry keeping every circle, its direction and the sides fixes every crossing.
     */
    @Test
    fun symmetriesAreTheRelabelingsMappingTheArrangementToItself() {
        val arrangements = listOf("n2-intersecting-all", "n3-connected-all", "n4-connected-all").flatMap { name ->
            Examples.byName(name)!!.let { s -> (0 until s.size).map(s::arrangement) }
        } + listOf("n5-connected-all", "n5-intersecting-all", "n5-great-all").flatMap { name ->
            Examples.byName(name)!!.let { s -> (0 until s.size step 97).map(s::arrangement) }
        }
        for (arr in arrangements) {
            var rotations = 0
            var mirrored = 0
            for (perm in permutations(arr.n)) {
                val relabeled = arr.relabeled(perm)
                for (flips in 0 until (1 shl arr.n)) {
                    val reoriented = (0 until arr.n).filter { flips shr it and 1 == 1 }.fold(relabeled) { a, c -> a.reversed(c) }
                    if (sameUpToStarts(reoriented, arr)) rotations++
                    if (sameUpToStarts(reoriented.mirrored(), arr)) mirrored++
                }
            }
            assertEquals(Symmetries(rotations, mirrored), arr.symmetries, "${arr.lists}")
        }
    }

    private fun sameUpToStarts(a: Arrangement, b: Arrangement): Boolean = (0 until a.n).all { c ->
        val x = a.list(c)
        val y = b.list(c)
        x.size == y.size && (x.isEmpty() || x.indices.any { shift -> x.indices.all { x[(it + shift) % x.size] == y[it] } })
    }

    private fun permutations(n: Int): List<List<Int>> =
        if (n == 0) listOf(emptyList()) else permutations(n - 1).flatMap { p -> (0..p.size).map { i -> p.take(i) + (n - 1) + p.drop(i) } }

    @Test
    fun theDefaultOuterFaceHasTheMostSymmetries() {
        for (set in Examples.sets.filter { it.n <= 6 }) {
            val arr = set.arrangement(0)
            for (model in DrawModel.entries) {
                if (model == DrawModel.MODEL1 && !arr.hasModel1) continue
                val f = arr.defaultOuterFace(model)
                assertTrue(arr.canBeOuter(f, model), set.name)
                val sym = arr.outerFaceSymmetries(model)
                assertEquals(sym.values.max(), sym.getValue(f), set.name)
                // among the most symmetric ones the first with the most sides
                val best = sym.keys.filter { sym.getValue(it) == sym.values.max() }
                assertEquals(best.first { arr.faces[it].size == best.maxOf { g -> arr.faces[g].size } }, f, set.name)
            }
        }
    }

    @Test
    fun kruppOuterFaceIsATriangleWithItsSixSymmetries() {
        // model 1: G2 is the octahedron; a triangle face is fixed by 6 automorphisms (all faces alike)
        val krupp = Arrangement.krupp()
        val sym = krupp.outerFaceSymmetries(DrawModel.MODEL1)
        assertEquals(8, sym.size)
        assertTrue(sym.values.all { it == 6 }, "$sym")
    }

    /**
     * The map automorphism counts equal sage's graph automorphism group orders (draw7.sage: `G2`
     * with a pendant edge at every vertex of the face; draw3.sage: the vertex-edge-face graph
     * without the face's vertex), counted here by a plain search over vertex maps.
     */
    @Test
    fun symmetriesAreTheGraphAutomorphismCounts() {
        val sets = listOf("n3-intersecting-all", "n4-intersecting-all", "n3-connected-all", "n4-connected-all")
        val arrangements = sets.flatMap { name -> Examples.byName(name)!!.let { s -> (0 until s.size).map(s::arrangement) } } +
            listOf("n5-connected-all", "n5-intersecting-all").flatMap { name -> Examples.byName(name)!!.let { s -> (0 until s.size step 25).map(s::arrangement) } } +
            Examples.start.arrangement() + Arrangement.two()
        var checked = 0
        for (arr in arrangements) {
            val primal = PrimalGraph(arr)
            if (arr.hasModel1) {
                val g2 = primal.graph.withoutEdges(arr.digonEdges())
                for ((f, sym) in arr.outerFaceSymmetries(DrawModel.MODEL1)) {
                    val adj = adjacency(g2)
                    for (v in arr.faces[f].map { primal.vertexOfCrossing[it / 2] }.toSet()) {
                        adj += mutableSetOf(v)
                        adj[v] += adj.size - 1
                    }
                    assertEquals(countAutomorphisms(adj), sym, "model 1, ${arr.lists}, face $f")
                    checked++
                }
            }
            val vef = VertexEdgeFaceGraph(primal)
            for ((f, sym) in arr.outerFaceSymmetries(DrawModel.MODEL2)) {
                val vf = vef.crossingCount + vef.arcCount + primal.graph.faceOfDart[arr.planeDartOf(arr.faces[f][0])]
                assertEquals(countAutomorphisms(adjacency(vef.graph.withoutVertex(vf))), sym, "model 2, ${arr.lists}, face $f")
                checked++
            }
        }
        assertTrue(checked > 300, "$checked faces")
    }

    private fun adjacency(g: PlaneGraph): MutableList<MutableSet<Int>> =
        MutableList(g.vertexCount) { v -> g.neighbors(v).toMutableSet() }

    /** Number of automorphisms of the simple graph [adj] (connected), by backtracking in BFS order. */
    private fun countAutomorphisms(adj: List<Set<Int>>): Int {
        val n = adj.size
        val order = ArrayList<Int>()
        val parent = IntArray(n) { -1 }
        val seen = BooleanArray(n)
        seen[0] = true
        order += 0
        var i = 0
        while (i < order.size) {
            for (u in adj[order[i]]) if (!seen[u]) { seen[u] = true; parent[u] = order[i]; order += u }
            i++
        }
        require(order.size == n) { "connected" }
        val image = IntArray(n) { -1 }
        val used = BooleanArray(n)
        fun extend(pos: Int): Int {
            if (pos == n) return 1
            val v = order[pos]
            val candidates = if (parent[v] >= 0) adj[image[parent[v]]] else (0 until n).toSet()
            var count = 0
            for (w in candidates) {
                if (used[w] || adj[w].size != adj[v].size) continue
                // edges to the vertices mapped so far must be kept, non-edges too
                val consistent = (0 until pos).all { p -> val u = order[p]; (u in adj[v]) == (image[u] in adj[w]) }
                if (!consistent) continue
                image[v] = w
                used[w] = true
                count += extend(pos + 1)
                used[w] = false
                image[v] = -1
            }
            return count
        }
        return extend(0)
    }
}

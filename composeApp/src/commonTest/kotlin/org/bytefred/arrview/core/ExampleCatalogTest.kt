package org.bytefred.arrview.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Every member of every example set through all text forms, and what the groups and descriptions
 * state about them (ExamplesTest has the sizes, validity, classes and named triangle counts).
 */
class ExampleCatalogTest {
    private fun set(name: String) = assertNotNull(Examples.byName(name), name)

    private fun members(name: String): List<Arrangement> = set(name).let { s -> (0 until s.size).map(s::arrangement) }

    /** For every edge (the arc from crossing `k` to the next one on its circle), the number of triangles on it. */
    private fun trianglesPerEdge(arr: Arrangement): IntArray {
        val count = IntArray(arr.size)
        for (f in arr.faces.filter { it.size == 3 }) for (a in f) count[if (a % 2 == 0) a / 2 else arr.previousOnCircle(a / 2)]++
        return count
    }

    @Test
    fun everyMemberRoundTripsThroughAllTextForms() {
        var count = 0
        for (s in Examples.sets) for (i in 0 until s.size) {
            val arr = s.arrangement(i)
            val what = s.memberName(i)
            // sequences and files keep the arrangement exactly (numbering and orientations)
            assertEquals(arr, Arrangement.parse(arr.toString()), what)
            assertEquals(arr, TextFormat.SEQUENCES.read(TextFormat.SEQUENCES.write(arr)), what)
            val json = readArrangement(arrangementFile(what, arr, FileFormat.JSON))
            assertEquals(what, json.name)
            assertEquals(arr, json.arrangement, what)
            assertEquals(arr, readArrangement(arrangementFile(what, arr, FileFormat.TXT)).arrangement, what)
            // sparse6 numbers the vertices its own way: the same arrangement up to isomorphism
            assertEquals(TextFormat.MODEL1.availableFor(arr), arr.isIntersecting, what)
            val forms = if (arr.isIntersecting) listOf(TextFormat.MODEL1, TextFormat.MODEL2) else listOf(TextFormat.MODEL2)
            for (f in forms) {
                val text = f.write(arr)
                assertTrue(text.startsWith(":"), "$what ${f.label}")
                assertEquals(arr.canonical, f.read(text).canonical, "$what ${f.label}")
                // Import / Open file detect the format (once per set: detection does not depend on the member)
                if (i == 0) assertEquals(arr.canonical, readArrangement(text).arrangement.canonical, "$what ${f.label} detected")
            }
            // a stored model 2 line is not mistaken for model 1 (Import tries model 1 first)
            if (s.text(i).startsWith(":")) assertEquals(arr.canonical, readArrangement(s.text(i)).arrangement.canonical, what)
            count++
        }
        assertEquals(Examples.sets.sumOf { it.size }, count)
    }

    @Test
    fun greatCirclesHaveOnlyKruppTriples() {
        for (s in Examples.sets.filter { it.name.split("-")[1] == "great" }) for (i in 0 until s.size) {
            val arr = s.arrangement(i)
            val n = arr.n
            assertEquals(n * (n - 1) * (n - 2) / 6 to 0, arr.kruppTriples, s.memberName(i))
        }
    }

    @Test
    fun intersectingSetsAlsoHaveMembersWithDigons() {
        for (s in Examples.sets.filter { Regex("n\\d+-intersecting-all").matches(it.name) && it.n >= 3 }) assertTrue(members(s.name).any { it.digonCount > 0 }, s.name)
    }

    @Test
    fun connectedSetsIncludeNonIntersectingMembers() {
        for (s in Examples.sets.filter { Regex("n\\d+-connected-all").matches(it.name) }) {
            val list = members(s.name)
            assertTrue(list.any { !it.isIntersecting && it.nonIntersectingPairCount > 0 }, s.name)
            assertTrue(list.any { it.isIntersecting }, s.name)
        }
    }

    @Test
    fun triangleMinimizersAreMinimalAndComplete() {
        // checkable where all digon-free arrangements are bundled (n = 5, 6; for n = 3, 4 min = max)
        for (n in 5..6) {
            val all = members("n$n-digonfree-all")
            val min = all.minOf { it.triangleCount }
            val set = Examples.inGroup(Examples.group("min-triangles")).single { it.n == n }
            assertEquals("n$n-digonfree-$min-triangles", set.name)
            assertEquals(all.filter { it.triangleCount == min }.map { it.canonical }.toSet(), members(set.name).map { it.canonical }.toSet())
        }
        // "All" up to n = 9, "Some" from n = 10 on; the minimum grows with n
        val sets = Examples.inGroup(Examples.group("min-triangles"))
        for (s in sets) assertTrue(s.description.startsWith(if (s.n <= 9) "All" else "Some"), s.description)
        val minima = sets.map { members(it.name).first().triangleCount }
        assertEquals(minima.sorted(), minima)
    }

    @Test
    fun triangleMaximizersAreMaximal() {
        val digonFree5 = members("n5-digonfree-all")
        assertEquals(12, digonFree5.maxOf { it.triangleCount })
        assertEquals(13, members("n5-intersecting-all").maxOf { it.triangleCount })
        val digonFree6 = members("n6-digonfree-all")
        assertEquals(20, digonFree6.maxOf { it.triangleCount })
        // the website's sets ("All" up to n = 7), then the maxima for n = 8, 9, 10 from the computer search
        val website = Examples.inGroup(Examples.group("max-triangles")).filter { it.source?.startsWith("website/") == true && it.path.startsWith("maxtriangles/") }
        for (s in website) assertTrue(s.description.startsWith(if (s.n <= 7) "All" else "Some"), s.description)
        val max8 = members("n8-intersecting-38-triangles").single()
        assertEquals(38, max8.triangleCount)
        assertTrue(max8.digonCount > 0)
        val max9 = members("n9-digonfree-50-triangles").single()
        assertEquals(50, max9.triangleCount)
        assertTrue(max9.isDigonFree)
        val max10 = members("n10-digonfree-61-triangles").single()
        assertEquals(61, max10.triangleCount)
        assertTrue(max10.isDigonFree)
        // the website's n = 8 set: digon-free, below the maximum 38
        assertTrue(website.filter { it.n == 8 }.all { s -> members(s.name).all { it.isDigonFree && it.triangleCount == 37 } })
        // and Simmons' 16 great pseudocircles with 160 triangles (Roudneff's bound n(n - 1)/3, doubled)
        val simmons = members("n16-great-triangle-saturated-simmons").single()
        assertEquals(2 * 16 * 15 / 3, simmons.triangleCount)
        assertEquals(website.size + 4, Examples.inGroup(Examples.group("max-triangles")).size)
        assertEquals(listOf(FurediPalastiFamily, BlancFamily), Examples.group("max-triangles").families)
        assertEquals(listOf(MinTrianglesFamily), Examples.group("min-triangles").families)
    }

    @Test
    fun digonMaximizersAreMaximalAndComplete() {
        val sets = Examples.inGroup(Examples.group("max-digons"))
        assertEquals(listOf(4, 5, 6, 7), sets.map { it.n })
        assertEquals(listOf(1, 1, 13, 1743), sets.map { it.size })
        for (s in sets) {
            assertEquals("n${s.n}-intersecting-${2 * s.n - 2}-digons", s.name)
            for (arr in members(s.name)) {
                assertTrue(arr.isIntersecting, s.name)
                assertEquals(2 * s.n - 2, arr.digonCount, s.name)
            }
        }
        // complete where all intersecting arrangements are bundled: the members with the most digons
        for (n in 4..5) {
            val all = members("n$n-intersecting-all")
            assertEquals(2 * n - 2, all.maxOf { it.digonCount })
            assertEquals(
                all.filter { it.digonCount == 2 * n - 2 }.map { it.canonical }.toSet(),
                members("n$n-intersecting-${2 * n - 2}-digons").map { it.canonical }.toSet(),
            )
        }
    }

    @Test
    fun namedArrangementsAreWhatTheirDescriptionsSay() {
        fun one(name: String) = set(name).arrangement(0)
        // n = 3: one Krupp (8 triangles) and one NonKrupp among the intersecting ones
        val three = set("n3-intersecting-all")
        val triples = (0 until three.size).map { three.arrangement(it).kruppTriples }.toSet()
        assertEquals(setOf(1 to 0, 0 to 1), triples)
        assertEquals(8, Arrangement.krupp().triangleCount)
        // the label "n = 6, symmetry 2": its symmetry group has order 2, as the paper's figure says
        assertEquals(2, one("n6-intersecting-nonr-all-triangles-krupp").symmetries.total)
        // the website's names say the order of the symmetry group of the paper's N_6^{c24}, N_6^{c8:k}, N_6^{c4:k}, N_6^{i6:k}
        val orders = listOf(
            "n6-connected-nonr-sym24" to 24, "n6-connected-nonr-sym8-1" to 8, "n6-connected-nonr-sym8-2" to 8,
            "n6-connected-nonr-sym4-1" to 4, "n6-connected-nonr-sym4-2" to 4, "n6-intersecting-nonr-sym6-2" to 6,
            "n6-intersecting-nonr-sym6-3" to 6, "n6-intersecting-nonr-edelsbrunner-ramos" to 6,
        )
        for ((name, order) in orders) {
            // the description says it too
            if (name != "n6-intersecting-nonr-edelsbrunner-ramos") assertTrue("symmetry group has order $order" in set(name).description, name)
            assertEquals(order, one(name).symmetries.total, name)
        }
        // "every triangle is a Krupp": the three circles of every triangle form a Krupp
        for (name in listOf("n6-intersecting-nonr-all-triangles-krupp", "n6-digonfree-nonr-2")) {
            val allKrupp = one(name)
            for (f in allKrupp.faces.indices.filter { allKrupp.faces[it].size == 3 }) {
                val (a, b, c) = allKrupp.faceCircles(f).sorted()
                assertTrue(allKrupp.isKrupp(a, b, c), "$name triangle $f")
            }
        }
    }

    @Test
    fun descriptionsNameTheirSize() {
        for (s in Examples.sets) {
            assertTrue(s.description.endsWith("."), s.name)
            assertTrue(" ${s.n} " in s.description, "${s.name}: ${s.description}")
            Regex("""-(\d+)-triangles$""").find(s.name)?.let { assertTrue("${it.groupValues[1]} triangles" in s.description, s.description) }
            Regex("""-(\d+)-digons$""").find(s.name)?.let { assertTrue("${it.groupValues[1]} digons" in s.description, s.description) }
        }
    }

    @Test
    fun triangleSaturatedColoringsAreProper() {
        val colored = Examples.inGroup(Examples.group("triangle-saturated")).filter { it.hasColors }
        assertEquals(6, colored.size)
        for (s in colored) {
            val arr = s.arrangement(0)
            val colors = assertNotNull(s.colors(0), s.name)
            assertEquals(arr.size, colors.size, s.name)
            assertTrue(arr.isDigonFree, s.name)
            for (k in 0 until arr.size) {
                assertTrue(colors[k] in listOf("R", "G", "B"), s.name)
                // one color per crossing, neighbors along a circle differ
                assertEquals(colors[k], colors[arr.partners[k]], "${s.name} crossing $k")
                assertTrue(colors[k] != colors[arr.nextOnCircle(k)], "${s.name} crossing $k")
            }
            // triangle-saturated: every edge lies on exactly one triangle
            assertTrue(trianglesPerEdge(arr).all { it == 1 }, s.name)
            assertEquals(s.name.split("-")[1] == "great", arr.isGreat, s.name)
        }
        // the colored examples are exactly these 6: no other set has colors
        assertEquals(colored, Examples.sets.filter { it.hasColors })
    }

    @Test
    fun koesterHasSevenCirclesAndOneNonCrossingPair() {
        val koester = set("n7-connected-koester")
        assertEquals(false, koester.hasColors)
        val arr = koester.arrangement(0)
        assertEquals(7, arr.n)
        assertEquals(1, arr.nonIntersectingPairCount)
        assertEquals(40, arr.crossingCount)
        // not triangle-saturated: 5 edges lie on no triangle
        assertEquals(5, trianglesPerEdge(arr).count { it == 0 })
    }

    @Test
    fun groupsAreOrderedByN() {
        // every group (also each class of the database) lists its sets by n
        for (g in Examples.groups) {
            val n = Examples.inGroup(g).map { it.n }
            assertEquals(n.sorted(), n, g.toString())
        }
    }
}

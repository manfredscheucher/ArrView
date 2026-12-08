package org.bytefred.arrview.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The example link in the page URL (spec 2026-12-08 "Example links"): parsing and writing the query. */
class ExampleUrlTest {
    private val name = "n6-intersecting-circularizability-unknown"

    private fun number(k: String) = mapOf(NUMBER_PARAM to k)

    @Test
    fun parse() {
        assertEquals(ExampleUrl(name, number("12")), parseExampleUrl("?example=$name&number=12"))
        assertEquals(ExampleUrl(name), parseExampleUrl("?example=$name"))
        assertEquals(ExampleUrl(name), parseExampleUrl("example=$name"))
        // order and other parameters do not matter; values are kept as typed (checked when opened)
        assertEquals(ExampleUrl(name, number("x")), parseExampleUrl("?a=1&number=x&example=$name&b&i=3"))
        assertEquals(ExampleUrl("fueredi-palasti", mapOf("n" to "17")), parseExampleUrl("?example=fueredi-palasti&n=17"))
        assertEquals(ExampleUrl("a b/é", number("3")), parseExampleUrl("?example=a+b%2F%C3%A9&number=3"))
        assertNull(parseExampleUrl(""))
        assertNull(parseExampleUrl("?"))
        assertNull(parseExampleUrl("?number=3"))
        assertNull(parseExampleUrl("?example="))
    }

    @Test
    fun write() {
        assertEquals("?example=$name&number=12", exampleSearch("", ExampleUrl(name, number("12"))))
        assertEquals("?example=$name", exampleSearch("?example=old&number=4", ExampleUrl(name)))
        assertEquals("?example=min-triangles&n=9", exampleSearch("?example=old&number=4", ExampleUrl("min-triangles", mapOf("n" to "9"))))
        // other parameters stay as they are, in front
        assertEquals("?a=1&b&c=%20&example=$name&number=2", exampleSearch("?a=1&example=old&b&number=9&c=%20", ExampleUrl(name, number("2"))))
        // removed
        assertEquals("", exampleSearch("?example=$name&number=12", null))
        assertEquals("?a=1", exampleSearch("?example=x&a=1&n=12", null))
        assertEquals("", exampleSearch("", null))
        assertEquals("?example=a%20b%2F%C3%A9", exampleSearch("", ExampleUrl("a b/é")))
    }

    @Test
    fun roundTrip() {
        for (u in listOf(ExampleUrl(name, number("1")), ExampleUrl("x&y=z", number("2")), ExampleUrl("100%"), ExampleUrl("ü+ä", mapOf("n" to "5")))) {
            assertEquals(u, parseExampleUrl(exampleSearch("?q=1", u)))
        }
    }

    @Test
    fun brokenEscapesStay() {
        assertEquals("%zz%4", decodeUrlComponent("%zz%4"))
        assertEquals("% 1", decodeUrlComponent("%+1"))
    }

    @Test
    fun everyExampleNameIsUnique() {
        // a link names one example: bundled names and family ids share one namespace
        val names = Examples.sets.map { it.name } + FAMILIES.map { it.id }
        assertEquals(names.size, names.toSet().size)
    }
}

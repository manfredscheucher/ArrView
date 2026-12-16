package org.bytefred.arrview.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.ExampleUrl
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.MinTrianglesFamily
import org.bytefred.arrview.core.NUMBER_PARAM
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Example links `?example=<name>&number=<k>`, `?example=<family id>&n=<n>` (spec 2026-12-08 "Example links"): the state and the page URL. */
@OptIn(ExperimentalTestApi::class)
class ExampleLinkTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    /** The address bar of the web build. */
    private class FakePage(var search: String) : PageQuery {
        override fun read() = search

        override fun replace(search: String) {
            this.search = search
        }
    }

    private fun number(k: String) = mapOf(NUMBER_PARAM to k)

    private val unknown = Examples.byName("n6-intersecting-circularizability-unknown")!!
    private val single = Examples.sets.first { it.size == 1 }

    @Test
    fun aFormerNameStillOpensItsExampleAndABlancNNotOfTheConstructionFallsBack() {
        val s = state()
        // Ringel's arrangement was "n9-great-nonr-pappus" until 2026-12-13
        assertTrue(s.openExampleUrl(ExampleUrl("n9-great-nonr-pappus")))
        assertEquals("n9-great-nonr-ringel", s.name)
        assertEquals(ExampleUrl("n9-great-nonr-ringel"), s.exampleUrl)
        // Blanc has n = 4, 6, 10, 16, 18, 22, 24, 28, 30, 34, 42: 12 is in the range but not one of them
        assertTrue(s.openExampleUrl(ExampleUrl("blanc", mapOf("n" to "12"))))
        assertEquals("n10-great-blanc", s.name)
        assertTrue(s.openExampleUrl(ExampleUrl("blanc", mapOf("n" to "16"))))
        assertEquals("n16-great-blanc", s.name)
    }

    @Test
    fun theUrlShowsTheLoadedExampleWhileItIsUnedited() {
        val s = state()
        // the start example leaves the URL clean
        assertNull(s.exampleUrl)
        s.loadExample(unknown, 11)
        assertEquals(ExampleUrl(unknown.name, number("12")), s.exampleUrl)
        s.showSet(12)
        assertEquals(ExampleUrl(unknown.name, number("13")), s.exampleUrl)
        // a single arrangement has no i; a family is named by its arrangement name
        s.loadExample(single, 0)
        assertEquals(ExampleUrl(single.name), s.exampleUrl)
        s.loadFamily(MinTrianglesFamily, 9)
        assertEquals(ExampleUrl(MinTrianglesFamily.id, mapOf("n" to "9")), s.exampleUrl)
        // the model and the outer face do not change the arrangement
        s.loadExample(unknown, 0)
        s.changeModel(DrawModel.MODEL1)
        assertEquals(ExampleUrl(unknown.name, number("1")), s.exampleUrl)
        s.changeModel(DrawModel.MODEL2)
        // an edit does: no link; undone, the example again
        s.flipSomeTriangle()
        assertNull(s.exampleUrl)
        s.undo()
        assertEquals(ExampleUrl(unknown.name, number("1")), s.exampleUrl)
        // an edited member has none, the others keep theirs
        s.flipSomeTriangle()
        s.showSet(1)
        assertEquals(ExampleUrl(unknown.name, number("2")), s.exampleUrl)
        s.showSet(0)
        assertNull(s.exampleUrl)
        // a file or an import is no example
        s.loadExample(single, 0)
        s.open("x.enc", single.text(0).encodeToByteArray())
        assertNull(s.exampleUrl)
        s.undo()
        assertEquals(ExampleUrl(single.name), s.exampleUrl)
        s.loadImport(s.parseImport(single.text(0))!!)
        assertNull(s.exampleUrl)
    }

    @Test
    fun aLinkOpensTheExampleAndTheUrlFollows() = runComposeUiTest {
        val s = state()
        val page = FakePage("?x=1&example=${unknown.name}&number=12")
        setContent { App(s, page = page) }
        waitForIdle()
        assertEquals(unknown.name, s.name)
        assertEquals(11, s.setIndex)
        assertEquals(unknown.arrangement(11), s.arrangement)
        // the start is not undoable: the link replaces the start example
        assertFalse(s.canUndo)
        onNodeWithTag("big-dialog").assertDoesNotExist()
        assertEquals("?x=1&example=${unknown.name}&number=12", page.search)
        // < > steps write the member
        s.showSet(12)
        waitForIdle()
        assertEquals("?x=1&example=${unknown.name}&number=13", page.search)
        // an edit removes the link, the other parameter stays
        s.flipSomeTriangle()
        waitForIdle()
        assertEquals("?x=1", page.search)
    }

    @Test
    fun anUnknownNameOpensTheExamplesDialogWithANotice() = runComposeUiTest {
        val page = FakePage("?example=no-such-example")
        val s = state()
        setContent { App(s, page = page) }
        waitForIdle()
        onNodeWithTag("big-dialog").assertExists()
        // the notice is in the dialog (the status line is behind it) and goes with it
        onNodeWithTag("examples-notice").assertTextEquals("Example not found: no-such-example")
        // the start example stays, and the URL no longer names an example
        assertEquals(Examples.start.name, s.name)
        assertEquals("", page.search)
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertNull(s.examplesNotice)
    }

    @Test
    fun aMemberOutOfRangeOpensTheFirstWithANotice() {
        for (i in listOf("0", "80", "abc")) {
            val s = state()
            assertTrue(s.openExampleUrl(ExampleUrl(unknown.name, number(i))))
            assertEquals(0, s.setIndex)
            assertEquals(unknown.name, s.name)
            assertEquals("${unknown.name} has no number $i, showing number 1", s.status?.text)
        }
        // a single arrangement: number = 1 is fine
        val s = state()
        assertTrue(s.openExampleUrl(ExampleUrl(single.name, number("1"))))
        assertNull(s.status)
        val x = state()
        assertFalse(x.openExampleUrl(ExampleUrl("x")))
        assertEquals("Example not found: x", x.examplesNotice)
    }

    @Test
    fun aFamilyLinkOpensItsN() {
        val f = MinTrianglesFamily
        val s = state()
        assertTrue(s.openExampleUrl(ExampleUrl(f.id, mapOf("n" to "9"))))
        assertEquals(f.arrangementName(9), s.name)
        assertEquals(f.generate(9), s.arrangement)
        assertNull(s.status)
        // no n: the default n, no notice
        val d = state()
        assertTrue(d.openExampleUrl(ExampleUrl(f.id)))
        assertEquals(f.arrangementName(defaultN(f)), d.name)
        assertNull(d.status)
        for (n in listOf("5", "43", "x")) {
            val b = state()
            assertTrue(b.openExampleUrl(ExampleUrl(f.id, mapOf("n" to n))))
            assertEquals(f.arrangementName(defaultN(f)), b.name)
            assertEquals("${f.id}: no n = $n, showing n = ${defaultN(f)}", b.status?.text)
        }
        // an arrangement name of a family is no link
        assertFalse(state().openExampleUrl(ExampleUrl(f.arrangementName(9))))
    }

    @Test
    fun theStartExampleLeavesTheUrlAsItIs() = runComposeUiTest {
        val page = FakePage("?x=1")
        val s = state()
        setContent { App(s, page = page) }
        waitForIdle()
        assertEquals(Examples.start.name, s.name)
        assertEquals("?x=1", page.search)
    }
}

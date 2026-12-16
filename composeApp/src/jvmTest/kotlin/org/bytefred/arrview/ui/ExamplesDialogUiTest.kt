package org.bytefred.arrview.ui

import kotlin.time.Duration.Companion.minutes
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.arrview.core.BlancFamily
import org.bytefred.arrview.core.ExampleGroup
import org.bytefred.arrview.core.ExampleSupergroup
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.FAMILIES
import org.bytefred.arrview.core.FurediPalastiFamily
import org.bytefred.arrview.core.MinTrianglesFamily
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Examples dialog driven by clicks: the tree, every set, the info with its literature, Cancel; the family n in the toolbar. */
@OptIn(ExperimentalTestApi::class)
class ExamplesDialogUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.openExamples() {
        onNodeWithTag("menu-Arrangement").performClick()
        // a title click right after a menu dismissal (MENU_CLICK_GUARD) is ignored: once more after it
        if (onAllNodesWithText("Examples…").fetchSemanticsNodes().isEmpty()) {
            Thread.sleep(MENU_CLICK_GUARD.inWholeMilliseconds + 100)
            onNodeWithTag("menu-Arrangement").performClick()
        }
        onNodeWithText("Examples…").performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.click(text: String) = onNodeWithText(text).performScrollTo().performClick()

    /** Whether the tree shows [sg] (the group of a supergroup of one is on top, without it). */
    private fun shown(sg: ExampleSupergroup) = Examples.groupsIn(sg).size > 1

    /** Whether the tree shows [group] as a node (a group of one set is that set). */
    private fun shown(group: ExampleGroup) = group.showHeader || Examples.inGroup(group).size + group.families.size > 1

    /** Opens the supergroup of [group] and then [group] where the tree has them (collapsed before). */
    private fun ComposeUiTest.openGroup(group: ExampleGroup) {
        if (shown(group.supergroup)) click(group.supergroup.title)
        if (shown(group)) click(group.title)
    }

    @Test
    // loads all sets (16 s on an idle machine); the default 1 min limit is too tight under load
    fun aMemberOfEverySetLoadsByClicks() = runComposeUiTest(testTimeout = 5.minutes) {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        for (group in Examples.groups) {
            val sets = Examples.inGroup(group)
            val groups = Examples.groupsIn(group.supergroup)
            for ((k, set) in sets.withIndex()) {
                openExamples()
                // supergroups and groups stay expanded between openings
                if (shown(group.supergroup) && group == groups.first() && k == 0) click(group.supergroup.title)
                if (k == 0 && shown(group)) click(group.title)
                click(leafLabel(set))
                onNodeWithText(leafLabel(set)).assertIsSelected()
                // no line in front: what it is and its literature behind the "i" of the selected leaf
                val info = listOf(set.description, "Literature:") + set.links.map { it.citation }
                for (t in info) onNodeWithText(t).assertDoesNotExist()
                onNodeWithTag("info-set").performScrollTo().performClick()
                for (t in info) onNodeWithText(t, useUnmergedTree = true).assertExists()
                // nothing else: no data source, no website, no member chooser
                onNodeWithText("Data:", substring = true).assertDoesNotExist()
                onNodeWithText("Found in:", substring = true).assertDoesNotExist()
                onNodeWithTag("example-index").assertDoesNotExist()
                onNodeWithText("Load").performClick()
                waitForIdle()
                // the whole set, at its first member
                assertEquals(set.name, s.name)
                assertEquals(set.size, s.arrangementSet.size)
                assertEquals(0, s.setIndex)
                assertEquals(set.arrangement(0), s.arrangement)
                assertFalse(s.unsavedChanges, set.name)
                onNodeWithTag("big-dialog").assertDoesNotExist()
            }
            // the labels repeat between groups ("n = 3"): fold the group (and its supergroup) when done
            if (shown(group) || shown(group.supergroup) && group == groups.last()) {
                openExamples()
                if (shown(group)) click(group.title)
                if (shown(group.supergroup) && group == groups.last()) click(group.supergroup.title)
                onNodeWithText("Cancel").performClick()
            }
        }
        // every load is one undo step
        assertTrue(s.canUndo)
    }

    @Test
    fun aListLoadsAtItsFirstMemberAndTheToolbarStepsThroughIt() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        val set = Examples.byName("n5-intersecting-all")!!
        val group = Examples.group("intersecting").title
        openExamples()
        openGroup(Examples.group("intersecting"))
        click(leafLabel(set))
        // no member chooser in the dialog
        onNodeWithTag("example-index").assertDoesNotExist()
        onNodeWithText(" of ${set.size}").assertDoesNotExist()
        // a click on an open group collapses it and clears the selection
        click(group)
        onNodeWithText(leafLabel(set)).assertDoesNotExist()
        click(group)
        onNodeWithText(leafLabel(set)).assertIsNotSelected()
        click(leafLabel(set))
        onNodeWithText("Load").performClick()
        waitForIdle()
        assertEquals(0, s.setIndex)
        onNodeWithTag("set-position").assertTextEquals("1 / ${set.size}")
        onNodeWithTag("set-next").performClick()
        waitForIdle()
        assertEquals(1, s.setIndex)
        assertEquals(set.arrangement(1), s.arrangement)
        assertEquals("Intersecting · set 2/${set.size}${STATUS_SEPARATOR}n = 5", onNodeWithTag("toolbar-status").text())
    }

    /** Lets a stepped or typed toolbar n stand long enough to load. */
    private fun ComposeUiTest.settleN() {
        mainClock.advanceTimeBy(1000)
        waitForIdle()
    }

    @Test
    fun theToolbarStepsTheLoadedFamilysN() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        // no family loaded: no n in the toolbar
        onNodeWithTag("toolbar-family-n").assertDoesNotExist()
        openExamples()
        click(FAMILIES_KEY)
        click(BlancFamily.name)
        onNodeWithText("Load").performClick()
        waitForIdle()
        assertEquals("10", onNodeWithTag("toolbar-family-n").text())
        assertEquals("Blanc${STATUS_SEPARATOR}n = 10", onNodeWithTag("toolbar-status").text())
        // + jumps to the next n of the construction and loads it, as Load would (link and undo too)
        onNodeWithTag("toolbar-family-n-plus").performClick()
        settleN()
        assertEquals(BlancFamily.arrangementName(16), s.name)
        assertEquals(BlancFamily.generate(16), s.arrangement)
        assertEquals("16", onNodeWithTag("toolbar-family-n").text())
        assertEquals(mapOf("n" to "16"), s.exampleUrl?.params)
        assertEquals("Blanc${STATUS_SEPARATOR}n = 16", onNodeWithTag("toolbar-status").text())
        s.undo()
        waitForIdle()
        assertEquals(BlancFamily.generate(10), s.arrangement)
        assertEquals("10", onNodeWithTag("toolbar-family-n").text())
        // typed: a valid n loads, an invalid one waits (red border) and changes nothing
        onNodeWithTag("toolbar-family-n").performTextReplacement("12")
        settleN()
        assertEquals(BlancFamily.generate(10), s.arrangement)
        onNodeWithTag("toolbar-family-n").performTextReplacement("18")
        settleN()
        assertEquals(BlancFamily.generate(18), s.arrangement)
        // typing "35" loads 35 only, not 3 on the way (the n waits a moment), and the field keeps its focus
        s.loadFamily(FurediPalastiFamily, 17)
        waitForIdle()
        mainClock.autoAdvance = false
        val field = onNodeWithTag("toolbar-family-n")
        field.performTextReplacement("3")
        mainClock.advanceTimeBy(100)
        field.performTextReplacement("35")
        mainClock.advanceTimeBy(1000)
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(FurediPalastiFamily.generate(35), s.arrangement)
        field.assertIsFocused()
        s.undo()
        waitForIdle()
        assertEquals(FurediPalastiFamily.generate(17), s.arrangement)
        // the smallest n: no − ; a family of every n steps by 1
        s.loadFamily(MinTrianglesFamily, MinTrianglesFamily.minN)
        waitForIdle()
        onNodeWithTag("toolbar-family-n-minus").assertIsNotEnabled()
        onNodeWithTag("toolbar-family-n-plus").performClick()
        settleN()
        assertEquals(MinTrianglesFamily.generate(MinTrianglesFamily.minN + 1), s.arrangement)
        // a bundled example: gone again
        s.loadExample(Examples.byName("n5-intersecting-all")!!, 0)
        waitForIdle()
        onNodeWithTag("toolbar-family-n").assertDoesNotExist()
    }

    @Test
    fun theTreeShowsGroupsByNameWithoutDescriptionsOrLinks() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        openExamples()
        // on top: Families, then Database (its class groups inside, as PoCoView's), the other supergroups
        val database = Examples.supergroup("database")
        assertTrue(onNodeWithText(FAMILIES_KEY).getBoundsInRoot().top < onNodeWithText(database.title).getBoundsInRoot().top)
        assertTrue(shown(database))
        for (sg in Examples.supergroups.filter(::shown)) {
            onNodeWithText(sg.title).assertExists()
            for (g in Examples.groupsIn(sg)) onNodeWithText(g.title).assertDoesNotExist()
        }
        // no descriptions and no external links anywhere in the tree
        val descriptions = (Examples.supergroups.mapNotNull { it.description } + Examples.groups.mapNotNull { it.description }).toSet()
        val links = Examples.sets.flatMap { it.links }.map { it.title }.toSet()
        for (sg in Examples.supergroups.filter(::shown)) click(sg.title)
        for (g in Examples.groups.filter(::shown)) {
            click(g.title)
            // labels repeat between groups ("n = 3")
            for (set in Examples.inGroup(g)) assertTrue(onAllNodesWithText(leafLabel(set)).fetchSemanticsNodes().isNotEmpty(), set.name)
        }
        for (text in descriptions + links) onAllNodesWithText(text).assertCountEquals(0)
        // what a group is: behind its "i", inline
        val g = Examples.group("intersecting")
        onNodeWithTag("info-node-${treeKey(g)}").performScrollTo().performClick()
        onNodeWithText(g.description!!).assertExists()
        // a group of one set is that set: the Ringel one directly under Non-circularizable; no property tags
        assertFalse(shown(Examples.group("nonr-9-great")))
        onNodeWithText(Examples.group("nonr-9-great").title).assertDoesNotExist()
        click("n = 9, Ringel")
        onNodeWithTag("tags-n = 9, Ringel", useUnmergedTree = true).assertDoesNotExist()
        // its literature behind the "i"
        val ringel = Examples.byName("n9-great-nonr-ringel")!!
        onNodeWithText(ringel.links.last().citation).assertDoesNotExist()
        onNodeWithTag("info-set").performScrollTo().performClick()
        onNodeWithText("Ringel 1956, Teilungen der Ebene durch Geraden oder topologische Geraden", useUnmergedTree = true).assertExists()
        // Misc is a node even with one set (Koester's)
        assertTrue(shown(Examples.group("misc")))
        // the papers' names with sub- and superscripts: N_{5}^{1} reads N51 as plain text
        val nonr = Examples.byName("n5-intersecting-nonr-1")!!
        assertEquals("N51", leafLabel(nonr))
        click(leafLabel(nonr))
        onNodeWithText(nonr.description).assertDoesNotExist()
        onNodeWithTag("info-set").performScrollTo().performClick()
        onNodeWithText(nonr.description, useUnmergedTree = true).assertExists()
        onNodeWithText("Felsner, Scheucher 2017, Arrangements of pseudocircles: on circularizability", useUnmergedTree = true).assertExists()
    }

    @Test
    fun expandSelectCollapseAndLoadInTheTree() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        val load = onNodeWithText("Load")
        openExamples()
        load.assertIsNotEnabled()
        val supergroup = Examples.supergroup("combinatorial")
        val group = Examples.group("max-digons")
        val set = Examples.inGroup(group).first()
        // expand the supergroup, then the group, select a set
        click(supergroup.title)
        click(group.title)
        click(leafLabel(set))
        onNodeWithText(leafLabel(set)).assertIsSelected()
        load.assertIsEnabled()
        // collapsing another group or supergroup keeps the selection
        click(Examples.supergroup("database").title)
        click(Examples.supergroup("database").title)
        click(Examples.supergroup("non-circularizable").title)
        click(Examples.supergroup("non-circularizable").title)
        load.assertIsEnabled()
        // collapsing the supergroup that holds it clears it; the group stays open inside
        click(supergroup.title)
        onNodeWithText(group.title).assertDoesNotExist()
        load.assertIsNotEnabled()
        assertNull(s.examples.selected)
        click(supergroup.title)
        onNodeWithText(leafLabel(set)).assertIsNotSelected()
        // select again, collapse the group: cleared too
        click(leafLabel(set))
        load.assertIsEnabled()
        click(group.title)
        load.assertIsNotEnabled()
        // select once more and load: the whole set
        click(group.title)
        click(leafLabel(set))
        load.performClick()
        waitForIdle()
        assertEquals(set.name, s.name)
        assertEquals(set.size, s.arrangementSet.size)
        assertEquals(set.arrangement(0), s.arrangement)
        onNodeWithTag("big-dialog").assertDoesNotExist()
        // reopened: the tree and the selection as left
        openExamples()
        onNodeWithText(leafLabel(set)).assertIsSelected()
    }

    @Test
    fun aColoredExampleLoadsWithItsColors() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        openExamples()
        openGroup(Examples.group("triangle-saturated"))
        click("n = 6, no. 2")
        onNodeWithText("Load").performClick()
        waitForIdle()
        val set = Examples.byName("n6-digonfree-triangle-saturated-2")!!
        assertEquals(set.name, s.name)
        assertEquals(set.colors(0), s.crossingColors)
        assertEquals(60, s.crossingColors!!.size)
        // an edit drops them, undo brings them back
        s.flipTriangle(s.arrangement.faces.indexOfFirst { it.size == 3 })
        assertEquals(null, s.crossingColors)
        s.undo()
        assertEquals(set.colors(0), s.crossingColors)
        // an uncolored example has none
        s.loadSet("x", ArrangementSet(1, Examples.start.set::colors) { Examples.start.arrangement() })
        assertEquals(null, s.crossingColors)
    }

    @Test
    fun collapsingTheSelectionsGroupDisablesLoad() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.EXAMPLES) }
        val group = Examples.group("max-digons")
        val other = Examples.group("nonr-5")
        val load = onNodeWithText("Load")
        load.assertIsNotEnabled()
        openGroup(group)
        click(leafLabel(Examples.inGroup(group).first()))
        load.assertIsEnabled()
        // collapsing another group (in another supergroup) keeps the selection
        openGroup(other)
        click(other.title)
        load.assertIsEnabled()
        click(group.title)
        load.assertIsNotEnabled()
        assertNull(s.examples.selected)
    }

    @Test
    fun everyFamilyLoadsByClicksForItsSmallestAndLargestN() = runComposeUiTest(testTimeout = 2.minutes) {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        for ((k, f) in FAMILIES.withIndex()) for (n in listOf(f.minN, f.maxN)) {
            openExamples()
            // the families node stays open between openings
            if (k == 0 && n == f.minN) click(FAMILIES_KEY)
            click(f.name)
            onNodeWithText(f.name).assertIsSelected()
            if (n == f.minN) {
                // what it is and its sources behind the "i"
                val sources = listOf(f.description, "Literature:") + f.references.map { it.citation }
                for (t in sources) onNodeWithText(t).assertDoesNotExist()
                onNodeWithTag("info-family").performClick()
                for (t in sources) onNodeWithText(t, useUnmergedTree = true).assertExists()
                onNodeWithTag("info-family").performClick()
            }
            val field = onNodeWithTag("family-n").performScrollTo()
            // out of range: no Load
            for (bad in listOf("${f.minN - 1}", "${f.maxN + 1}", "abc", "")) {
                field.performTextReplacement(bad)
                onNodeWithText("Load").assertIsNotEnabled()
            }
            // in range, but not an n of the construction
            (f.minN..f.maxN).firstOrNull { !f.accepts(it) }?.let { gap ->
                field.performTextReplacement("$gap")
                onNodeWithText("Load").assertIsNotEnabled()
            }
            field.performTextReplacement("$n")
            onNodeWithText("Load").assertIsEnabled().performClick()
            waitForIdle()
            onNodeWithTag("big-dialog").assertDoesNotExist()
            assertEquals(f.arrangementName(n), s.name)
            assertEquals(f.generate(n), s.arrangement)
        }
    }

    @Test
    fun aFamilyKeepsItsNAndCollapsingFamiliesClearsIt() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.EXAMPLES) }
        val f = MinTrianglesFamily
        val load = onNodeWithText("Load")
        click(FAMILIES_KEY)
        click(f.name)
        // − and + step n within the range
        onNodeWithTag("family-n-minus").performScrollTo().performClick()
        onNodeWithTag("family-n-plus").performScrollTo().performClick()
        onNodeWithTag("family-n-plus").performScrollTo().performClick()
        assertEquals(13, s.examples.nOf(f))
        load.assertIsEnabled()
        // selecting a set deselects the family
        val group = Examples.group("triangle-saturated")
        openGroup(group)
        click(leafLabel(Examples.inGroup(group).first()))
        onNodeWithText(f.name).assertIsNotSelected()
        click(f.name)
        onNodeWithText(leafLabel(Examples.inGroup(group).first())).assertIsNotSelected()
        // collapsing the families node clears the selection
        click(FAMILIES_KEY)
        load.assertIsNotEnabled()
        assertNull(s.examples.selected)
        click(FAMILIES_KEY)
        click(f.name)
        assertEquals("13", onNodeWithTag("family-n").text())
        load.performClick()
        waitForIdle()
        assertEquals("n13-digonfree-min-triangles", s.name)
        assertEquals(18, s.arrangement.triangleCount)
        assertEquals(0, s.arrangement.digonCount)
    }

    @Test
    fun theTriangleFamiliesAreInTheirGroupsToo() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.EXAMPLES) }
        val max = Examples.group("max-triangles")
        openGroup(max)
        // the families first, then the sets; Simmons' 16 among them
        val top = { t: String -> onNodeWithText(t).performScrollTo().getBoundsInRoot().top }
        assertTrue(top("Füredi–Palásti") < top("Blanc"))
        assertTrue(top("Blanc") < top(leafLabel(Examples.inGroup(max).first())))
        onNodeWithText("n = 16, Simmons").assertExists()
        click("Blanc")
        onNodeWithText("Blanc").assertIsSelected()
        // Blanc's n jump: − and + go to the next n of the construction
        assertEquals(10, s.examples.nOf(BlancFamily))
        onNodeWithTag("family-n-plus").performScrollTo().performClick()
        assertEquals(16, s.examples.nOf(BlancFamily))
        onNodeWithText("Load").performClick()
        waitForIdle()
        assertEquals("n16-great-blanc", s.name)
        assertEquals(160, s.arrangement.triangleCount)
        // min triangles holds its family, and triangle-saturated sits between min and max
        openExamples()
        // the tree as left: Combinatorial properties still open
        val min = Examples.group("min-triangles")
        click(min.title)
        onNodeWithText(MinTrianglesFamily.name).assertExists()
        val sat = Examples.group("triangle-saturated")
        // without scrolling in between, unclipped (a scroll moves what was measured before)
        val at = { t: String -> onNodeWithText(t).fetchSemanticsNode().positionInRoot.y }
        assertTrue(at(min.title) < at(sat.title) && at(sat.title) < at(max.title))
    }

    @Test
    fun cancelKeepsTheArrangement() = runComposeUiTest {
        val s = state()
        val start = s.arrangement
        setContent { App(s, initialDialog = DialogKind.NONE) }
        openExamples()
        openGroup(Examples.group("connected"))
        click("n = 3 (3)")
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        onNodeWithTag("big-dialog").assertDoesNotExist()
        assertEquals(start, s.arrangement)
        assertFalse(s.canUndo)
        // the selection is kept for the next opening
        openExamples()
        onNodeWithText("n = 3 (3)").assertIsSelected()
    }

    @Test
    fun setDetailsShowWhatItIsThenItsLiterature() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        openExamples()
        openGroup(Examples.group("nonr-6-intersecting"))
        val set = Examples.byName("n6-intersecting-nonr-edelsbrunner-ramos")!!
        click(leafLabel(set))
        // behind the "i": the description, then "Literature:" and one line per paper, "Authors year, Title"
        onNodeWithText("Literature:").assertDoesNotExist()
        onNodeWithTag("info-set").performClick()
        fun top(text: String) = onNodeWithText(text, useUnmergedTree = true).getBoundsInRoot().top
        val order = listOf(
            set.description, "Literature:",
            "Felsner, Scheucher 2017, Arrangements of pseudocircles: on circularizability",
            "Edelsbrunner, Ramos 1997, Inclusion-exclusion complexes for pseudodisk collections",
        ).map(::top)
        assertEquals(order.sorted(), order)
        assertEquals(order.size, order.toSet().size)
    }
}

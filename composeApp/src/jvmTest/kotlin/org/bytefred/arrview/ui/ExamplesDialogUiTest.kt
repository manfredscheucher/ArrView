package org.bytefred.arrview.ui

import kotlin.time.Duration.Companion.minutes
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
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
import org.bytefred.arrview.core.ExampleGroup
import org.bytefred.arrview.core.ExampleSupergroup
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.FAMILIES
import org.bytefred.arrview.core.MinTrianglesFamily
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Examples dialog driven by clicks: the tree, a member of every set, the member chooser, Cancel. */
@OptIn(ExperimentalTestApi::class)
class ExamplesDialogUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.openExamples() {
        onNodeWithTag("menu-Arrangement").performClick()
        // a title click right after a menu dismissal (MENU_CLICK_GUARD) is ignored: once more after it
        if (onAllNodesWithText("Examples...").fetchSemanticsNodes().isEmpty()) {
            Thread.sleep(MENU_CLICK_GUARD.inWholeMilliseconds + 100)
            onNodeWithTag("menu-Arrangement").performClick()
        }
        onNodeWithText("Examples...").performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.click(text: String) = onNodeWithText(text).performScrollTo().performClick()

    /** Whether the tree shows [sg] (the database's groups are on top, without it). */
    private fun shown(sg: ExampleSupergroup) = sg.id != "database"

    /** Whether the tree shows [group] as a node (a group of one set is that set). */
    private fun shown(group: ExampleGroup) = Examples.inGroup(group).size > 1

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
            for ((k, set) in sets.withIndex()) {
                openExamples()
                // supergroups and groups stay expanded between openings
                if (shown(group.supergroup) && group == Examples.groupsIn(group.supergroup).first() && k == 0) click(group.supergroup.title)
                if (k == 0 && shown(group)) click(group.title)
                click(leafLabel(set))
                onNodeWithText(leafLabel(set)).assertIsSelected()
                // what it is: behind the "i"
                onNodeWithText(set.description).assertDoesNotExist()
                onNodeWithTag("info-set").performScrollTo().performClick()
                onNodeWithText(set.description).assertExists()
                val index = if (set.size == 1) {
                    // a single arrangement: only the note, no number selection
                    onNodeWithText("n = ${set.n}, 1 arrangement").assertExists()
                    onNodeWithTag("example-index").assertDoesNotExist()
                    0
                } else {
                    onNodeWithText("n = ${set.n}, ${set.size} arrangements").assertExists()
                    onNodeWithText("of ${set.size}").assertExists()
                    val field = onNodeWithTag("example-index").performScrollTo()
                    // out of range: a hint and no Load
                    field.performTextReplacement("${set.size + 1}")
                    onNodeWithText("1 to ${set.size}").assertExists()
                    onNodeWithText("Load").assertIsNotEnabled()
                    // the first member: no previous one
                    field.performTextReplacement("1")
                    onNodeWithText("\u2212").assertIsNotEnabled()
                    onNodeWithText("Load").assertIsEnabled()
                    // the last member: no next one; < goes one back
                    field.performTextReplacement("${set.size}")
                    onNodeWithText("+").assertIsNotEnabled()
                    onNodeWithText("\u2212").performClick()
                    waitForIdle()
                    assertEquals("${set.size - 1}", field.text())
                    set.size - 2
                }
                onNodeWithText("Load").performClick()
                waitForIdle()
                // the whole set, at the chosen member
                assertEquals(set.name, s.name)
                assertEquals(set.size, s.arrangementSet.size)
                assertEquals(index, s.setIndex)
                assertEquals(set.arrangement(index), s.arrangement)
                assertFalse(s.unsavedChanges, set.name)
                onNodeWithTag("big-dialog").assertDoesNotExist()
            }
        }
        // every load is one undo step
        assertTrue(s.canUndo)
    }

    @Test
    fun theMemberFieldTakesOnlyNumbersAndEachSetKeepsItsOwn() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        val set = Examples.byName("n5-intersecting-all")!!
        val group = Examples.group("intersecting").title
        openExamples()
        openGroup(Examples.group("intersecting"))
        click(leafLabel(set))
        val field = onNodeWithTag("example-index")
        for (bad in listOf("0", "-3", "abc", "")) {
            field.performTextReplacement(bad)
            onNodeWithText("1 to ${set.size}").assertExists()
            onNodeWithText("Load").assertIsNotEnabled()
        }
        field.performTextReplacement("19")
        // another leaf and back: the number of each set is kept
        click(leafLabel(Examples.byName("n4-intersecting-all")!!))
        assertEquals("1", onNodeWithTag("example-index").text())
        click(leafLabel(set))
        assertEquals("19", onNodeWithTag("example-index").text())
        // a click on an open group collapses it and clears the selection
        click(group)
        onNodeWithText(leafLabel(set)).assertDoesNotExist()
        click(group)
        onNodeWithText(leafLabel(set)).assertIsNotSelected()
    }

    @Test
    fun theTreeShowsGroupsByNameWithoutDescriptionsOrLinks() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        openExamples()
        // on top: the database's groups (no "Database" level), the other supergroups, Families
        assertFalse(shown(Examples.supergroup("database")))
        onNodeWithText(Examples.supergroup("database").title).assertDoesNotExist()
        for (g in Examples.groupsIn(Examples.supergroup("database"))) onNodeWithText(g.title).assertExists()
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
            for (set in Examples.inGroup(g)) onNodeWithText(leafLabel(set)).assertExists()
        }
        for (text in descriptions + links) onAllNodesWithText(text).assertCountEquals(0)
        // what a group is: behind its "i", inline
        val g = Examples.group("intersecting")
        onNodeWithTag("info-node-${treeKey(g)}").performScrollTo().performClick()
        onNodeWithText(g.description!!).assertExists()
        onNodeWithText("Most of the data is from the pseudocircles website").assertDoesNotExist()
        // a group of one set is that set: the Pappus one directly under Non-circularizable
        assertFalse(shown(Examples.group("nonr-9-great")))
        onNodeWithText(Examples.group("nonr-9-great").title).assertDoesNotExist()
        click("n = 9, great, non-Pappus")
        // where it is from: behind the "i"
        onNodeWithText("Data: computations/results/n9_nonr_pappus.enc").assertDoesNotExist()
        onNodeWithTag("info-set").performScrollTo().performClick()
        onNodeWithText("Data: computations/results/n9_nonr_pappus.enc").assertExists()
        // a single arrangement: "1 arrangement", no number selection, where its data is from
        val nonr = Examples.byName("n5-intersecting-nonr-1")!!
        click(nonr.label)
        onNodeWithText("n = 5, 1 arrangement").assertExists()
        onNodeWithTag("example-index").assertDoesNotExist()
        onNodeWithTag("info-set").performScrollTo().performClick()
        onNodeWithText(nonr.description).assertExists()
        onNodeWithText("Data: website/arrangements/nomorecircles/connected/n5_nonr_number1_intersecting.mod2s6").assertExists()
        for (link in nonr.links) onAllNodesWithText(link.title).assertCountEquals(1)
        // a list: the count in the label, the chooser
        click("Intersecting, n = 4 (8)")
        onNodeWithText("n = 4, 8 arrangements").assertExists()
        onNodeWithTag("example-index").assertExists()
        click("Connected digon-free, n = 5 (30)")
        onNodeWithText("n = 5, 30 arrangements").assertExists()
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
        click(Examples.group("great").title)
        click(Examples.group("great").title)
        click(Examples.supergroup("constructions").title)
        click(Examples.supergroup("constructions").title)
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
        openGroup(Examples.group("colorings"))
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
        val group = Examples.group("furedi-palasti")
        val other = Examples.group("min-triangles")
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
            onNodeWithText(f.description).assertExists()
            if (k == 0 && n == f.minN) {
                for (link in f.references) onNodeWithText(link.title).assertDoesNotExist()
                onNodeWithTag("info-family").performClick()
                for (link in f.references) onNodeWithText(link.title).assertExists()
            }
            val field = onNodeWithTag("family-n").performScrollTo()
            // out of range: a hint and no Load
            for (bad in listOf("${f.minN - 1}", "${f.maxN + 1}", "-3", "abc", "")) {
                field.performTextReplacement(bad)
                onNodeWithText("${f.minN} to ${f.maxN}").assertExists()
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
        onNodeWithText("−").performScrollTo().performClick()
        onNodeWithText("+").performScrollTo().performClick()
        onNodeWithText("+").performScrollTo().performClick()
        assertEquals(13, s.examples.nOf(f))
        load.assertIsEnabled()
        // selecting a set deselects the family
        val group = Examples.group("colorings")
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
    fun cancelKeepsTheArrangement() = runComposeUiTest {
        val s = state()
        val start = s.arrangement
        setContent { App(s, initialDialog = DialogKind.NONE) }
        openExamples()
        openGroup(Examples.group("connected"))
        click("Connected, n = 3 (3)")
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        onNodeWithTag("big-dialog").assertDoesNotExist()
        assertEquals(start, s.arrangement)
        assertFalse(s.canUndo)
        // the selection is kept for the next opening
        openExamples()
        onNodeWithText("Connected, n = 3 (3)").assertIsSelected()
    }

    @Test
    fun setDetailsShowWhatItIsBeforeWhereItIsFrom() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        openExamples()
        openGroup(Examples.group("intersecting"))
        val set = Examples.byName("n4-intersecting-all")!!
        click(leafLabel(set))
        // n and count, the member chooser, then (behind the "i") the description, links and where the data is from
        for (link in set.links) onNodeWithText(link.title).assertDoesNotExist()
        onNodeWithTag("info-set").performClick()
        fun top(node: SemanticsNodeInteraction) = node.getBoundsInRoot().top
        val order = listOf(
            onNodeWithText("n = 4, 8 arrangements"),
            onNodeWithTag("example-index"),
            onNodeWithText(set.description),
            onNodeWithText("Data: ${set.source}"),
        ).map(::top)
        assertEquals(order.sorted(), order)
        assertEquals(order.size, order.toSet().size)
        for (link in set.links) onNodeWithText(link.title).assertExists()
    }
}

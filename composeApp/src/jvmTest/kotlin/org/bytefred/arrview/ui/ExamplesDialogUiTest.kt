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
import org.bytefred.arrview.core.BlancFamily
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
    private fun shown(group: ExampleGroup) = Examples.inGroup(group).size + group.families.size > 1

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
                // no line in front: what it is and where it is from behind the "i" of the selected leaf
                val data = set.source?.let { "Data: $it" } ?: "Typed in as intersection sequences"
                onNodeWithText(set.description).assertDoesNotExist()
                onNodeWithText(data).assertDoesNotExist()
                onNodeWithTag("info-set").performScrollTo().performClick()
                onNodeWithText(set.description).assertExists()
                onNodeWithText(data).assertExists()
                val index = if (set.size == 1) {
                    // a single arrangement: no number selection
                    onNodeWithTag("example-index").assertDoesNotExist()
                    0
                } else {
                    onNodeWithText(" of ${set.size}").assertExists()
                    val field = onNodeWithTag("example-index").performScrollTo()
                    // out of range: no Load (a longer number than the field takes is cut, so 0)
                    field.performTextReplacement("0")
                    onNodeWithText("Load").assertIsNotEnabled()
                    // the first member: no previous one
                    field.performTextReplacement("1")
                    onNodeWithTag("example-index-minus").assertIsNotEnabled()
                    onNodeWithText("Load").assertIsEnabled()
                    // the last member: no next one; − goes one back
                    field.performTextReplacement("${set.size}")
                    onNodeWithTag("example-index-plus").assertIsNotEnabled()
                    onNodeWithTag("example-index-minus").performClick()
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
    fun theMemberFieldTakesOnlyNumbersAndEachSetKeepsItsOwn() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        val set = Examples.byName("n5-intersecting-all")!!
        val group = Examples.group("intersecting").title
        openExamples()
        openGroup(Examples.group("intersecting"))
        click(leafLabel(set))
        val field = onNodeWithTag("example-index")
        for (bad in listOf("0", "abc", "")) {
            field.performTextReplacement(bad)
            onNodeWithText("Load").assertIsNotEnabled()
        }
        // only digits are taken
        field.performTextReplacement("-3x")
        assertEquals("3", field.text())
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
        // a group of one set is that set: the Ringel one directly under Non-circularizable, with its tags
        assertFalse(shown(Examples.group("nonr-9-great")))
        onNodeWithText(Examples.group("nonr-9-great").title).assertDoesNotExist()
        click("n = 9, Ringel")
        assertEquals("great · digon-free", onNodeWithTag("tags-n = 9, Ringel", useUnmergedTree = true).text())
        // where it is from: behind the "i"
        onNodeWithText("Data: computations/results/n9_nonr_pappus.enc").assertDoesNotExist()
        onNodeWithTag("info-set").performScrollTo().performClick()
        onNodeWithText("Data: computations/results/n9_nonr_pappus.enc").assertExists()
        // a single arrangement: no number selection, where its data is from behind the "i"
        click(Examples.group("nonr-6-digonfree").title)
        val nonr = Examples.byName("n5-intersecting-nonr-1")!!
        click(nonr.label)
        onNodeWithText(nonr.description).assertDoesNotExist()
        onNodeWithTag("example-index").assertDoesNotExist()
        onNodeWithTag("info-set").performScrollTo().performClick()
        onNodeWithText(nonr.description).assertExists()
        onNodeWithText("Data: website/arrangements/nomorecircles/connected/n5_nonr_number1_intersecting.mod2s6").assertExists()
        // papers as sources ("Found in: ..."), website pages by their titles
        for (link in nonr.links) onAllNodesWithText(link.title.replace("Paper: ", "Found in: ")).assertCountEquals(1)
        // within its group only what not all siblings share: "intersecting" for no. 1, nothing for the others
        assertEquals("intersecting", onNodeWithTag("tags-no. 1", useUnmergedTree = true).text())
        onNodeWithTag("tags-no. 2", useUnmergedTree = true).assertDoesNotExist()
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
                val sources = listOf(f.description) + f.references.map { it.title.replace("Paper: ", "Found in: ") }
                for (t in sources) onNodeWithText(t).assertDoesNotExist()
                onNodeWithTag("info-family").performClick()
                for (t in sources) onNodeWithText(t).assertExists()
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
        assertTrue(top(min.title) < top(sat.title) && top(sat.title) < top(max.title))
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
    fun setDetailsShowWhatItIsBeforeWhereItIsFrom() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        openExamples()
        openGroup(Examples.group("intersecting"))
        val set = Examples.byName("n4-intersecting-all")!!
        click(leafLabel(set))
        // behind the "i": the description, the links and where the data is from; then the member chooser
        for (link in set.links) onNodeWithText(link.title.replace("Paper: ", "Found in: ")).assertDoesNotExist()
        onNodeWithTag("info-set").performClick()
        fun top(node: SemanticsNodeInteraction) = node.getBoundsInRoot().top
        val order = listOf(
            onNodeWithText(set.description, useUnmergedTree = true),
            onNodeWithText("Data: ${set.source}", useUnmergedTree = true),
            onNodeWithTag("example-index"),
        ).map(::top)
        assertEquals(order.sorted(), order)
        assertEquals(order.size, order.toSet().size)
        for (link in set.links) onNodeWithText(link.title.replace("Paper: ", "Found in: ")).assertExists()
    }
}

package org.bytefred.arrview.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.Model1
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The welcome notice, Examples (a list loads at its first member), Import and "Save changes?" driven by clicks. */
@OptIn(ExperimentalTestApi::class)
class DialogsUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    @Test
    fun welcomeIsANoticeBarWithFeedbackAndSourceAndCanBeTurnedOff() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        // no modal dialog: the canvas is usable at once
        onNodeWithText("Welcome to ArrView").assertDoesNotExist()
        onNodeWithTag("welcome-bar").assertIsDisplayed()
        onNodeWithTag("welcome-text").assertTextEquals(WELCOME_TEXT + "Feedback welcome · Source")
        onNodeWithTag("welcome-dont-show").performClick()
        onNodeWithTag("welcome-bar").assertDoesNotExist()
        assertEquals("off", loadPref(WELCOME_PREF))
    }

    @Test
    fun loadAListAtItsFirstMember() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        onNodeWithTag("menu-Arrangement").performClick()
        onNodeWithText("Examples…").performClick()
        onNodeWithText("Load").assertIsNotEnabled()
        onNodeWithText("Database").performScrollTo().performClick()
        onNodeWithText("Intersecting").performScrollTo().performClick()
        onNodeWithText("n = 4 (8)").performScrollTo().performClick()
        // no member chooser: the toolbar steps through the list
        onNodeWithTag("example-index").assertDoesNotExist()
        onNodeWithText("Load").performClick()
        waitForIdle()
        val set = Examples.byName("n4-intersecting-all")!!
        assertEquals("n4-intersecting-all", s.name)
        assertEquals("Intersecting · set 1/8", s.title)
        assertEquals(set.arrangement(0), s.arrangement)
        // the notice bar (no dialog); Don't show again is remembered
        onNodeWithTag("notice-text").assertTextEquals(setsNotice(8))
        onNodeWithTag("notice-dont-show").performClick()
        waitForIdle()
        onNodeWithTag("notice-bar").assertDoesNotExist()
        runOnIdle { s.saveDisplayPrefs() }
        assertEquals("off", loadPref(SETS_NOTICE_PREF))
        // the dialog is as it was left
        onNodeWithTag("menu-Arrangement").performClick()
        onNodeWithText("Examples…").performClick()
        onNodeWithText("n = 4 (8)").assertIsSelected()
    }

    @Test
    fun loadAsksToSaveChanges() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        runOnIdle { s.flipSomeTriangle() }
        onNodeWithTag("menu-Arrangement").performClick()
        onNodeWithText("Examples…").performClick()
        onNodeWithText("Database").performScrollTo().performClick()
        onNodeWithText("Great pseudocircles").performScrollTo().performClick()
        onNodeWithText("n = 3").performScrollTo().performClick()
        onNodeWithText("Load").performClick()
        onNodeWithText("Save changes?").assertIsDisplayed()
        onNodeWithText("Save JSON").assertIsDisplayed()
        onNodeWithText("Save text").assertIsDisplayed()
        // Cancel (of "Save changes?", on top of the Examples dialog) keeps everything
        onAllNodesWithText("Cancel").onLast().performClick()
        waitForIdle()
        assertTrue(s.arrangementUnsaved)
        onNodeWithText("Load").performClick()
        onNodeWithText("Discard").performClick()
        waitForIdle()
        assertTrue(s.arrangement.isIsomorphicTo(Arrangement.krupp()))
        assertEquals("n3-great-all", s.name)
    }

    @Test
    fun importDetectsSparse6() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        onNodeWithTag("menu-Arrangement").performClick()
        onNodeWithText("Import…").performClick()
        onNodeWithTag("import-text").performTextReplacement(Model1.encode(Arrangement.krupp()))
        onNode(hasText("Import") and hasClickAction()).performClick()
        waitForIdle()
        assertTrue(s.arrangement.isIsomorphicTo(Arrangement.krupp()))
        assertEquals("imported", s.name)
    }

    @Test
    fun closingAsksToSaveChanges() = runComposeUiTest {
        val s = state()
        var closes by mutableIntStateOf(0)
        var closed = 0
        setContent { App(s, initialDialog = DialogKind.NONE, closeRequests = closes, onClose = { closed++ }) }
        runOnIdle { s.flipSomeTriangle() }
        closes++
        onNodeWithText("Save changes?").assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertEquals(0, closed)
        closes++
        onNodeWithText("Discard").performClick()
        waitForIdle()
        assertEquals(1, closed)
    }
}

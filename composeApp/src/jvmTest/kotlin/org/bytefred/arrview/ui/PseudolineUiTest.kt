package org.bytefred.arrview.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.Drawing
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.InsertionPicture
import org.bytefred.arrview.core.TextFormat
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The pseudoline view: from the circle menu of a great arrangement, its bar, Esc, a load ends it. */
@OptIn(ExperimentalTestApi::class)
class PseudolineUiTest {
    private val ringel = Examples.byName("n9-great-nonr-ringel")!!.arrangement(0)

    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.show(s: AppState, view: ViewTransform) {
        setContent { App(s, view, DialogKind.NONE) }
        runOnIdle {
            s.load("ringel", ringel)
            s.changeModel(DrawModel.MODEL2)
        }
        waitUntil(timeoutMillis = 10_000) { s.currentDrawing?.arrangement == ringel && view.fittedRequest == s.fitRequest }
    }

    private fun ViewTransform.onArc(d: Drawing, k: Int): Offset = toScreen(InsertionPicture.along(d.arcLines[k], 0.5))

    /** Right-clicks an arc of circle [c] (one the click takes as that arc). */
    private fun ComposeUiTest.rightClickCircle(s: AppState, view: ViewTransform, c: Int) {
        val d = s.currentDrawing!!
        val k = (0 until d.arrangement.size).first { k ->
            d.arrangement.circleOfCrossing(k) == c && canvasTarget(d, view.toWorld(view.onArc(d, k)), view.scale) == CanvasTarget.Arc(k)
        }
        onNodeWithTag("canvas").performMouseInput { rightClick(view.onArc(d, k)) }
        waitForIdle()
    }

    @Test
    fun theCircleMenuOpensThePseudolineViewAndBackGoesBack() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        rightClickCircle(s, view, 2)
        menuItem("View arrangement of pseudolines").assertIsEnabled().performClick()
        waitForIdle()
        runBlocking { s.awaitPseudolines() }
        waitForIdle()
        assertEquals(2, s.pseudolineCircle)
        val pic = assertNotNull(s.pseudolines)
        assertEquals(16, pic.view.boundarySize)
        onNodeWithText("Pseudolines: circle 3 at infinity").assertExists()
        onNodeWithTag("pseudoline-canvas").assertExists()
        onNodeWithTag("canvas").assertDoesNotExist()
        // the arrangement is unchanged and the view adds nothing to undo (only the load is there)
        assertEquals(ringel, s.arrangement)
        runOnIdle { s.undo() }
        waitForIdle()
        assertNull(s.pseudolineCircle)
        assertEquals(false, s.canUndo)
        runOnIdle { s.redo() }
        assertEquals(ringel, s.arrangement)
        runOnIdle { s.showPseudolines(2) }
        waitUntil(timeoutMillis = 10_000) { s.pseudolines != null }
        onNodeWithTag("pseudoline-close").performClick()
        waitForIdle()
        assertNull(s.pseudolineCircle)
        onNodeWithTag("canvas").assertExists()
    }

    @Test
    fun escapeAndALoadEndTheView() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        runOnIdle { s.showPseudolines(0) }
        waitUntil(timeoutMillis = 10_000) { s.pseudolines != null }
        onNodeWithTag("pseudoline-canvas").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertNull(s.pseudolineCircle)
        runOnIdle { s.showPseudolines(8) }
        waitUntil(timeoutMillis = 10_000) { s.pseudolines != null }
        runOnIdle { s.load("start", Examples.start.arrangement()) }
        waitForIdle()
        assertNull(s.pseudolineCircle)
        onNodeWithTag("canvas").assertExists()
    }

    @Test
    fun anAppliedEncodingEndsTheView() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        runOnIdle { s.showPseudolines(1) }
        waitUntil(timeoutMillis = 10_000) { s.pseudolines != null }
        runOnIdle {
            s.editDraft(TextFormat.SEQUENCES, Examples.start.arrangement().toString())
            s.applyDraft(TextFormat.SEQUENCES)
        }
        waitForIdle()
        assertEquals(Examples.start.arrangement(), s.arrangement)
        assertNull(s.pseudolineCircle)
        assertNull(s.pseudolines)
        onNodeWithTag("canvas").assertExists()
    }

    @Test
    fun notGreatTheEntryIsDisabledWithItsReason() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        setContent { App(s, view, DialogKind.NONE) }
        runOnIdle { s.changeModel(DrawModel.MODEL2) }
        waitUntil(timeoutMillis = 10_000) { s.currentDrawing != null && view.fittedRequest == s.fitRequest }
        rightClickCircle(s, view, 0)
        menuItem("View arrangement of pseudolines").assertIsNotEnabled()
        onNodeWithText("needs great pseudocircles").assertExists()
        // and directly: nothing happens
        runOnIdle { s.showPseudolines(0) }
        assertNull(s.pseudolineCircle)
    }
}

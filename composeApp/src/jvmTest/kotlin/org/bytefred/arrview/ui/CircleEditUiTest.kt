package org.bytefred.arrview.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.Drawing
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.InsertionMove
import org.bytefred.arrview.core.InsertionPicture
import org.bytefred.arrview.core.ThreeCircles
import org.bytefred.arrview.core.initialSlots
import org.bytefred.arrview.core.removeCircle
import org.bytefred.arrview.core.slotsAfterAdd
import org.bytefred.arrview.core.slotsAfterRemove
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Removing a circle and threading in a new one on the canvas, driven like a user: right-click (or
 * long press) on an arc for the circle menu, clicks on the highlighted candidates, the insert bar,
 * Backspace, Ctrl+Z and Esc in insert mode.
 */
@OptIn(ExperimentalTestApi::class)
class CircleEditUiTest {
    private val start = Examples.start.arrangement()

    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.show(s: AppState, view: ViewTransform, arr: Arrangement = start, gestures: MenuGestures = platformMenuGestures) {
        setContent { CompositionLocalProvider(LocalMenuGestures provides gestures) { App(s, view, DialogKind.NONE) } }
        runOnIdle {
            if (arr != s.arrangement) s.load("test", arr)
            s.changeModel(DrawModel.MODEL2)
        }
        awaitFitted(s, view)
    }

    private fun ComposeUiTest.awaitFitted(s: AppState, view: ViewTransform) =
        waitUntil(timeoutMillis = 10_000) { s.currentDrawing != null && view.fittedRequest == s.fitRequest }

    private fun ComposeUiTest.keys(block: KeyInjectionScope.() -> Unit) {
        onNodeWithTag("canvas").performKeyInput(block)
        waitForIdle()
    }

    /** The middle of arc [k] on the screen. */
    private fun ViewTransform.onArc(d: Drawing, k: Int): Offset = toScreen(InsertionPicture.along(d.arcLines[k], 0.5))

    /** An arc (of [circle] if given) whose middle a right-click takes as that arc. */
    private fun arcToClick(d: Drawing, view: ViewTransform, circle: Int? = null): Int =
        (0 until d.arrangement.size).first { k ->
            (circle == null || d.arrangement.circleOfCrossing(k) == circle) &&
                canvasTarget(d, view.toWorld(view.onArc(d, k)), view.scale) == CanvasTarget.Arc(k)
        }

    /** Right-clicks an arc of [circle] (any circle if null) and returns the arc. */
    private fun ComposeUiTest.rightClickArc(s: AppState, view: ViewTransform, circle: Int? = null): Int {
        val d = s.currentDrawing!!
        val k = arcToClick(d, view, circle)
        onNodeWithTag("canvas").performMouseInput { rightClick(view.onArc(d, k)) }
        waitForIdle()
        return k
    }

    /**
     * The canvas positions of the current candidates that a click picks as that move (the start
     * point for Close); checks that every candidate is highlighted.
     */
    private fun ComposeUiTest.clickable(s: AppState, view: ViewTransform): List<Pair<InsertionMove, Offset>> {
        val ins = s.insertion!!
        val pic = InsertionPicture(s.currentDrawing!!, ins, s.insertionAt)
        assertEquals(ins.candidates.count { it is InsertionMove.Cross }, pic.pieces.size, "every candidate crossing is highlighted")
        val radius = 12 / view.scale
        val result = pic.pieces.map { (move, line) -> move to InsertionPicture.along(line, 0.5) }
            .filter { (move, at) -> pic.moveAt(at, radius) == move }
            .map { (move, at) -> move to view.toScreen(at) }
            .toMutableList<Pair<InsertionMove, Offset>>()
        if (pic.canClose) result += InsertionMove.Close to view.toScreen(pic.start)
        return result
    }

    private fun ComposeUiTest.clickAt(at: Offset) {
        onNodeWithTag("canvas").performMouseInput { click(at) }
        waitForIdle()
    }

    @Test
    fun rightClickOnAnArcOpensTheCircleMenuAndInsideAFaceTheFaceMenu() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        val k = rightClickArc(s, view)
        val c = start.circleOfCrossing(k)
        onNodeWithText("Circle ${c + 1}").assertExists()
        menuItem("Insert pseudocircle here").assertIsEnabled()
        menuItem("Remove circle ${c + 1}").assertExists()
        menuItem("Flip triangle").assertDoesNotExist()
        onNodeWithTag("canvas").performMouseInput { rightClick(Offset(1f, 1f)) }
        waitForIdle()
        // inside a triangle: the face menu as before
        val t = s.bounded(3)
        onNodeWithTag("canvas").performMouseInput { rightClick(view.at(s.currentDrawing!!, t)) }
        waitForIdle()
        onNodeWithText("Triangle").assertExists()
        menuItem("Insert pseudocircle here").assertDoesNotExist()
    }

    @Test
    fun removeACircleKeepsTheOtherColorsAndUndoRestores() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        val c = (0 until start.n).first { start.removeCircle(it) != null && it in 1 until start.n - 1 }
        val before = (0 until start.n).map { s.colorScheme.color(it, start.n, s.circleSlots) }
        rightClickArc(s, view, c)
        menuItem("Remove circle ${c + 1}").assertIsEnabled().performClick()
        waitForIdle()
        assertEquals(start.removeCircle(c), s.arrangement)
        assertEquals(slotsAfterRemove(initialSlots(start.n), c), s.circleSlots)
        val after = (0 until start.n - 1).map { s.colorScheme.color(it, start.n - 1, s.circleSlots) }
        assertEquals(before.filterIndexed { i, _ -> i != c }, after, "the other circles keep their colors")
        assertEquals("Removed circle ${c + 1}", s.status?.text)
        keys { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertEquals(start, s.arrangement)
        assertEquals(initialSlots(start.n), s.circleSlots)
    }

    @Test
    fun removeIsDisabledWithTheReason() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view, Arrangement.two())
        rightClickArc(s, view, 0)
        menuItem("Remove circle 1").assertIsNotEnabled()
        onNodeWithText("needs at least 2 circles").assertExists()
        onNodeWithTag("canvas").performMouseInput { rightClick(Offset(1f, 1f)) }
        waitForIdle()
        // the middle circle of a chain holds it together
        runOnIdle { s.load("chain", ThreeCircles.chain) }
        awaitFitted(s, view)
        rightClickArc(s, view, 1)
        menuItem("Remove circle 2").assertIsNotEnabled()
        onNodeWithText("would disconnect the arrangement").assertExists()
        menuItem("Remove circle 2").performClick()
        waitForIdle()
        assertEquals(ThreeCircles.chain, s.arrangement)
    }

    @Test
    fun threadInAPseudocircleByClicksUntilItClosesThenOneUndo() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        rightClickArc(s, view)
        menuItem("Insert pseudocircle here").performClick()
        waitForIdle()
        assertNotNull(s.insertion)
        onNodeWithTag("insert-bar").assertExists()
        onNodeWithTag("insert-undo").assertIsNotEnabled()
        val random = Random(5)
        var steps = 0
        while (s.insertion != null) {
            val options = clickable(s, view)
            assertTrue(options.isNotEmpty(), "a candidate to click")
            // close as soon as possible after a few steps
            val (move, at) = options.firstOrNull { it.first == InsertionMove.Close && steps >= 3 } ?: options.filter { it.first != InsertionMove.Close }.random(random)
            val points = s.insertion!!.points.size
            clickAt(at)
            if (move != InsertionMove.Close) assertEquals(points + 1, s.insertion?.points?.size ?: (points + 1), "one step")
            assertTrue(++steps <= 2 * start.n + 1)
        }
        assertTrue(steps >= 2)
        onNodeWithTag("insert-bar").assertDoesNotExist()
        val result = s.arrangement
        assertEquals(start.n + 1, result.n)
        assertEquals(start, result.removeCircle(start.n))
        assertEquals(slotsAfterAdd(initialSlots(start.n)), s.circleSlots)
        assertEquals("Inserted circle ${start.n + 1}", s.status?.text)
        keys { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertEquals(start, s.arrangement)
        assertEquals(initialSlots(start.n), s.circleSlots)
        keys { withKeyDown(Key.CtrlLeft) { pressKey(Key.Y) } }
        assertEquals(result, s.arrangement)
    }

    @Test
    fun removeAndInsertKeepTheViewFittedUnlessTheUserZoomed() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view, ThreeCircles.nonKrupp)
        fun fitted(message: String) {
            awaitDrawing(s)
            waitForIdle()
            assertFitted(s.currentDrawing!!, view, message)
        }
        runOnIdle { s.removeCircle(0) }
        fitted("after the remove")
        rightClickArc(s, view, 0)
        menuItem("Insert pseudocircle here").performClick()
        waitForIdle()
        fitted("in insert mode (the bar took room)")
        val random = Random(3)
        var steps = 0
        while (s.insertion != null) {
            val options = clickable(s, view)
            val (_, at) = options.firstOrNull { it.first == InsertionMove.Close && steps >= 2 } ?: options.filter { it.first != InsertionMove.Close }.random(random)
            clickAt(at)
            steps++
        }
        assertEquals(3, s.arrangement.n)
        fitted("after the insert (the bar is gone)")
        keys { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        fitted("after undo")
        keys { withKeyDown(Key.CtrlLeft) { pressKey(Key.Y) } }
        fitted("after redo")
        // zoomed by the user: kept
        runOnIdle { view.zoomCenter(1.5) }
        val scale = view.scale
        runOnIdle { s.removeCircle(2) }
        awaitDrawing(s)
        waitForIdle()
        assertEquals(2, s.arrangement.n)
        assertEquals(scale, view.scale)
    }

    @Test
    fun pointsGoWhereClickedAndStayThere() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        val d = s.currentDrawing!!
        // a spot at 30 % of an arc (not its middle) that a right-click takes as that arc
        val (k, f) = (0 until d.arrangement.size).flatMap { k -> listOf(0.3, 0.7).map { k to it } }
            .first { (k, f) -> canvasTarget(d, InsertionPicture.along(d.arcLines[k], f), view.scale) == CanvasTarget.Arc(k) }
        val spot = view.toScreen(InsertionPicture.along(d.arcLines[k], f))
        onNodeWithTag("canvas").performMouseInput { rightClick(spot) }
        waitForIdle()
        menuItem("Insert pseudocircle here").performClick()
        waitForIdle()
        fun pic() = InsertionPicture(s.currentDrawing!!, s.insertion!!, s.insertionAt)
        // (the insert bar took room: the view moved, so in drawing coordinates)
        assertTrue((pic().start - InsertionPicture.along(d.arcLines[k], f)).length * view.scale < 1, "the start point where right-clicked")
        // clicks at 35 % of highlighted pieces (not their middle): the new point there, the others stay
        repeat(4) {
            val before = pic()
            val (_, at) = before.pieces.map { (move, line) -> move to InsertionPicture.along(line, 0.35) }
                .first { (move, at) -> before.moveAt(at, 12 / view.scale) == move }
            clickAt(view.toScreen(at))
            val after = pic()
            assertEquals(before.points, after.points.dropLast(1), "the points so far stay")
            assertTrue((view.toScreen(after.points.last()) - view.toScreen(at)).getDistance() < 1f, "the new point where clicked")
        }
    }

    @Test
    fun undoStepBackspaceCtrlZEscAndCancel() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        rightClickArc(s, view)
        menuItem("Insert pseudocircle here").performClick()
        waitForIdle()
        fun stepOnce() {
            val (move, at) = clickable(s, view).first { it.first != InsertionMove.Close }
            clickAt(at)
            val ins = s.insertion!!
            assertEquals(ins.previous!!.step(move).points, ins.points, "clicked $move")
        }
        stepOnce()
        onNodeWithTag("insert-undo").assertIsEnabled().performClick()
        waitForIdle()
        assertEquals(1, s.insertion!!.points.size)
        stepOnce()
        keys { pressKey(Key.Backspace) }
        assertEquals(1, s.insertion!!.points.size)
        stepOnce()
        keys { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertEquals(1, s.insertion!!.points.size)
        assertFalse(s.canUndo, "the app's history is untouched")
        // other edits wait while threading: a face click does not flip, a flip from a widget is refused
        val d = s.currentDrawing!!
        val pic = InsertionPicture(d, s.insertion!!, s.insertionAt)
        val t = start.faces.indices.first { f ->
            start.faces[f].size == 3 && f != d.outerFace && pic.moveAt(view.toWorld(view.at(d, f)), 12 / view.scale) == null
        }
        clickAt(view.at(d, t))
        assertEquals(1, s.insertion!!.points.size)
        assertEquals("Click a highlighted edge", s.status?.text, "a click that is no move says what to click")
        runOnIdle { s.flipTriangle(s.bounded(3)) }
        assertEquals(start, s.arrangement)
        assertEquals("Finish or cancel the new pseudocircle first", s.status?.text)
        stepOnce()
        keys { pressKey(Key.Escape) }
        assertNull(s.insertion)
        assertEquals(start, s.arrangement)
        onNodeWithTag("insert-bar").assertDoesNotExist()
        // again, then the Cancel button
        runOnIdle { s.startInsertion(0) }
        onNodeWithTag("insert-cancel").performClick()
        waitForIdle()
        assertNull(s.insertion)
        assertEquals(start, s.arrangement)
        assertFalse(s.canUndo)
    }

    @Test
    fun loadingAnotherArrangementEndsInsertMode() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view)
        runOnIdle { s.startInsertion(2) }
        onNodeWithTag("insert-bar").assertExists()
        runOnIdle { s.load("krupp", ThreeCircles.krupp) }
        awaitFitted(s, view)
        assertNull(s.insertion)
        onNodeWithTag("insert-bar").assertDoesNotExist()
        // and a right-click opens menus again
        rightClickArc(s, view)
        menuItem("Insert pseudocircle here").assertExists()
    }

    @Test
    fun longPressOnAnArcOpensTheCircleMenuOnTouchScreens() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        show(s, view, gestures = MenuGestures(rightClick = true, longPress = true))
        val d = s.currentDrawing!!
        val k = arcToClick(d, view)
        onNodeWithTag("canvas").performTouchInput { longClick(view.onArc(d, k)) }
        waitForIdle()
        onNodeWithText("Circle ${start.circleOfCrossing(k) + 1}").assertExists()
        menuItem("Insert pseudocircle here").performClick()
        waitForIdle()
        assertNotNull(s.insertion)
        // in insert mode a long press opens no menu
        onNodeWithTag("canvas").performTouchInput { longClick(view.onArc(d, k)) }
        waitForIdle()
        onNodeWithText("Circle ${start.circleOfCrossing(k) + 1}").assertDoesNotExist()
        assertNotEquals(null, s.insertion)
    }
}

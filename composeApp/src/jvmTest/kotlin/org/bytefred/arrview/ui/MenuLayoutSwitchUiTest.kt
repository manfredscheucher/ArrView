package org.bytefred.arrview.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.arrview.core.DrawModel
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A canvas context menu open while the panels switch (landscape, portrait, scrolled columns; a window
 * resize across the switch): the menu closes cleanly (once "RootNodeOwner is already disposed").
 */
@OptIn(ExperimentalTestApi::class)
class MenuLayoutSwitchUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    /** The app's width: narrow enough for portrait or wide enough for landscape (as a window resize). */
    private var width by mutableStateOf(1200.dp)

    private fun ComposeUiTest.start(s: AppState, view: ViewTransform) {
        setContent { Box(Modifier.width(width).fillMaxHeight()) { App(s, view, DialogKind.NONE) } }
        runOnIdle { s.changeModel(DrawModel.MODEL2) }
        waitUntil(timeoutMillis = 10_000) { s.currentDrawing != null && view.fittedRequest == s.fitRequest }
    }

    /**
     * For every width in [widths] (each one across a layout switch): opens a menu with [open], whose
     * entry [entry] shows, resizes, and checks that the menu is gone and a new one opens.
     */
    private fun ComposeUiTest.switchWithMenu(widths: List<Dp>, entry: String, switched: (Dp) -> Unit = {}, open: () -> Unit) {
        for (w in widths) {
            open()
            menuItem(entry).assertExists()
            width = w
            waitForIdle()
            switched(w)
            menuItem(entry).assertDoesNotExist()
            // the canvas works on: a new menu opens
            open()
            menuItem(entry).assertExists()
            onNodeWithTag("action-menu").performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            menuItem(entry).assertDoesNotExist()
        }
    }

    @Test
    fun aFaceMenuClosesCleanlyWhenTheLayoutSwitches() = runDesktopComposeUiTest(1200, 800) {
        val s = state()
        val view = ViewTransform()
        start(s, view)
        switchWithMenu(listOf(600.dp, 1200.dp), "Flip triangle") {
            onNodeWithTag("canvas").performMouseInput { rightClick(view.at(s.currentDrawing!!, s.bounded(3))) }
            waitForIdle()
        }
    }

    @Test
    fun aCircleMenuClosesCleanlyWhenTheWidgetColumnsStartToScroll() = runDesktopComposeUiTest(1200, 800) {
        val s = state()
        val view = ViewTransform()
        start(s, view)
        // two widgets: below MIN_CANVAS + 2 MIN_COLUMN (840 dp) the columns scroll
        runOnIdle {
            s.layoutMode = LayoutMode.LANDSCAPE
            if (s.openWidgets.size < 2) s.toggleWidget(Widget.entries.first { it !in s.openWidgets })
        }
        waitForIdle()
        // (the columns really scroll at 800 dp: the canvas keeps its minimum width)
        val scrolled = { w: Dp -> assertEquals(w == 800.dp, view.size.width == 320, "scrolled columns at $w") }
        switchWithMenu(listOf(800.dp, 1200.dp), "Insert pseudocircle here", scrolled) {
            val d = s.currentDrawing!!
            val k = (0 until d.arrangement.size).first { canvasTarget(d, d.arcLines[it][d.arcLines[it].size / 2], view.scale) == CanvasTarget.Arc(it) }
            onNodeWithTag("canvas").performMouseInput { rightClick(view.toScreen(d.arcLines[k][d.arcLines[k].size / 2])) }
            waitForIdle()
        }
    }
}

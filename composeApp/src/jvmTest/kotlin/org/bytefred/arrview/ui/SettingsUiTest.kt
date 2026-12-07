package org.bytefred.arrview.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.arrview.core.ArrangementLayout
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.LayoutSettings
import org.bytefred.arrview.core.defaultOuterFace
import org.bytefred.arrview.core.incrementalColor
import kotlin.math.abs
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The Settings widget by clicks: color scheme dropdown, line width slider, Reset, remembered settings. */
@OptIn(ExperimentalTestApi::class)
class SettingsUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun close(a: Color, b: Color) = abs(a.red - b.red) < 0.03f && abs(a.green - b.green) < 0.03f && abs(a.blue - b.blue) < 0.03f

    /** The color of the intersection graph's vertex dots, as drawn. */
    private fun ComposeUiTest.vertexColors(n: Int): List<Color> {
        val node = onNodeWithTag("intersection-graph")
        val size = node.fetchSemanticsNode().size.let { Size(it.width.toFloat(), it.height.toFloat()) }
        val circle = with(density) { vertexCircle(n, size) }
        val map = node.captureToImage().toPixelMap()
        return (0 until n).map { c -> circle.at(c).let { map[it.x.toInt(), it.y.toInt()] } }
    }

    /** Pixels of the canvas that are not the background. */
    private fun ComposeUiTest.inkedPixels(): Int {
        val map = onNodeWithTag("canvas").captureToImage().toPixelMap()
        val bg = map[1, 1]
        var count = 0
        for (x in 0 until map.width step 2) for (y in 0 until map.height step 2) if (!close(map[x, y], bg)) count++
        return count
    }

    @Test
    fun colorSchemeLineWidthAndReset() = runComposeUiTest {
        val s = state()
        val view = ViewTransform()
        setContent { App(s, view, DialogKind.NONE) }
        runOnIdle {
            s.toggleWidget(Widget.PROPERTIES)
            s.toggleWidget(Widget.SETTINGS)
            s.toggleWidget(Widget.INTERSECTIONS)
        }
        awaitDrawing(s)
        waitForIdle()
        // the Layout group: no long note, its (i) says that it only changes the drawing
        onNodeWithText(LAYOUT_INFO).assertDoesNotExist()
        onNodeWithTag("info-layout").performClick()
        waitForIdle()
        onNodeWithTag("info-layout-text").assertExists()
        assertEquals(LAYOUT_INFO, onNodeWithTag("info-layout-text").text())
        onNodeWithTag("info-layout").performClick()
        waitForIdle()
        // eps is not in the widget
        onNodeWithTag("eps").assertDoesNotExist()
        val n = s.arrangement.n
        onNodeWithText("Display").assertExists()
        onNodeWithText("Color scheme").assertExists()
        onNodeWithText("Layout").assertExists()
        assertTrue(s.settingsAreDefault)
        // the default Incremental colors the graph's vertices by their slots 0..n-1
        assertEquals(ColorScheme.INCREMENTAL, s.colorScheme)
        onNodeWithText("Incremental").assertExists()
        for ((c, color) in vertexColors(n).withIndex()) assertTrue(close(color, ColorScheme.INCREMENTAL.color(c, n)), "vertex $c: $color")
        // the dropdown: Incremental (Manfred, 2026-12-04), Standard, rainbow, rainbow2 (2026-11-19)
        assertEquals(listOf("Incremental", "Standard", "rainbow", "rainbow2"), ColorScheme.entries.map { it.label })
        onNodeWithTag("color-scheme").performClick()
        waitForIdle()
        for (scheme in ColorScheme.entries) menuItem(scheme.label).assertExists()
        menuItem("Standard").performClick()
        waitForIdle()
        assertEquals(ColorScheme.STANDARD, s.colorScheme)
        for ((c, color) in vertexColors(n).withIndex()) assertTrue(close(color, ColorScheme.STANDARD.color(c, n)), "vertex $c: $color")
        onNodeWithTag("color-scheme").performClick()
        waitForIdle()
        menuItem("rainbow2").performClick()
        waitForIdle()
        assertEquals(ColorScheme.RAINBOW2, s.colorScheme)
        for ((c, color) in vertexColors(n).withIndex()) assertTrue(close(color, ColorScheme.RAINBOW2.color(c, n)), "vertex $c: $color")
        assertNotEquals(ColorScheme.STANDARD.color(1, n), ColorScheme.RAINBOW2.color(1, n))
        // the canvas curves too: the middle of a long piece of every circle, drawn 8 px wide
        runOnIdle { s.lineWidth = 8f }
        waitForIdle()
        val map = onNodeWithTag("canvas").captureToImage().toPixelMap()
        val d = s.currentDrawing!!
        fun pixel(p: Offset) =
            map[p.x.toInt().coerceIn(0, map.width - 1), p.y.toInt().coerceIn(0, map.height - 1)]
        for ((c, pieces) in d.circles.withIndex()) {
            // points along the curve (where no other curve crosses over it) have its color
            val points = pieces.flatMap { piece -> listOf(0.3, 0.5, 0.7).map { view.toScreen(piece.at(it)) } }
            val hits = points.count { close(pixel(it), ColorScheme.RAINBOW2.color(c, n)) }
            assertTrue(hits >= points.size / 2, "curve $c: $hits of ${points.size} points in its color")
        }
        runOnIdle { s.lineWidth = AppState.DEFAULT_LINE_WIDTH }
        waitForIdle()
        // the slider: far right is 8 px, the curves get wider
        val before = inkedPixels()
        onNodeWithTag("line-width").performTouchInput { swipe(center, percentOffset(1f, 0.5f)) }
        waitForIdle()
        assertTrue(s.lineWidth > 7.5f, "line width ${s.lineWidth}")
        assertTrue(inkedPixels() > before, "wider curves")
        onNodeWithText("Line width: ${oneDecimal(s.lineWidth)} px").assertExists()
        assertEquals("3.0", oneDecimal(3f))
        assertEquals("0.5", oneDecimal(0.5f))
        onNodeWithTag("line-width").performTouchInput { swipe(center, percentOffset(0f, 0.5f)) }
        waitForIdle()
        assertTrue(s.lineWidth < 1f, "line width ${s.lineWidth}")
        // Reset to defaults: everything in the widget
        runOnIdle { s.changeModel(DrawModel.MODEL1); s.changeLayoutSettings(LayoutSettings(9)); s.changeMaxColumns(4) }
        onNodeWithText("Reset to defaults").performClick()
        waitForIdle()
        assertEquals(ColorScheme.DEFAULT, s.colorScheme)
        assertEquals(AppState.DEFAULT_LINE_WIDTH, s.lineWidth)
        assertEquals(DrawModel.MODEL2, s.preferredModel)
        assertEquals(AppState.DEFAULT_MAX_WIDGETS, s.maxColumns)
        assertEquals(LayoutSettings(), s.layoutSettings)
        assertTrue(s.settingsAreDefault)
    }

    @Test
    fun compactNumberFields() = runComposeUiTest {
        val s = state()
        setContent { App(s, initialDialog = DialogKind.NONE) }
        runOnIdle { s.toggleWidget(Widget.SETTINGS) }
        waitForIdle()
        // the reference look: "label:", square −/+ as high as the field (40 dp), no 280 dp minimum width;
        // in a narrow widget the label wraps, the buttons keep their size
        for (tag in listOf("max-iterations", "max-widgets")) {
            val size = onNodeWithTag(tag).fetchSemanticsNode().size
            with(density) {
                assertEquals(FIELD_HEIGHT.roundToPx(), size.height, tag)
                assertTrue(size.width < 140.dp.roundToPx(), "$tag is ${size.width} px wide")
                for (b in listOf("$tag-minus", "$tag-plus")) {
                    val bs = onNodeWithTag(b).fetchSemanticsNode().size
                    assertEquals(FIELD_HEIGHT.roundToPx(), bs.height, b)
                    assertEquals(bs.height, bs.width, b)
                }
            }
        }
        onNodeWithText("Max. widgets:").assertExists()
        onNodeWithText("Max. iterations:").assertExists()
        // Max. iterations: − is off at 1, + and − step, typing jumps
        onNodeWithTag("max-iterations").performTextReplacement("1")
        waitForIdle()
        assertEquals(1, s.layoutSettings.maxIterations)
        onNodeWithTag("max-iterations-minus").assertIsNotEnabled()
        onNodeWithTag("max-iterations-plus").performClick()
        onNodeWithTag("max-iterations-plus").performClick()
        waitForIdle()
        assertEquals(3, s.layoutSettings.maxIterations)
        assertEquals("3", onNodeWithTag("max-iterations").text())
        onNodeWithTag("max-iterations-minus").assertIsEnabled().performClick()
        waitForIdle()
        assertEquals(2, s.layoutSettings.maxIterations)
        // invalid: nothing taken over
        onNodeWithTag("max-iterations").performTextReplacement("0")
        assertEquals(2, s.layoutSettings.maxIterations)
        // Max. widgets typed
        onNodeWithTag("max-widgets").performTextReplacement("3")
        waitForIdle()
        assertEquals(3, s.maxColumns)
    }

    @Test
    fun schemeAndLineWidthAreRemembered() {
        val s = state()
        s.colorScheme = ColorScheme.RAINBOW
        s.lineWidth = 5.5f
        s.saveDisplayPrefs()
        val t = state()
        assertEquals(ColorScheme.RAINBOW, t.colorScheme)
        assertEquals(5.5f, t.lineWidth)
        // corrupt or out of range values: default or clamped
        savePref(COLOR_SCHEME_PREF, "PURPLE")
        savePref(LINE_WIDTH_PREF, "99")
        val u = state()
        assertEquals(ColorScheme.DEFAULT, u.colorScheme)
        assertEquals(8f, u.lineWidth)
        savePref(LINE_WIDTH_PREF, "NaN")
        assertEquals(AppState.DEFAULT_LINE_WIDTH, state().lineWidth)
        // the removed schemes rainbow3-2 and rainbow3-k: the default
        for (removed in listOf("RAINBOW3_2", "RAINBOW3_K")) {
            savePref(COLOR_SCHEME_PREF, removed)
            assertEquals(ColorScheme.DEFAULT, state().colorScheme, removed)
        }
    }

    @Test
    fun incrementalIsTheDefaultWithoutPrefs() {
        assertEquals(ColorScheme.INCREMENTAL, ColorScheme.DEFAULT)
        assertEquals(ColorScheme.INCREMENTAL, state().colorScheme)
    }

    @Test
    fun storedSchemesStillLoad() {
        // the values stored before Incremental existed
        for ((stored, scheme) in listOf("STANDARD" to ColorScheme.STANDARD, "RAINBOW" to ColorScheme.RAINBOW, "RAINBOW2" to ColorScheme.RAINBOW2)) {
            savePref(COLOR_SCHEME_PREF, stored)
            assertEquals(scheme, state().colorScheme, stored)
        }
        savePref(COLOR_SCHEME_PREF, "INCREMENTAL")
        assertEquals(ColorScheme.INCREMENTAL, state().colorScheme)
    }

    @Test
    fun incrementalColorsBySlot() {
        // the slot alone gives the color, not n or the circle index
        assertEquals(ColorScheme.INCREMENTAL.color(0, 3, 5), ColorScheme.INCREMENTAL.color(7, 12, 5))
        assertEquals(Color(incrementalColor(3).toInt()), ColorScheme.INCREMENTAL.color(1, 4, 3))
        assertEquals(ColorScheme.INCREMENTAL.color(2, 9, 2), ColorScheme.INCREMENTAL.color(2, 4))
        // slots of another arrangement (other size): slot = circle
        assertEquals(ColorScheme.INCREMENTAL.color(1, 4, 1), ColorScheme.INCREMENTAL.color(1, 4, listOf(9, 8)))
        assertEquals(ColorScheme.INCREMENTAL.color(1, 2, 8), ColorScheme.INCREMENTAL.color(1, 2, listOf(9, 8)))
        // the other schemes ignore the slot
        for (scheme in ColorScheme.entries - ColorScheme.INCREMENTAL) assertEquals(scheme.color(1, 5), scheme.color(1, 5, 4), scheme.name)
    }

    @Test
    fun svgUsesTheSlots() {
        val arr = Examples.byName("n9-great-nonr-pappus")!!.arrangement(0)
        val d = ArrangementLayout(arr, DrawModel.MODEL2, arr.defaultOuterFace(DrawModel.MODEL2)).layout(LayoutSettings())
        val slots = listOf(8, 0, 1, 2, 3, 4, 5, 6, 10)
        val svg = drawingSvg(d, ColorScheme.INCREMENTAL, 4.5f, slots = slots)
        for (c in 0 until arr.n) assertTrue("stroke=\"${Color(incrementalColor(slots[c]).toInt()).toHex()}\" stroke-width=\"4.5\"" in svg, "circle $c")
    }

    @Test
    fun anOldStoredLayoutWidgetOpensSettings() {
        savePref(OPEN_WIDGETS_PREF, "LAYOUT,PROPERTIES")
        assertEquals(listOf(Widget.SETTINGS, Widget.PROPERTIES), state().openWidgets.toList())
    }

    @Test
    fun svgUsesTheSchemeAndTheLineWidth() {
        val arr = Examples.byName("n9-great-nonr-pappus")!!.arrangement(0)
        val d = ArrangementLayout(arr, DrawModel.MODEL2, arr.defaultOuterFace(DrawModel.MODEL2)).layout(LayoutSettings())
        val svg = drawingSvg(d, ColorScheme.RAINBOW2, 4.5f)
        for (c in 0 until arr.n) assertTrue("stroke=\"${ColorScheme.RAINBOW2.color(c, arr.n).toHex()}\" stroke-width=\"4.5\"" in svg, "circle $c")
    }

    @Test
    fun standardIsTheOldFixedList() {
        assertEquals(Color(0xFFE53935), ColorScheme.STANDARD.color(0, 5))
        assertEquals(ColorScheme.STANDARD.color(0, 20), ColorScheme.STANDARD.color(12, 20))
        // the rainbow schemes depend on n
        assertNotEquals(ColorScheme.RAINBOW.color(1, 4), ColorScheme.RAINBOW.color(1, 9))
    }
}

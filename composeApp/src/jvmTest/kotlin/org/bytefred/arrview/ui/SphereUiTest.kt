package org.bytefred.arrview.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.FurediPalastiFamily
import org.bytefred.arrview.core.Vec3
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The sphere view: View menu, drag to rotate (mouse and touch), wheel, keys, set steps, back to the plane. */
@OptIn(ExperimentalTestApi::class)
class SphereUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.openFromViewMenu(s: AppState) {
        setContent { App(s, ViewTransform(), DialogKind.NONE) }
        awaitDrawing(s)
        onNodeWithText("View").performClick()
        menuItem("Sphere (3D)").performClick()
        waitForIdle()
        runBlocking { s.awaitSphere() }
        waitForIdle()
    }

    @Test
    fun enterRotateZoomAndLeave() = runComposeUiTest {
        val s = state()
        openFromViewMenu(s)
        assertTrue(s.sphereView)
        assertEquals(s.arrangement, s.sphere?.arrangement)
        onNodeWithTag("sphere-canvas").assertExists()
        onNodeWithTag("canvas").assertDoesNotExist()
        // a mouse drag turns the sphere
        val start = s.sphereTransform.rotation.toList()
        onNodeWithTag("sphere-canvas").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(40f, 0f))
            moveBy(Offset(40f, 25f))
            release()
            // the cursor leaves, so the next gesture can be a finger
            exit()
        }
        waitForIdle()
        val dragged = s.sphereTransform.rotation.toList()
        assertNotEquals(start, dragged)
        // a finger too
        onNodeWithTag("sphere-canvas").performTouchInput { swipe(center, center + Offset(-60f, 80f), 300) }
        waitForIdle()
        assertNotEquals(dragged, s.sphereTransform.rotation.toList())
        // the wheel zooms, the arrows turn, 0 resets
        onNodeWithTag("sphere-canvas").performMouseInput { scroll(-2f) }
        waitForIdle()
        assertTrue(s.sphereTransform.zoom > 1.0)
        val beforeArrow = s.sphereTransform.rotation.toList()
        val zoomBefore = s.sphereTransform.zoom
        onNodeWithTag("sphere-canvas").performKeyInput { pressKey(Key.DirectionLeft); pressKey(Key.Plus) }
        waitForIdle()
        assertNotEquals(beforeArrow, s.sphereTransform.rotation.toList())
        assertTrue(s.sphereTransform.zoom > zoomBefore)
        onNodeWithTag("sphere-canvas").performKeyInput { pressKey(Key.Zero) }
        waitForIdle()
        assertEquals(SphereTransform.START.toList(), s.sphereTransform.rotation.toList())
        assertEquals(1.0, s.sphereTransform.zoom)
        // Reset view after another drag
        onNodeWithTag("sphere-canvas").performMouseInput { moveTo(center); press(); moveBy(Offset(0f, 60f)); release() }
        onNodeWithTag("sphere-reset").performClick()
        waitForIdle()
        assertEquals(SphereTransform.START.toList(), s.sphereTransform.rotation.toList())
        // the (i) opens inline
        onNodeWithTag("info-sphere").performClick()
        onNodeWithTag("info-sphere-text").assertExists()
        onNodeWithTag("sphere-close").performClick()
        waitForIdle()
        assertFalse(s.sphereView)
        onNodeWithTag("canvas").assertExists()
    }

    @Test
    fun staysOnThroughLoadsAndSetStepsEscLeaves() = runComposeUiTest {
        val s = state()
        openFromViewMenu(s)
        val set = Examples.byName("n4-connected-all")!!
        runOnIdle { s.loadExample(set, 0) }
        waitForIdle()
        runBlocking { s.awaitSphere() }
        waitForIdle()
        assertTrue(s.sphereView)
        assertEquals(set.arrangement(0), s.sphere?.arrangement)
        onNodeWithTag("set-next").performClick()
        waitForIdle()
        runBlocking { s.awaitSphere() }
        waitForIdle()
        assertEquals(set.arrangement(1), s.sphere?.arrangement)
        onNodeWithTag("sphere-canvas").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertFalse(s.sphereView)
        onNodeWithTag("canvas").assertExists()
    }

    @Test
    fun aFamilyAtItsLargestNAndTheSmallestArrangement() = runComposeUiTest {
        val s = state()
        openFromViewMenu(s)
        val big = FurediPalastiFamily
        runOnIdle { s.load(big.arrangementName(big.maxN), big.generate(big.maxN)) }
        waitForIdle()
        runBlocking { s.awaitSphere() }
        waitForIdle()
        assertTrue(s.sphere!!.valid)
        onNodeWithTag("sphere-canvas").performMouseInput { moveTo(center); press(); moveBy(Offset(-50f, -30f)); release() }
        runOnIdle { s.load("two", Arrangement.two()) }
        waitForIdle()
        runBlocking { s.awaitSphere() }
        waitForIdle()
        assertTrue(s.sphere!!.valid)
        onNodeWithTag("sphere-canvas").assertExists()
    }

    @Test
    fun theTransformIgnoresDegenerateInputAndStaysARotation() {
        val t = SphereTransform()
        val start = t.rotation.toList()
        t.arcball(Double.NaN, 1.0, 5.0, 5.0, 100.0)
        t.arcball(1.0, 1.0, 8.0, 3.0, 0.0)
        t.arcball(7.0, 7.0, 7.0, 7.0, 100.0)
        t.zoomBy(Double.POSITIVE_INFINITY)
        t.zoomBy(-1.0)
        assertEquals(start, t.rotation.toList())
        assertEquals(1.0, t.zoom)
        repeat(5000) { t.arcball(0.0, 0.0, 13.0 * (it % 7), -5.0 * (it % 3), 200.0) }
        val m = t.rotation
        for (i in 0..2) for (j in 0..2) {
            val dot = (0..2).sumOf { m[3 * i + it] * m[3 * j + it] }
            assertEquals(if (i == j) 1.0 else 0.0, dot, 1e-9)
        }
        t.zoomBy(1e9)
        assertEquals(SphereTransform.MAX_ZOOM, t.zoom)
    }

    @Test
    fun arcballKeepsThePointUnderThePointer() {
        val t = SphereTransform()
        val r = 200.0
        val seen = lift(-50.0, 30.0, r)!!
        // lifting inverts the drawing's perspective projection
        val shown = SphereProjection(t, Offset.Zero, r.toFloat()).screen(seen)
        assertEquals(-50f, shown.x, 1e-3f)
        assertEquals(30f, shown.y, 1e-3f)
        // the world point under the pointer (transposed rotation) is under it after the drag
        val m = t.rotation
        val world = Vec3(m[0] * seen.x + m[3] * seen.y + m[6] * seen.z, m[1] * seen.x + m[4] * seen.y + m[7] * seen.z, m[2] * seen.x + m[5] * seen.y + m[8] * seen.z)
        t.arcball(-50.0, 30.0, 40.0, -20.0, r)
        val now = SphereProjection(t, Offset.Zero, r.toFloat()).screen(t.apply(world))
        assertEquals(40f, now.x, 1e-3f)
        assertEquals(-20f, now.y, 1e-3f)
        // outside the outline: a point of the horizon
        assertEquals(HORIZON, lift(500.0, 0.0, r)!!.z, 1e-12)
    }
}

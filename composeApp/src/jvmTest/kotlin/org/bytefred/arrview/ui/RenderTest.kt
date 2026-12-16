package org.bytefred.arrview.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.BlancFamily
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.FAMILIES
import org.bytefred.arrview.core.InsertionMove
import org.bytefred.arrview.core.TextFormat
import org.bytefred.arrview.core.Vec3
import org.bytefred.arrview.core.values
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Renders the whole app offscreen, so drawing crashes show up as test failures, and writes
 * screenshots to composeApp/build/screenshots/ (to look at).
 */
class RenderTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun render(state: AppState, w: Int = 1200, h: Int = 800, file: String? = null, dialog: DialogKind = DialogKind.NONE) {
        runBlocking { state.awaitLayout() }
        val scene = ImageComposeScene(w, h, Density(1f)) { App(state, initialDialog = dialog) }
        try {
            // several frames: first layout, then the fit
            for (t in 0L until 4L) scene.render(t * 50_000_000L).close()
            val image = scene.render(400_000_000L)
            if (file != null) {
                val dir = File("build/screenshots").apply { mkdirs() }
                dir.resolve(file).writeBytes(assertNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
            }
            image.close()
        } finally {
            scene.close()
        }
    }

    @Test
    fun startExample() {
        val s = state()
        render(s, file = "start-model1.png")
        s.changeModel(DrawModel.MODEL2)
        render(s, file = "start-model2.png")
        render(s, w = 420, h = 860, file = "start-portrait.png")
    }

    @Test
    fun pseudolineViews() {
        val s = state()
        for ((name, c) in listOf("n9-great-nonr-ringel" to 0, "n16-great-triangle-saturated-simmons" to 15)) {
            s.load(name, Examples.byName(name)!!.arrangement(0))
            s.showPseudolines(c)
            runBlocking { s.awaitPseudolines() }
            assertNotNull(s.pseudolines)
            render(s, file = "pseudolines-$name.png")
        }
        render(s, w = 420, h = 860, file = "pseudolines-portrait.png")
    }

    @Test
    fun sphereViews() {
        val s = state()
        s.showSphere()
        for (name in listOf("n6-digonfree-nonr-8-triangles", "n16-great-triangle-saturated-simmons", "n9-great-nonr-ringel", "n2-intersecting-all", "n7-intersecting-12-digons", "n7-connected-koester")) {
            s.load(name, Examples.byName(name)!!.arrangement(0))
            runBlocking { s.awaitSphere() }
            assertEquals(s.arrangement, s.sphere?.arrangement)
            s.sphereTransform.reset()
            render(s, file = "sphere-$name.png")
            // two more angles: turned sideways, and seen from below
            s.sphereTransform.rotate(Vec3(0.0, 1.0, 0.0), 2.0)
            render(s, file = "sphere-$name-side.png")
            s.sphereTransform.rotate(Vec3(1.0, 0.0, 0.0), -1.6)
            render(s, file = "sphere-$name-below.png")
        }
        s.sphereTransform.reset()
        for (f in FAMILIES) {
            val n = f.values.last()
            s.load(f.arrangementName(n), f.generate(n))
            runBlocking { s.awaitSphere() }
            render(s, file = "sphere-${f.id}-$n.png")
        }
        // turned and zoomed, and in portrait
        s.sphereTransform.arcball(0.0, 0.0, 300.0, 120.0, 350.0)
        s.sphereTransform.zoomBy(2.5)
        render(s, file = "sphere-zoomed.png")
        render(s, w = 420, h = 860, file = "sphere-portrait.png")
    }

    @Test
    fun insertModeInBothModels() {
        val s = state()
        s.changeModel(DrawModel.MODEL2)
        runBlocking { s.awaitLayout() }
        s.startInsertion(0)
        render(s, file = "insert-start.png")
        // a few steps, always the last candidate
        repeat(4) { s.insertion?.candidates?.lastOrNull { it != InsertionMove.Close }?.let(s::stepInsertion) }
        render(s, file = "insert-model2.png")
        s.changeModel(DrawModel.MODEL1)
        assertEquals(DrawModel.MODEL1, s.model)
        render(s, file = "insert-model1.png")
        assertEquals(DrawModel.MODEL1, s.currentDrawing?.model)
        assertNotNull(s.insertion, "the mode survives a model change")
        render(s, w = 420, h = 860, file = "insert-portrait.png")
    }

    @Test
    fun examplesWithDigonsAndLargeN() {
        for (name in listOf("n4-intersecting-all", "n5-connected-all", "n9-great-nonr-ringel", "n8-intersecting-38-triangles")) {
            val s = state()
            val set = assertNotNull(Examples.byName(name), name)
            // the member with the most digons
            s.load(name, (0 until set.size).map(set::arrangement).maxBy { it.digonCount })
            render(s, file = "$name-model1.png")
            s.changeModel(DrawModel.MODEL2)
            render(s, file = "$name-model2.png")
        }
    }

    @Test
    fun familiesAtTheirSmallestAndLargestN() {
        for (f in FAMILIES) for (n in listOf(f.minN, f.maxN)) {
            val s = state()
            // loaded as from the dialog: the toolbar has its n
            s.loadFamily(f, n)
            render(s, file = "family-${f.id}-$n-model1.png")
            s.changeModel(DrawModel.MODEL2)
            render(s, file = "family-${f.id}-$n-model2.png")
        }
        // the toolbar's n on a phone (it wraps)
        val phone = state()
        phone.loadFamily(BlancFamily, 16)
        render(phone, w = 400, h = 760, file = "family-toolbar-phone.png")
        // the dialog with the families open and one selected
        val s = state()
        s.examples.expanded.add(FAMILIES_KEY)
        s.examples.selected = ExampleChoice.Family(FAMILIES.last())
        render(s, file = "dialog-examples-families.png", dialog = DialogKind.EXAMPLES)
        // the triangle families in their groups: Combinatorial properties > Maximum number of triangles, Blanc selected
        val g = state()
        val within = listOf("G/combinatorial/max-triangles", "SG/combinatorial")
        g.examples.expanded.addAll(within.reversed())
        g.examples.selected = ExampleChoice.Family(BlancFamily, within)
        render(g, w = 900, h = 1100, file = "dialog-examples-max-triangles.png", dialog = DialogKind.EXAMPLES)
    }

    @Test
    fun coloredCrossings() {
        val s = state()
        val set = Examples.byName("n7-digonfree-triangle-saturated-1")!!
        s.loadSet(set.name, ArrangementSet(set.size, set::colors, set::arrangement))
        render(s, file = "colored-crossings.png")
    }

    @Test
    fun twoCircles() {
        val s = state()
        s.load("two", Arrangement.two())
        render(s, file = "two.png")
        render(s, w = 300, h = 200)
        s.openWidgets.addAll(Widget.entries - s.openWidgets.toSet())
        render(s, w = 1800, h = 900, file = "two-widgets.png")
    }

    @Test
    fun widgets() {
        for (w in Widget.entries) {
            val s = state()
            s.openWidgets.clear()
            s.openWidgets.add(w)
            render(s, file = "widget-${w.name.lowercase()}.png")
        }
        val all = state()
        all.openWidgets.clear()
        all.openWidgets.addAll(Widget.entries)
        render(all, w = 1800, h = 900, file = "widgets-all.png")
        // not intersecting: the Encoding widget explains why there is no model 1
        val set = assertNotNull(Examples.byName("n4-connected-all"))
        all.load("connected", (0 until set.size).map(set::arrangement).first { !it.isIntersecting })
        render(all, w = 1800, h = 900, file = "widgets-all-connected.png")
        // an edited draft
        all.editDraft(TextFormat.SEQUENCES, "{1: [2, -2], 2: [1]}")
        all.openWidgets.clear()
        all.openWidgets.add(Widget.ENCODING)
        render(all, w = 420, h = 860, file = "widget-encoding-portrait.png")
    }

    @Test
    fun dialogs() {
        for (kind in DialogKind.entries - DialogKind.NONE - DialogKind.HELP) {
            val s = state()
            if (kind == DialogKind.EXAMPLES) {
                s.examples.expanded.addAll(listOf("SG/database", "G/database/intersecting", "SG/non-circularizable", "G/non-circularizable/nonr-6-connected"))
                s.examples.selected = ExampleChoice.Single(Examples.byName("n5-intersecting-all")!!)
                s.examples.info.add("n5-intersecting-all@G/database/intersecting")
            }
            render(s, file = "dialog-${kind.name.lowercase()}.png", dialog = kind)
        }
        // the examples tree (doc/img/examples.png): every supergroup open, the groups collapsed but one
        val tree = state()
        for (sg in Examples.supergroups) tree.examples.toggle(treeKey(sg))
        // and one group with the papers' names (N_{6}^{c24}, ...)
        tree.examples.toggle(treeKey(Examples.group("nonr-6-connected")))
        render(tree, w = 900, h = 1380, file = "dialog-examples-tree.png", dialog = DialogKind.EXAMPLES)
        for (page in HelpPage.entries) {
            val s = state()
            s.helpPage = page
            render(s, file = "help-${page.name.lowercase()}.png", dialog = DialogKind.HELP)
        }
        val s = state()
        s.flipTriangle(s.arrangement.faces.indices.first { s.arrangement.faces[it].size == 3 && it != s.outerFace })
        s.editDraft(TextFormat.MODEL2, "x")
        s.leave {}
        render(s, file = "dialog-save-changes.png")
        s.cancelLeave()
        s.applyDraft(TextFormat.MODEL2)
        render(s, file = "dialog-error.png")
    }
}

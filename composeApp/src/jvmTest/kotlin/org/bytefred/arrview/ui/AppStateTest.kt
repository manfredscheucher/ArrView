package org.bytefred.arrview.ui

import org.bytefred.arrview.core.ThreeCircles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.Model1
import org.bytefred.arrview.core.PrimalGraph
import org.bytefred.arrview.core.TextFormat
import org.bytefred.arrview.core.digonCollapse
import org.bytefred.arrview.core.faceKey
import org.bytefred.arrview.core.faceWithKey
import org.bytefred.arrview.core.hasModel1
import org.bytefred.arrview.core.subArrangement
import org.bytefred.arrview.core.triangleFlip
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppStateTest {
    private val start = Examples.start.arrangement()

    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).also { it.settle() }

    private fun AppState.settle() = runBlocking { awaitLayout() }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    /** A triangle that is not the outer face. */
    private fun AppState.innerTriangle(): Int = arrangement.faces.indices.first { arrangement.faces[it].size == 3 && it != outerFace }

    @Test
    fun startsWithTheStartExampleInModel2() {
        val s = state()
        assertEquals(start, s.arrangement)
        assertEquals("n6-digonfree-nonr-8-triangles", s.title)
        assertEquals(DrawModel.MODEL2, s.model)
        val d = assertNotNull(s.drawing)
        assertEquals(start, d.arrangement)
        assertEquals(DrawModel.MODEL2, d.model)
    }

    @Test
    fun clickFlipsATriangleAndUndoRedo() {
        val s = state()
        val t = s.innerTriangle()
        s.clickFace(t)
        s.settle()
        assertEquals(start.triangleFlip(t), s.arrangement)
        assertEquals("n6-digonfree-nonr-8-triangles (modified)", s.title)
        assertEquals(s.arrangement, s.drawing?.arrangement)
        assertTrue(s.canUndo)
        assertFalse(s.canRedo)
        s.undo()
        s.settle()
        assertEquals(start, s.arrangement)
        assertEquals("n6-digonfree-nonr-8-triangles", s.title)
        assertTrue(s.canRedo)
        s.redo()
        assertEquals(start.triangleFlip(t), s.arrangement)
    }

    @Test
    fun clickOnTheOuterFaceOrAQuadrangleDoesNothing() {
        val s = state()
        // a quadrangle drawn outside (the default outer face, the most symmetric one, is a triangle)
        s.makeOuterFace(start.faces.indices.first { start.faces[it].size == 4 })
        s.settle()
        s.clickFace(assertNotNull(s.outerFace))
        s.clickFace(start.faces.indices.first { start.faces[it].size == 4 && it != s.outerFace })
        assertEquals(start, s.arrangement)
        // only Make outer face is undoable
        s.undo()
        assertFalse(s.canUndo)
    }

    @Test
    fun digonCollapseIsRefusedWhenTheArrangementFallsApart() {
        val s = state()
        s.load("two", Arrangement.two())
        s.settle()
        assertEquals(DrawModel.MODEL2, s.model, "two circles have no model 1")
        val digon = s.arrangement.faces.indices.first { it != s.outerFace }
        s.clickFace(digon)
        assertEquals(Arrangement.two(), s.arrangement)
        assertEquals("the arrangement would fall apart", s.status?.text)
        assertTrue(s.canUndo, "only the load is undoable")
        s.undo()
        assertEquals(start, s.arrangement)
    }

    @Test
    fun digonCollapseSwitchesToModel2() {
        val s = state()
        val arr = Examples.byName("n3-intersecting-all")!!.let { e -> (0 until e.size).map(e::arrangement).first { it.digonCount > 0 } }
        s.load("n3", arr)
        // digons are allowed in model 1 (the arrangement is intersecting): it switches, with a notice
        s.chooseModel(DrawModel.MODEL1)
        assertEquals(DrawModel.MODEL1, s.model)
        assertEquals(MODEL1_LEGACY_NOTICE, s.notice?.text)
        s.closeNotice()
        s.settle()
        val digon = arr.faces.indices.first { arr.faces[it].size == 2 }
        s.clickFace(digon)
        s.settle()
        // the collapse at once, model 2 and the notice why
        assertEquals(arr.digonCollapse(digon), s.arrangement)
        assertEquals("Collapsed a digon", s.status?.text)
        assertEquals(MODEL1_NOTICE, s.notice?.text)
        assertEquals(DrawModel.MODEL2, s.model, "no longer intersecting, not 3-connected")
        assertEquals(DrawModel.MODEL2, s.drawing?.model)
    }

    @Test
    fun theLegacyNoticeCanBeTurnedOff() {
        val s = state()
        s.chooseModel(DrawModel.MODEL1)
        assertEquals(DrawModel.MODEL1, s.preferredModel)
        assertEquals(MODEL1_LEGACY_NOTICE, s.notice?.text)
        s.closeNotice()
        assertNull(s.notice)
        // again, now "Don't show again": no notice the next time, and remembered
        s.chooseModel(DrawModel.MODEL2)
        s.chooseModel(DrawModel.MODEL1)
        s.closeNotice(dontShowAgain = true)
        s.chooseModel(DrawModel.MODEL2)
        s.chooseModel(DrawModel.MODEL1)
        assertNull(s.notice)
        assertEquals(DrawModel.MODEL1, s.preferredModel)
        s.saveDisplayPrefs()
        assertTrue(state().model1ConfirmOff)
    }

    @Test
    fun model1IsRefusedWithoutA3ConnectedGraphAndTheNoticeCanBeTurnedOff() {
        val s = state()
        s.load("chain", ThreeCircles.chain)
        s.chooseModel(DrawModel.MODEL1)
        assertEquals(MODEL1_NOTICE, s.notice?.text)
        assertEquals(DrawModel.MODEL2, s.preferredModel)
        s.closeNotice(dontShowAgain = true)
        assertTrue(s.model1FallbackOff)
        // turned off: model 2 stays without a notice, also after a restart
        s.chooseModel(DrawModel.MODEL1)
        assertNull(s.notice)
        assertEquals(DrawModel.MODEL2, s.model)
        s.saveDisplayPrefs()
        assertTrue(state().model1FallbackOff)
    }

    @Test
    fun loadUndoAndSetStepsFallBackToModel2() {
        val s = state()
        val chain = ThreeCircles.chain
        s.changeModel(DrawModel.MODEL1)
        // a load: at once, in model 2, with the notice
        s.load("chain", chain)
        assertEquals(chain, s.arrangement)
        assertEquals(DrawModel.MODEL2, s.preferredModel)
        assertEquals(MODEL1_NOTICE, s.notice?.text)
        s.closeNotice(dontShowAgain = true)
        // undo back to the start example and model 1 again; redo to the chain: silent now
        s.undo()
        s.changeModel(DrawModel.MODEL1)
        s.redo()
        assertNull(s.notice)
        assertEquals(chain, s.arrangement)
        assertEquals(DrawModel.MODEL2, s.preferredModel)
    }

    @Test
    fun aConnected3ConnectedArrangementIsDrawnInModel1() {
        val s = state()
        val arr = Examples.byName("n4-connected-digonfree-all")!!.let { e -> (0 until e.size).map(e::arrangement).first { !it.isIntersecting } }
        assertTrue(arr.hasModel1)
        s.load("connected", arr)
        s.chooseModel(DrawModel.MODEL1)
        s.settle()
        assertEquals(DrawModel.MODEL1, s.model)
        assertEquals(DrawModel.MODEL1, s.currentDrawing?.model)
    }

    @Test
    fun aModel1DrawingThatFailsTheCurveCheckFallsBack() {
        // passes the 3-connectivity test, but model 1 draws two curves apart that cross
        val s = state()
        val arr = Examples.byName("n5-connected-all")!!.arrangement(563)
        assertTrue(arr.hasModel1)
        s.load("564", arr)
        s.changeModel(DrawModel.MODEL1)
        s.settle()
        s.settle()
        assertEquals(DrawModel.MODEL2, s.model)
        assertEquals(DrawModel.MODEL2, s.currentDrawing?.model)
        assertEquals(MODEL1_NOTICE, s.notice?.text)
        // and choosing model 1 again is refused at once
        s.closeNotice()
        s.chooseModel(DrawModel.MODEL1)
        assertEquals(DrawModel.MODEL2, s.preferredModel)
        assertEquals(MODEL1_NOTICE, s.notice?.text)
        assertFalse(s.canUseModel1(arr))
    }

    @Test
    fun choosingModel1ForADrawingThatFailsShowsOnlyWhy() {
        val s = state()
        s.load("564", Examples.byName("n5-connected-all")!!.arrangement(563))
        s.chooseModel(DrawModel.MODEL1)
        assertEquals(MODEL1_LEGACY_NOTICE, s.notice?.text)
        s.settle()
        s.settle()
        // the legacy notice is stale: only why model 2
        assertEquals(DrawModel.MODEL2, s.model)
        assertEquals(MODEL1_NOTICE, s.notice?.text)
        s.closeNotice()
        assertNull(s.notice)
    }

    @Test
    fun resetToDefaultsShowsTheNoticesAgain() {
        val s = state()
        s.model1ConfirmOff = true
        s.model1FallbackOff = true
        s.setsNoticeOff = true
        s.resetSettings()
        assertFalse(s.model1ConfirmOff || s.model1FallbackOff || s.setsNoticeOff)
    }

    @Test
    fun noticesWaitForEachOther() {
        // model 1 chosen, then a set without model 1: first why model 2, then how to step through the set
        val s = state()
        s.model1ConfirmOff = true
        s.chooseModel(DrawModel.MODEL1)
        assertNull(s.notice)
        val set = Examples.byName("n3-connected-all")!!
        s.loadSet(set.name, ArrangementSet(set.size) { set.arrangement(it) }, 2)
        assertEquals(MODEL1_NOTICE, s.notice?.text)
        s.closeNotice()
        assertEquals(setsNotice(set.size), s.notice?.text)
        s.closeNotice()
        assertNull(s.notice)
        // the set notice still open when stepping to a member without model 1: why model 2 comes first
        s.loadSet(set.name, ArrangementSet(set.size) { set.arrangement(it) }, 0)
        s.chooseModel(DrawModel.MODEL1)
        assertEquals(DrawModel.MODEL1, s.model)
        assertEquals(setsNotice(set.size), s.notice?.text)
        s.showSet(2)
        assertEquals(MODEL1_NOTICE, s.notice?.text)
        s.closeNotice()
        assertEquals(setsNotice(set.size), s.notice?.text)
    }

    @Test
    fun loadingSeveralArrangementsShowsTheNotice() {
        val s = state()
        s.load("one", start)
        assertNull(s.notice)
        val set = Examples.byName("n4-intersecting-all")!!
        s.loadSet(set.name, ArrangementSet(set.size) { set.arrangement(it) }, 2)
        assertEquals(setsNotice(set.size), s.notice?.text)
        s.closeNotice(dontShowAgain = true)
        s.loadSet(set.name, ArrangementSet(set.size) { set.arrangement(it) }, 0)
        assertNull(s.notice)
    }

    @Test
    fun theOuterFaceIsKeptByAFlipElsewhere() {
        val s = state()
        // a quadrangle as the outer face, and a triangle without a corner on it
        val vertexOf = PrimalGraph(start).vertexOfCrossing
        fun corners(f: Int) = start.faces[f].map { vertexOf[it / 2] }.toSet()
        val outer = start.faces.indices.first { f -> start.faces[f].size == 4 && f != s.outerFace }
        val t = start.faces.indices.first { start.faces[it].size == 3 && corners(it).none { v -> v in corners(outer) } }
        s.makeOuterFace(outer)
        s.settle()
        assertEquals(outer, s.outerFace)
        s.flipTriangle(t)
        s.settle()
        assertEquals(s.arrangement.faceWithKey(start.faceKey(outer)), s.outerFace)
        s.undo()
        s.settle()
        assertEquals(outer, s.outerFace)
    }

    @Test
    fun openReadsSequencesAndSparse6AndReportsErrors() {
        val s = state()
        s.open("two.txt", "{1: [2, -2], 2: [1, -1]}".encodeToByteArray())
        assertEquals(Arrangement.two(), s.arrangement)
        assertEquals("two", s.title)
        assertNull(s.error)
        s.open("krupp.mod1s6", Model1.encode(Arrangement.krupp()).encodeToByteArray())
        assertTrue(s.arrangement.isIsomorphicTo(Arrangement.krupp()))
        s.open("bad.txt", "{1: [2], 2: [1]}".encodeToByteArray())
        assertTrue(s.error!!.startsWith("Cannot open bad.txt"), s.error)
        assertTrue(s.arrangement.isIsomorphicTo(Arrangement.krupp()))
    }

    @Test
    fun modelPreferenceIsRemembered() {
        val s = state()
        s.changeModel(DrawModel.MODEL1)
        s.saveDisplayPrefs()
        assertEquals(DrawModel.MODEL1, state().model)
    }

    /** The great arrangement of 9 circles: every sub-arrangement is connected. */
    private val nine = Examples.byName("n9-great-nonr-pappus")!!.arrangement(0)

    @Test
    fun circleSlotsFollowTheCirclesThroughRemoveAddAndUndo() {
        val s = state()
        assertEquals(listOf(0, 1, 2, 3, 4, 5), s.circleSlots)
        s.load("nine", nine)
        assertEquals((0 until 9).toList(), s.circleSlots)
        val colors = (0 until 9).map { ColorScheme.INCREMENTAL.color(it, 9, s.circleSlots) }
        // circle 0 goes: the others keep their slots and colors
        s.changeRemovingCircle(nine.subArrangement((1 until 9).toList()), 0, "Removed circle 1")
        assertEquals((1 until 9).toList(), s.circleSlots)
        assertEquals(colors.drop(1), (0 until 8).map { ColorScheme.INCREMENTAL.color(it, 8, s.circleSlots) })
        s.changeRemovingCircle(nine.subArrangement(listOf(1, 2, 4, 5, 6, 7, 8)), 2, "Removed circle 3")
        assertEquals(listOf(1, 2, 4, 5, 6, 7, 8), s.circleSlots)
        // an added circle (the last one) takes the smallest free slot, 0, then 3
        s.changeAddingCircle(nine.subArrangement(listOf(1, 2, 4, 5, 6, 7, 8, 0)), "Added a circle")
        assertEquals(listOf(1, 2, 4, 5, 6, 7, 8, 0), s.circleSlots)
        s.changeAddingCircle(nine.subArrangement(listOf(1, 2, 4, 5, 6, 7, 8, 0, 3)), "Added a circle")
        assertEquals(listOf(1, 2, 4, 5, 6, 7, 8, 0, 3), s.circleSlots)
        // a flip keeps the slots
        s.settle()
        s.flipTriangle(s.innerTriangle())
        assertEquals(listOf(1, 2, 4, 5, 6, 7, 8, 0, 3), s.circleSlots)
        // undo and redo restore them
        s.undo()
        s.undo()
        assertEquals(listOf(1, 2, 4, 5, 6, 7, 8, 0), s.circleSlots)
        s.undo()
        s.undo()
        assertEquals((1 until 9).toList(), s.circleSlots)
        s.redo()
        assertEquals(listOf(1, 2, 4, 5, 6, 7, 8), s.circleSlots)
        s.undo()
        s.undo()
        assertEquals((0 until 9).toList(), s.circleSlots)
        s.undo()
        assertEquals(start, s.arrangement)
        assertEquals((0 until 6).toList(), s.circleSlots)
        // a wrong circle count is refused
        assertFailsWith<IllegalArgumentException> { s.changeAddingCircle(nine, "Added a circle") }
    }

    @Test
    fun aLoadResetsTheSlotsAndSetMembersKeepTheirs() {
        val s = state()
        s.load("nine", nine)
        s.changeRemovingCircle(nine.subArrangement((1 until 9).toList()), 0, "Removed circle 1")
        s.load("nine again", nine)
        assertEquals((0 until 9).toList(), s.circleSlots)
        // a set: member 0 edited, member 1 shown, member 0 again with its slots
        s.loadSet("two", ArrangementSet.of(listOf(nine, start)))
        s.changeRemovingCircle(nine.subArrangement((1 until 9).toList()), 0, "Removed circle 1")
        s.showSet(1)
        assertEquals((0 until 6).toList(), s.circleSlots)
        s.showSet(0)
        assertEquals((1 until 9).toList(), s.circleSlots)
        // an applied text with another n: 0..n-1
        s.editDraft(TextFormat.SEQUENCES, TextFormat.SEQUENCES.write(start))
        s.applyDraft(TextFormat.SEQUENCES)
        assertEquals(start, s.arrangement)
        assertEquals((0 until 6).toList(), s.circleSlots)
    }
}

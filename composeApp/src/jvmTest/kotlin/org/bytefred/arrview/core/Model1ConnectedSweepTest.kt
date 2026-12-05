package org.bytefred.arrview.core

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every connected arrangement up to n = 6 that model 1 accepts ([hasModel1]) but is not
 * intersecting draws cleanly in model 1 ([CurveCheck]), except n5-connected-all #564, which the app
 * catches by the same check and shows in model 2.
 */
class Model1ConnectedSweepTest {
    @Test
    fun connectedArrangementsWithModel1DrawCleanly() {
        val wrong = ArrayList<String>()
        var drawn = 0
        for (set in Examples.sets.filter { it.n <= 6 && "connected" in it.name }) for (i in 0 until set.size) {
            val arr = set.arrangement(i)
            if (arr.isIntersecting || !arr.hasModel1) continue
            val d = ArrangementLayout(arr, DrawModel.MODEL1, arr.defaultOuterFace(DrawModel.MODEL1)).layout(LayoutSettings())
            if (CurveCheck.defects(d).isNotEmpty()) wrong += set.memberName(i)
            drawn++
        }
        assertEquals(573, drawn)
        assertEquals(listOf("n5-connected-all #564"), wrong)
    }
}

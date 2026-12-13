package org.bytefred.arrview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.sqrt

/** Pixels between the polygon of the line at infinity and the canvas edge (room for the numbers). */
private const val PSEUDOLINE_MARGIN = 30f

/**
 * The pseudoline view ([AppState.pseudolines]) in place of the canvas: a bar ("Pseudolines: circle i
 * at infinity", Back to pseudocircles, also Esc) and the drawing, fitted to the pane. The outer
 * polygon is circle i (the line at infinity), the other circles are the pseudolines, straight
 * between their crossings (the Tutte embedding), triangles filled as on the canvas. Only a view: no
 * clicks, no zoom.
 */
@Composable
fun PseudolineCanvas(state: AppState, modifier: Modifier = Modifier) {
    val c = state.pseudolineCircle ?: return
    val picture = state.pseudolines
    val textMeasurer = rememberTextMeasurer()
    Column(modifier.fillMaxSize()) {
        Surface(Modifier.fillMaxWidth().testTag("pseudoline-bar"), color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("Pseudolines: circle ${c + 1} at infinity", style = MaterialTheme.typography.bodyMedium)
                    CheckNeeded()
                }
                TextButton(onClick = state::closePseudolines, modifier = Modifier.testTag("pseudoline-close")) { Text("Back to pseudocircles") }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (picture == null) {
                Text("Computing…", Modifier.align(Alignment.Center), style = MaterialTheme.typography.bodyMedium)
                return@Box
            }
            val view = picture.view
            val arr = view.arr
            Canvas(Modifier.fillMaxSize().testTag("pseudoline-canvas").clipToBounds().background(MaterialTheme.colorScheme.surface)) {
                // the polygon lies on the unit circle: fit it with a margin
                val r = (min(size.width, size.height) / 2 - PSEUDOLINE_MARGIN).coerceAtLeast(1f)
                val center = Offset(size.width / 2, size.height / 2)
                fun at(v: Int): Offset {
                    val x = picture.positions[2 * v].toFloat()
                    val y = picture.positions[2 * v + 1].toFloat()
                    return Offset(center.x + r * (if (x.isFinite()) x else 0f), center.y - r * (if (y.isFinite()) y else 0f))
                }
                fun polygon(cycle: IntArray) = Path().apply {
                    cycle.forEachIndexed { i, v -> at(v).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                    close()
                }
                for (face in view.faces) if (face.size == 3) drawPath(polygon(face), TRIANGLE_FILL)
                val stroke = Stroke(state.lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawPath(polygon(view.outer), state.colorScheme.color(c, arr.n, state.circleSlots), style = stroke)
                for ((l, path) in view.lines.withIndex()) {
                    val line = Path().apply {
                        path.forEachIndexed { i, v -> at(v).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                    }
                    drawPath(line, state.colorScheme.color(view.lineCircle[l], arr.n, state.circleSlots), style = stroke)
                }
                // the number of every pseudoline outside both of its ends
                for ((l, path) in view.lines.withIndex()) {
                    val j = view.lineCircle[l]
                    val layout = textMeasurer.measure("${j + 1}", LABEL_STYLE.copy(color = state.colorScheme.color(j, arr.n, state.circleSlots)))
                    for (v in listOf(path.first(), path.last())) {
                        val p = at(v) - center
                        val len = sqrt(p.x * p.x + p.y * p.y).takeIf { it > 0f } ?: continue
                        val s = at(v) + p * (LABEL_OFFSET.toFloat() / len)
                        val topLeft = s - Offset(layout.size.width / 2f, layout.size.height / 2f)
                        if (topLeft.x >= 0f && topLeft.y >= 0f && topLeft.x + layout.size.width < size.width && topLeft.y + layout.size.height < size.height)
                            drawText(layout, topLeft = topLeft)
                    }
                }
            }
        }
    }
}

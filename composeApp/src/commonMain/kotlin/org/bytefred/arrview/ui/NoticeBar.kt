package org.bytefred.arrview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * A slim notice above the canvas: one short [text] (wrapped, never cut), "Don't show again" and a
 * close button. It blocks nothing (no dialog for what is only information).
 */
@Composable
fun NoticeBar(text: String, onClose: () -> Unit, onDontShowAgain: () -> Unit) {
    Surface(Modifier.fillMaxWidth().testTag("notice-bar"), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f).testTag("notice-text"), style = MaterialTheme.typography.bodyMedium)
            // the buttons take no focus: the keys keep working where they did (the bar goes away on a click)
            TextButton(onClick = onDontShowAgain, modifier = Modifier.focusProperties { canFocus = false }.testTag("notice-dont-show")) { Text("Don't show again") }
            TextButton(onClick = onClose, modifier = Modifier.focusProperties { canFocus = false }.testTag("notice-close")) { CloseCross() }
        }
    }
}

/** A drawn x (no glyph: the web font lacks "✕" and would fetch a fallback font). */
@Composable
private fun CloseCross() {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(10.dp)) {
        val stroke = 1.5.dp.toPx()
        drawLine(color, Offset.Zero, Offset(size.width, size.height), stroke)
        drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), stroke)
    }
}

/** The notice that model 1 cannot show the arrangement (Manfred's wording). */
internal const val MODEL1_NOTICE =
    "Model 1 needs a 3-connected graph (always the case for intersecting arrangements, only for some connected ones); switched to model 2."

/** The notice when model 1 is chosen. */
internal const val MODEL1_LEGACY_NOTICE = "Model 1 is the legacy view."

/** The notice after a load of [count] arrangements. */
internal fun setsNotice(count: Int) = "$count arrangements loaded: switch between them with < > at the top (PageUp / PageDown)."

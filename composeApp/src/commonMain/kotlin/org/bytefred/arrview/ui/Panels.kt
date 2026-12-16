package org.bytefred.arrview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.bytefred.arrview.core.ArrangementFamily
import org.bytefred.arrview.core.values
import kotlin.time.Duration.Companion.milliseconds

/** The row below the menu bar: the widget toggles and the status at the right. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolBar(state: AppState) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (w in Widget.entries) FilterChip(
            selected = w in state.openWidgets, onClick = { state.toggleWidget(w) },
            label = { Text(w.label) }, modifier = Modifier.testTag("widget-chip-${w.name}"),
        )
        // the members of a loaded file or example set (PoCoView's)
        if (state.arrangementSet.size > 1) {
            TextButton(onClick = { state.showSet(state.setIndex - 1) }, enabled = state.setIndex > 0, modifier = Modifier.testTag("set-previous")) { Text("<") }
            Text("${state.setIndex + 1} / ${state.arrangementSet.size}", Modifier.align(Alignment.CenterVertically).testTag("set-position"))
            TextButton(onClick = { state.showSet(state.setIndex + 1) }, enabled = state.setIndex < state.arrangementSet.size - 1, modifier = Modifier.testTag("set-next")) { Text(">") }
        }
        // a loaded family: its parameter n, stepped or typed, regenerates it (spec 2026-12-16)
        state.loadedFamily?.let { (f, n) -> FamilyStepper(state, f, n) }
        ToolbarStatus(state)
    }
}

/**
 * The n of the loaded family [f] in the toolbar (ktoy's compact field: "n:", −, the number, +): a
 * valid value loads the family at that n ([AppState.changeFamilyN], undoable) once it has stood for
 * [FAMILY_N_DELAY], so typing "35" does not load n = 3 first (and keeps the field's focus). Its values
 * only where it skips some (Blanc). The field follows a new n (undo, a load); it starts over for
 * another family and when "Save changes?" is canceled.
 */
@Composable
private fun FlowRowScope.FamilyStepper(state: AppState, f: ArrangementFamily, n: Int) {
    val values = f.values
    key(f.id, state.pendingLeave == null) {
        var wanted by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(wanted) {
            val v = wanted ?: return@LaunchedEffect
            delay(FAMILY_N_DELAY)
            wanted = null
            state.changeFamilyN(v)
        }
        NumberField(
            state, "n", n, f.minN..f.maxN, { wanted = it },
            Modifier.align(Alignment.CenterVertically).padding(horizontal = 4.dp), tag = "toolbar-family-n",
            allowed = if (values.size == f.maxN - f.minN + 1) null else values,
        )
    }
}

/** How long a typed or stepped family n stands before it is loaded. */
private val FAMILY_N_DELAY = 400.milliseconds

/**
 * The rest of the toolbar row: the name of the arrangement, n and the last message. One line with
 * ellipsis, so it never pushes the buttons away; when the row is full it wraps to a line of its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowScope.ToolbarStatus(state: AppState) {
    val status = state.status
    // pure info (it disappears after a few seconds) in green
    val info = status?.transient == true
    Text(
        buildAnnotatedString {
            // the papers' names with their sub- and superscripts (N_{6}^{tri})
            append(nameText(state.title))
            append("${STATUS_SEPARATOR}n = ${state.arrangement.n}")
            if (status != null) {
                append(STATUS_SEPARATOR)
                if (info) withStyle(SpanStyle(color = INFO_COLOR)) { append(nameText(status.text)) } else append(nameText(status.text))
            }
        },
        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).widthIn(min = STATUS_MIN_WIDTH).align(Alignment.CenterVertically).padding(horizontal = 4.dp).testTag("toolbar-status"),
    )
}

/** Between the parts of the toolbar status, as in PoCoView (the middle dot renders on the web too). */
const val STATUS_SEPARATOR = "  ·  "

private val INFO_COLOR = Color(0xFF1A7F37)

/** Less room than this left of the toolbar status in its row: it wraps to a line of its own. */
private val STATUS_MIN_WIDTH = 280.dp

/** Title row of a widget: its name and a close button. */
@Composable
fun WidgetHeader(state: AppState, w: Widget) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(w.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        TextButton(onClick = { state.toggleWidget(w) }, modifier = Modifier.testTag("widget-close-${w.name}")) {
            CloseCross(MaterialTheme.colorScheme.primary)
        }
    }
}

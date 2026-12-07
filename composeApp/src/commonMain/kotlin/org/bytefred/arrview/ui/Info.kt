package org.bytefred.arrview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/*
 * The info element of all of Manfred's apps (UI conventions, reference RotSysView's Info.kt): a small
 * circled "i" (18 dp, in primary, filled while open, a 32 dp touch target); a click expands the text
 * inline below in a surfaceVariant box, a second click folds it. Never a popover or a dialog. Test tags
 * `info-[tag]` (the icon) and `info-[tag]-text` (the expanded part).
 */

/**
 * A [label] with the info icon after it: a click shows [info] inline below. The explanations of the
 * GUI live here, so the widgets stay short.
 */
@Composable
fun InfoLabel(label: String, info: String, tag: String, style: TextStyle = MaterialTheme.typography.titleSmall, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = style)
            InfoIcon(tag, open) { open = !open }
        }
        if (open) InfoBox(tag) { InfoText(info) }
    }
}

/**
 * The expanded info: [content] in a rounded surfaceVariant box (test tag `info-[tag]-text`; its texts
 * merged, links stay separate clickable nodes).
 */
@Composable
fun InfoBox(tag: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().padding(vertical = 2.dp)
        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
        // a thin border: the box stands out on white panels and on the light gray dialogs alike
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp).semantics(mergeDescendants = true) {}.testTag("info-$tag-text"),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    content = content,
)

/** A plain info text (bodySmall). */
@Composable
fun InfoText(text: String) = Text(text, style = MaterialTheme.typography.bodySmall)

/** The "i" in a circle (a glyph in a drawn circle, no icon font), filled while [open]; [onClick] shows or hides its text. */
@Composable
fun InfoIcon(tag: String, open: Boolean, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    // a 32 dp target (fingers), the circle 18 dp
    Box(
        Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (open) "Less info" else "More info" }
            .testTag("info-$tag"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(18.dp).border(1.5.dp, color, CircleShape).then(if (open) Modifier.background(color, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text("i", color = if (open) MaterialTheme.colorScheme.onPrimary else color, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
        }
    }
}

/**
 * A [Text] only as wide as its longest line: when a title wraps (phones), what follows it in its row (the
 * "check needed" tag, the (i)) stays right after the text instead of being pushed to the far right.
 */
@Composable
fun TightText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
) {
    // the width of the longest line, while the text has more than one
    var lineWidth by remember(text) { mutableStateOf<Int?>(null) }
    Text(
        text,
        modifier.layout { measurable, constraints ->
            val p = measurable.measure(constraints)
            layout(lineWidth?.coerceAtMost(p.width) ?: p.width, p.height) { p.placeRelative(0, 0) }
        },
        style = style,
        fontWeight = fontWeight,
        onTextLayout = { r -> lineWidth = if (r.lineCount > 1) (0 until r.lineCount).maxOf { ceil(r.getLineRight(it)).toInt() } else null },
    )
}

/**
 * A name and its property tags in one row: both at their natural width when they fit; otherwise the tags
 * get at most 40 % and the name the rest (it wraps, as wide as its text). Neither squeezes the other
 * into a column on phones, and nothing wraps that fits.
 */
@Composable
fun NameAndTags(modifier: Modifier = Modifier, name: @Composable () -> Unit, tags: @Composable () -> Unit) {
    Layout({ name(); tags() }, modifier) { measurables, constraints ->
        val avail = constraints.maxWidth
        val loose = constraints.copy(minWidth = 0)
        val nameM = measurables[0]
        val tagsM = measurables.getOrNull(1)
        val tagsWant = tagsM?.maxIntrinsicWidth(constraints.maxHeight) ?: 0
        val fits = nameM.maxIntrinsicWidth(constraints.maxHeight) + tagsWant <= avail
        val tagsMax = if (fits) tagsWant else minOf(tagsWant, (avail * 0.4f).toInt())
        val tagsP = tagsM?.measure(loose.copy(maxWidth = tagsMax))
        val nameP = nameM.measure(loose.copy(maxWidth = (avail - (tagsP?.width ?: 0)).coerceAtLeast(0)))
        val h = maxOf(nameP.height, tagsP?.height ?: 0)
        layout(nameP.width + (tagsP?.width ?: 0), h) {
            nameP.placeRelative(0, (h - nameP.height) / 2)
            tagsP?.placeRelative(nameP.width, (h - tagsP.height) / 2)
        }
    }
}

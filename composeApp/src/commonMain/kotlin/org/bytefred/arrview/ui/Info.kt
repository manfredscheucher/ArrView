package org.bytefred.arrview.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A [label] with a small round "i" after it: a click shows [info] inline below (a second click hides
 * it; no popover, no dialog). The explanations of the GUI live here, so the widgets stay short. Test
 * tags `info-[tag]` and `info-[tag]-text`.
 */
@Composable
fun InfoLabel(label: String, info: String, tag: String, style: TextStyle = MaterialTheme.typography.titleSmall, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = style)
            InfoIcon(tag) { open = !open }
        }
        if (open) Text(
            info,
            Modifier.widthIn(max = INFO_WIDTH).padding(bottom = 4.dp).testTag("info-$tag-text"),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/** The "i" in a circle (a glyph in a drawn circle, no icon font); [onClick] shows or hides its text. */
@Composable
fun InfoIcon(tag: String, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    // a 32 dp target (fingers), the circle 18 dp
    Box(
        Modifier.size(32.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).testTag("info-$tag"),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(18.dp).border(1.5.dp, color, CircleShape), contentAlignment = Alignment.Center) {
            Text("i", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
        }
    }
}

/** An info text wraps at this width. */
private val INFO_WIDTH = 320.dp

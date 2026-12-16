package org.bytefred.arrview.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em

/** Size of a sub- or superscript relative to the text around it. */
private val SCRIPT_SIZE = 0.75.em

/**
 * [text] with the papers' names set as in the papers (spec 2026-12-16): `_{...}` lowered, `^{...}`
 * raised, both smaller, so `N_{6}^{c8:1}` reads N₆ with c8:1 above. Only the braced forms count, so
 * file names with underscores stay as they are. Used for the example labels in the Examples tree and
 * for the status line; the plain text (the semantics, what tests match) drops the markup: "N6c8:1".
 */
fun nameText(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        val c = text[i]
        val end = if ((c == '_' || c == '^') && text.getOrNull(i + 1) == '{') text.indexOf('}', i + 2) else -1
        if (end < 0) {
            append(c)
            i++
            continue
        }
        // shifts in the script's own size: closer than Compose's ±0.5, so N_{6}^{1} stays compact
        val shift = if (c == '_') BaselineShift(-0.2f) else BaselineShift(0.45f)
        withStyle(SpanStyle(fontSize = SCRIPT_SIZE, baselineShift = shift)) { append(text, i + 2, end) }
        i = end + 1
    }
}

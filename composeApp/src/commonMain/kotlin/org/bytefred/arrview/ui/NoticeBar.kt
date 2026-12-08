package org.bytefred.arrview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp

/**
 * A slim notice under the toolbar, full width (the reference bar of ksat-chess / RotSysView, UI
 * conventions 2026-12-06): one short [text], "Don't show again" (unless [onDontShowAgain] is null) and a
 * drawn close button. It blocks
 * nothing (no dialog for what is only information). The text is never cut; on a narrow screen the
 * buttons go below it. The buttons take no focus, so the keys keep working where they did. Test tags
 * `[tag]-bar`, `[tag]-text`, `[tag]-dont-show`, `[tag]-close`.
 */
@Composable
fun NoticeBar(text: AnnotatedString, onClose: () -> Unit, onDontShowAgain: (() -> Unit)?, tag: String = "notice") {
    Surface(Modifier.fillMaxWidth().testTag("$tag-bar"), color = MaterialTheme.colorScheme.tertiaryContainer) {
        BoxWithConstraints {
            val buttons = @Composable {
                if (onDontShowAgain != null) {
                    TextButton(onClick = onDontShowAgain, modifier = Modifier.focusProperties { canFocus = false }.testTag("$tag-dont-show")) {
                        Text("Don't show again")
                    }
                }
                TextButton(onClick = onClose, modifier = Modifier.focusProperties { canFocus = false }.testTag("$tag-close")) {
                    CloseCross(MaterialTheme.colorScheme.primary)
                }
            }
            val style = MaterialTheme.typography.bodyMedium
            if (maxWidth >= NARROW) {
                Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text, Modifier.weight(1f).testTag("$tag-text"), style = style)
                    buttons()
                }
            } else {
                // narrow: the whole text, the buttons below it on the right
                Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp)) {
                    Text(text, Modifier.padding(end = 8.dp).testTag("$tag-text"), style = style)
                    Row(Modifier.align(Alignment.End)) { buttons() }
                }
            }
        }
    }
}

/** [NoticeBar] with a plain text. */
@Composable
fun NoticeBar(text: String, onClose: () -> Unit, onDontShowAgain: (() -> Unit)?, tag: String = "notice") =
    NoticeBar(AnnotatedString(text), onClose, onDontShowAgain, tag)

/** Below this width the text gets the full width and the buttons go below it. */
private val NARROW = 600.dp

/** A drawn x (a text glyph such as U+2715 is missing in the web font: a box, and a font download attempt). */
@Composable
internal fun CloseCross(color: Color, size: Int = 12) {
    Canvas(Modifier.size(size.dp).semantics { contentDescription = "Close" }) {
        val w = 1.6.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(this.size.width, this.size.height), w, StrokeCap.Round)
        drawLine(color, Offset(this.size.width, 0f), Offset(0f, this.size.height), w, StrokeCap.Round)
    }
}

/**
 * The start notice (until 2026-12-06 the Welcome dialog, as RotSysView's and ksat-chess's): what to
 * do, where the examples are, and the links "Feedback" (mail) and "Source" (the repository).
 */
@Composable
internal fun welcomeNotice(): AnnotatedString {
    val uri = LocalUriHandler.current
    val links = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    return buildAnnotatedString {
        append(WELCOME_TEXT)
        withLink(LinkAnnotation.Clickable("feedback", links) { openUriSafely(uri, feedbackMailto()) }) { append("Feedback") }
        append(" welcome · ")
        withLink(LinkAnnotation.Clickable("source", links) { openUriSafely(uri, CODE_URL) }) { append("Source") }
    }
}

/** The notice that model 1 cannot show the arrangement (Manfred's wording). */
internal const val MODEL1_NOTICE =
    "Model 1 needs a 3-connected graph (always the case for intersecting arrangements, only for some connected ones); switched to model 2."

/** The notice when model 1 is chosen. */
internal const val MODEL1_LEGACY_NOTICE = "Model 1 is the legacy view."

/** The notice after a load of [count] arrangements. */
internal fun setsNotice(count: Int) = "$count arrangements loaded: switch between them with < > at the top (PageUp / PageDown)."

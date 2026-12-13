package org.bytefred.arrview.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

/** Inner padding left and right of the number in a number field. */
private val FIELD_PADDING = 6.dp

/** Height of the field and of its −/+ buttons, the same in all apps (Material's OutlinedTextField is 56 dp). */
internal val FIELD_HEIGHT = 40.dp

/**
 * A compact integer input, the reference of all apps (PoCoView's NumberField, after ktoy's
 * StepsPerSecInput): "label:", "−", a low field with a 1 dp gray border as high as the buttons and
 * as wide as the longest value in [range], "+". The field keeps what the user types (a local buffer,
 * so a half-typed or cleared value is not overwritten); only values in [range] reach [onValue]. The
 * border turns red while the text is not a number in [range]. The buttons change the value by 1,
 * clamped to [range]. [onValid] gets whether the text is a valid value after every edit (a dialog
 * can then turn its action off). In a narrow row the label wraps; the buttons and the field keep their size.
 *
 * [allowed] (if given) are the only valid values in [range]; the buttons then step to the next of them.
 *
 * An empty [label] shows no label (the context says what the number is, e.g. "− 3 + of 8").
 *
 * Test tags: [tag] on the field (default "number-<label>"), "[tag]-minus"/"-plus" on the buttons.
 */
@Composable
fun NumberField(
    state: AppState, label: String, value: Int, range: IntRange, onValue: (Int) -> Unit,
    modifier: Modifier = Modifier, onValid: (Boolean) -> Unit = {}, tag: String = "number-$label", allowed: List<Int>? = null,
) {
    fun ok(n: Int?) = n != null && n in range && (allowed == null || n in allowed)
    var text by remember { mutableStateOf(value.toString()) }
    // a −/+ click or a change from outside: show the new value (typing does not fight itself)
    LaunchedEffect(value) { if (text.toIntOrNull() != value) text = value.toString() }
    val digits = maxOf(range.first.toString().length, range.last.toString().length)
    val parsed = text.toIntOrNull()
    val valid = ok(parsed)
    fun edit(v: String) {
        text = v.filterIndexed { i, c -> c.isDigit() || (c == '-' && i == 0 && range.first < 0) }.take(digits)
        val n = text.toIntOrNull()
        val good = ok(n)
        if (good) onValue(n!!)
        onValid(good)
    }
    fun step(by: Int) {
        val from = parsed ?: value
        val v = if (allowed != null) {
            (if (by > 0) allowed.firstOrNull { it > from } else allowed.lastOrNull { it < from }) ?: from
        } else (from.toLong() + by).coerceIn(range.first.toLong(), range.last.toLong()).toInt()
        text = v.toString()
        onValue(v)
        onValid(true)
    }
    val current = parsed ?: value
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        // the label gives way (wraps) when the row is narrow, not the "+" button
        if (label.isNotEmpty()) Text("$label:", Modifier.weight(1f, fill = false).padding(end = 2.dp), style = MaterialTheme.typography.bodyMedium)
        StepButton("−", current > (allowed?.first() ?: range.first), "$tag-minus") { step(-1) }
        NumberBox(state, text, ::edit, digits, invalid = !valid, tag = tag)
        StepButton("+", current < (allowed?.last() ?: range.last), "$tag-plus") { step(1) }
    }
}

/** A "−"/"+" button of a [NumberField], as high as the field (PoCoView's: the default round shape). */
@Composable
private fun StepButton(label: String, enabled: Boolean, tag: String, onClick: () -> Unit) = OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    contentPadding = PaddingValues(0.dp),
    modifier = Modifier.size(FIELD_HEIGHT).testTag(tag),
) { Text(label) }

/** The low bordered field (ktoy's NumberField): [chars] digits wide, red border when [invalid]. */
@Composable
private fun NumberBox(state: AppState, text: String, onText: (String) -> Unit, chars: Int, invalid: Boolean, tag: String) {
    val measurer = rememberTextMeasurer()
    val style = MonoStyle.copy(color = MaterialTheme.colorScheme.onSurface)
    val textPx = remember(chars, style) { measurer.measure("0".repeat(chars), style).size.width }
    // + 2 dp for the cursor after the last digit
    val width = with(LocalDensity.current) { textPx.toDp() } + FIELD_PADDING * 2 + 2.dp
    BasicTextField(
        value = text,
        onValueChange = onText,
        singleLine = true,
        textStyle = style,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.width(width).height(FIELD_HEIGHT).testTag(tag).textFocus(state),
        // the text centered vertically instead of fixed padding, so a larger font scale does not clip it
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxSize()
                    .border(1.dp, if (invalid) MaterialTheme.colorScheme.error else FIELD_BORDER, RoundedCornerShape(4.dp))
                    .padding(horizontal = FIELD_PADDING),
                contentAlignment = Alignment.CenterStart,
            ) { inner() }
        },
    )
}

/** ktoy's field border. */
private val FIELD_BORDER = Color(0xFF888888)

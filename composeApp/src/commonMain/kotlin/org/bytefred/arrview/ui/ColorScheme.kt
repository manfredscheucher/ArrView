package org.bytefred.arrview.ui

import androidx.compose.ui.graphics.Color
import org.bytefred.arrview.core.ColorPalette
import org.bytefred.arrview.core.incrementalColor

/**
 * The colors of the circles (Settings widget). Incremental, the default (Manfred, 2026-12-04),
 * colors by the circle's color slot ([incrementalColor]), so a circle keeps its color when others
 * come or go. Standard is ArrView's fixed list; rainbow and rainbow2 are OKLCH schemes computed
 * from n ([ColorPalette.color] with count = n, index = circle).
 */
enum class ColorScheme(val label: String, private val palette: ColorPalette?) {
    INCREMENTAL("Incremental", null),
    STANDARD("Standard", null),
    RAINBOW("rainbow", ColorPalette.RAINBOW),
    RAINBOW2("rainbow2", ColorPalette.RAINBOW2),
    ;

    /** The color of circle [c] of [n] with color slot [slot] (only Incremental uses the slot). */
    fun color(c: Int, n: Int, slot: Int = c): Color = when {
        this == INCREMENTAL -> Color(incrementalColor(slot).toInt())
        palette != null -> Color(palette.color(n, c).toInt())
        else -> STANDARD_COLORS[c % STANDARD_COLORS.size]
    }

    /**
     * The color of circle [c] of [n] whose slot is `slots[c]`; [slots] belongs to another
     * arrangement if its size is not [n] (a drawing that still shows the previous one), then c is the slot.
     */
    fun color(c: Int, n: Int, slots: List<Int>): Color = color(c, n, slots.takeIf { it.size == n }?.getOrNull(c) ?: c)

    companion object {
        val DEFAULT = INCREMENTAL
    }
}

/** The Standard colors (circle i gets color i mod size). */
private val STANDARD_COLORS = listOf(
    Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFFB8C00), Color(0xFF8E24AA),
    Color(0xFF00ACC1), Color(0xFF6D4C41), Color(0xFFD81B60), Color(0xFF7CB342), Color(0xFF3949AB),
    Color(0xFFFFB300), Color(0xFF546E7A),
)

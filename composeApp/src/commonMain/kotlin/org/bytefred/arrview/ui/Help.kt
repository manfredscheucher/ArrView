package org.bytefred.arrview.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.LOAD_EXTENSIONS
import org.bytefred.arrview.core.LayoutSettings
import org.bytefred.arrview.core.PSEUDOCIRCLES_WEBSITE

/** The Help menu's pages, in menu order (About has its own dialog). */
enum class HelpPage(val title: String) {
    GENERAL("General"),
    VISUALIZATION("Visualization"),
    WIDGETS("Widgets"),
    FORMATS("Formats"),
    SHORTCUTS("Keyboard shortcuts"),
    FURTHER_READING("Further reading"),
}

/**
 * One Help page in a [BigDialog]: plain paragraphs; the shortcuts page lists the keys in bold, the
 * Visualization page has the figures of the three graphs (in the colors of [scheme]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HelpDialog(page: HelpPage, scheme: ColorScheme, onDismiss: () -> Unit) {
    BigDialog(page.title, onDismiss, buttons = { TextButton(onClick = onDismiss) { Text("OK") } }) {
        val vScroll = rememberScrollState()
        ScrollbarBox(vScroll, Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.verticalScroll(vScroll).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (page == HelpPage.SHORTCUTS) 4.dp else 12.dp),
            ) {
                if (page == HelpPage.SHORTCUTS) {
                    for ((key, action) in SHORTCUTS) KeyLine(key, action)
                    Paragraph(SHORTCUTS_NOTE)
                } else if (page == HelpPage.VISUALIZATION) {
                    Paragraph(VISUALIZATION_INTRO)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (kind in GraphKind.entries) Column(Modifier.width(FIGURE_SIZE)) {
                            Text(kind.title, style = MaterialTheme.typography.titleSmall)
                            GraphFigure(kind, scheme)
                            Text(kind.caption, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    for (text in VISUALIZATION_TEXT) Paragraph(text)
                } else if (page == HelpPage.FURTHER_READING) {
                    for ((line, url) in FURTHER_READING) ReadingLine(line, url, MaterialTheme.typography.bodyLarge)
                } else {
                    for (text in helpText(page)) Paragraph(text)
                }
            }
        }
    }
}

/** The paragraphs of [page] as plain text (the shortcuts page: "key: action" per key). */
internal fun helpText(page: HelpPage): List<String> = when (page) {
    HelpPage.GENERAL -> GENERAL_TEXT
    HelpPage.VISUALIZATION -> listOf(VISUALIZATION_INTRO) + GraphKind.entries.map { "${it.title}: ${it.caption}" } +
        VISUALIZATION_TEXT
    HelpPage.WIDGETS -> WIDGETS_TEXT
    HelpPage.FORMATS -> FORMATS_TEXT
    HelpPage.SHORTCUTS -> SHORTCUTS.map { (key, action) -> "$key: $action" } + SHORTCUTS_NOTE
    HelpPage.FURTHER_READING -> FURTHER_READING.map { it.first }
}

/** Help > Further reading: one line per link ("name: description", url; the name is the link). */
internal val FURTHER_READING = listOf(
    "Pseudocircles website: data, formats" to PSEUDOCIRCLES_WEBSITE,
    "Felsner, Scheucher: Arrangements of pseudocircles: triangles and drawings" to "https://arxiv.org/abs/1708.06449",
    "Felsner, Scheucher: Arrangements of pseudocircles: on circularizability" to "https://arxiv.org/abs/1712.02149",
    // the other sources of the examples and families (behind their "i"), one line each
    "Felsner, Roch, Scheucher: Arrangements of pseudocircles: on digons and triangles" to "https://arxiv.org/abs/2208.12110",
    "Füredi, Palásti: Arrangements of lines with a large number of triangles" to "https://doi.org/10.1090/S0002-9939-1984-0760946-2",
    "Blanc: The best polynomial bounds for the number of triangles in a simple arrangement of n pseudo-lines" to
        "https://arxiv.org/abs/0801.2845",
    "Ackerman et al.: The maximum number of digons formed by pairwise intersecting pseudocircles" to
        "https://doi.org/10.4230/LIPIcs.SoCG.2025.2",
    "Chiu et al.: Coloring circle arrangements" to "https://arxiv.org/abs/2205.08181",
    "Koester: Note to a problem of T. Gallai and G. A. Dirac" to "https://doi.org/10.1007/BF02579365",
    "Edelsbrunner, Ramos: Inclusion-exclusion complexes for pseudodisk collections" to "https://doi.org/10.1007/PL00009295",
    "Ringel: Teilungen der Ebene durch Geraden oder topologische Geraden" to "https://doi.org/10.1007/BF01166556",
    "Linhart, Ortner: On the combinatorial structure of arrangements of oriented pseudocircles" to
        "https://www.combinatorics.org/ojs/index.php/eljc/article/view/v11i1r30",
)

@Composable
private fun Paragraph(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

/** A shortcut: the key in bold, then what it does. */
@Composable
private fun KeyLine(key: String, action: String) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(key) }
            append(": $action")
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** What arrangements of pseudocircles are (the first Help paragraph). */
internal const val PSEUDOCIRCLES_INTRO = "ArrView is a viewer for arrangements of pseudocircles: simple closed curves where every " +
    "two curves meet at most twice and cross at each meeting point. The curves need not be circles, hence " +
    "\"pseudo\"; only the combinatorics counts."

/**
 * The welcome notice's text before its links: one short line (UI conventions 2026-12-06; until then
 * the Welcome dialog with [PSEUDOCIRCLES_INTRO], which stays in Help > General).
 */
internal const val WELCOME_TEXT = "Arrangements of pseudocircles: load one under Arrangement > Examples, click faces to flip " +
    "a triangle, collapse or create a digon. "

private val GENERAL_TEXT = listOf(
    "$PSEUDOCIRCLES_INTRO ArrView shows connected arrangements: the union of the curves is connected. " +
        "Triangles are filled light orange, digons light blue.",
    "Click a triangle to flip it, a digon to collapse it. Click a face where two non-crossing circles both " +
        "have a side to create a digon; if there are several ways, a menu lists them. A \"!\" appears in the face " +
        "under the mouse when a click does something there; for the outer face it appears in a corner of the canvas. " +
        "The Edit menu has Undo and Redo; Make outer face can be undone like a flip.",
    "In menus a face is written as the circles of its sides in order around it, for example 1 2 1 3. A star " +
        "marks the two sides a digon create pushes together. Pointing at a menu entry highlights its face in " +
        "yellow and those two sides in orange.",
    "Right-click a face for its menu: Flip triangle, Collapse digon, Create digon, Make outer face. On a Mac use " +
        "Ctrl+click, on touch screens long press. Drag to pan, zoom with the wheel or by pinching.",
    "Right-click an arc, the piece of a circle between two crossings, for Insert pseudocircle here and Remove " +
        "circle i. Remove is grayed out if the rest would fall apart or only one circle would be left.",
    "For great pseudocircles the arc menu of circle i also has View arrangement of pseudolines: circle i becomes " +
        "the line at infinity, the other circles are drawn as pseudolines on one side of it, its 2n - 2 crossings " +
        "form a regular polygon. Back to pseudocircles or Esc returns.",
    "View > Sphere (3D) shows any arrangement on a sphere, the back side faint. Drag to rotate, wheel or pinch " +
        "to zoom, arrow keys turn it, 0 resets. It stays on while you load or step through examples; Back to " +
        "plane or Esc returns.",
    "Insert pseudocircle here starts insert mode. Click a pulsing orange arc piece to cross it. When an orange " +
        "ring pulses at the start point, click it to close the new circle. Undo step, Backspace or Ctrl+Z take " +
        "back a step; Cancel or Esc leave without a change.",
    "The drawing is model 2 by default, see Help > Visualization.",
    "Arrangement menu: Examples… lists the bundled arrangements by property. Families, at the top, generates " +
        "a construction for the n you choose. Load opens the selected entry at its first arrangement; < and > in the " +
        "toolbar or PageUp and PageDown step through its arrangements, and for a family the toolbar's n field changes n. " +
        "Blanc's family is offered for n = 4, 6, 10, 16, 18, 22, 24, 28, 30, 34, 42 (his construction up to the cap 42), " +
        "the n field skips the others " +
        "(Literature: Blanc 2011, The best polynomial bounds for the number of triangles in a simple arrangement of n pseudo-lines). " +
        "The (i) of an entry says what it is and lists its literature. Import… reads pasted text, Export… gives text to copy. " +
        "Open file… and Save file… read and write files, Export SVG… saves the picture.",
    "In the browser the address bar links to the loaded example (?example=...); opening that link shows it again.",
    "Before an unsaved arrangement is replaced, or the desktop app is closed, ArrView asks whether to save it.",
)

private const val VISUALIZATION_INTRO = "ArrView draws an arrangement as a plane embedding of one of its graphs. " +
    "The figures show the three graphs of the start example, the digon-free arrangement of 6 pseudocircles " +
    "with 8 triangles."

private val VISUALIZATION_TEXT = listOf(
    "Model 2, the default, embeds the primal-dual graph; each circle is a B-spline through its crossing and arc " +
        "vertices. It works for every connected arrangement and draws digons as regions.",
    "Model 1, the legacy drawing, embeds the primal graph; each circle is a B-spline through its crossings, and a " +
        "digon's two circles touch at a blue dot. It needs a 3-connected graph, with a digon's two arcs as one " +
        "edge: always the case for intersecting arrangements of at least 3 circles, only for some connected ones. " +
        "Otherwise, or if the drawing fails, ArrView switches to model 2.",
    "Both are iterated weighted Tutte embeddings: each edge weight grows with the edge's length and the areas of " +
        "its two faces, up to Max. iterations times, set in the Settings widget. The outer face is a regular " +
        "polygon, by default the face with the most symmetries.",
    "Papers: Help > Further reading.",
)

private val WIDGETS_TEXT = listOf(
    "The toolbar and the View menu show and hide the widgets. View > Layout: auto puts them next to the canvas " +
        "in a wide window and below it in a narrow one, portrait always below, landscape always next to it. " +
        "Opening more than Max. widgets closes the least recently clicked one. Widgets, layout and settings are " +
        "remembered.",
    "Properties: n, the numbers of crossings and faces, the p-vector (pk faces with k sides), the pairs of " +
        "circles that do not cross, the Krupp and NonKrupp triples, and the symmetries (the maps of the arrangement " +
        "on the sphere onto itself, rotations and mirrored ones). Intersecting: every two circles cross. " +
        "Digon-free: no digon. Pseudo great circles: intersecting and every triple a Krupp. Cylindrical: two " +
        "faces are separated by every circle.",
    "Encoding: the sequences and the model 1 and model 2 sparse6 strings, see Help > Formats. Edit one and press " +
        "Apply; invalid input is rejected with the reason. Revert restores the text, Copy copies it. The model 1 " +
        "string exists only for intersecting arrangements.",
    "Intersections: the intersection graph, an edge where two circles cross. A dashed edge: the two circles do " +
        "not cross but can create a digon. A yellow stripe marks every pair that can create or collapse a digon, " +
        "stronger with several ways; click it to do it. Below the graph: possible digon creates (3): 1 3 (x2), " +
        "2 4, 2 5. (x2) marks a pair with 2 ways. The entries are links: a click does what a click on the pair " +
        "in the graph does.",
    "Triangles: the triangle hypergraph, a transparent triangle for every triple of circles that bounds a " +
        "triangle face. A triple with two or more triangle faces is twice as strong. Click a triangle to flip it. " +
        "Below it: possible triangle flips (3): 1 2 3 (x2), 1 2 4, 3 4 6; click an entry to flip it.",
    "Settings: Display: the color scheme and the line width, default ${AppState.DEFAULT_LINE_WIDTH.toInt()} px; " +
        "Export SVG… uses both. ${ColorScheme.DEFAULT.label}, the default, halves the gaps on the color wheel; " +
        "${ColorScheme.STANDARD.label} has 12 fixed colors; ${ColorScheme.RAINBOW.label} and " +
        "${ColorScheme.RAINBOW2.label} depend on n. Widgets: Max. widgets, default ${AppState.DEFAULT_MAX_WIDGETS}. " +
        "Layout, for the drawing only: Visualization, default \"${DrawModel.MODEL2.option}\", and Max. iterations, " +
        "default ${LayoutSettings().maxIterations}. Reset to defaults resets everything in the widget.",
)

private val FORMATS_TEXT = listOf(
    "Sequences: {1: [2, -2, 3, -3], 2: [...], ...}. List i has the crossings along circle i in its orientation: " +
        "+j where circle j crosses it from right to left, -j from left to right. So +j in list i and -i in list j " +
        "are the same crossing.",
    "Model 1 sparse6: the dual graph of an intersecting arrangement, a vertex per face and an edge per arc, in " +
        "nauty's sparse6 format.",
    "Model 2 sparse6: the primal-dual graph, a vertex per crossing, arc and face, plus a leaf at every face " +
        "vertex. It works for every connected arrangement. The older encoding with marker hubs is read too.",
    "The published data (Further reading) uses both; ArrView may number the vertices differently.",
    "Save file… writes JSON {\"name\": ..., \"n\": ..., \"sequences\": [[...], ...]}, list i for circle i, or " +
        "the sequences as text. Open file… and Import… read both, JSON also with \"mod1s6\" or \"mod2s6\", " +
        "and sparse6 lines.",
    "Open file… accepts " + LOAD_EXTENSIONS.dropLast(1).joinToString(", ") { ".$it" } +
        " and .${LOAD_EXTENSIONS.last()} files.",
    "A file with several arrangements is shown one at a time: < and > or PageUp and PageDown step through it. " +
        "Save file… writes all of them.",
)

/** The keyboard shortcuts page: key and action (doc/USER_GUIDE.md has the same list). */
private val SHORTCUTS = listOf(
    "Esc" to "close the open menu; in insert mode cancel the new circle; leave the sphere or pseudoline view",
    "Ctrl+O" to "open a file",
    "Ctrl+S" to "save to a file",
    "Ctrl+Z" to "undo",
    "Backspace" to "in insert mode undo the last step",
    "Ctrl+Shift+Z or Ctrl+Y" to "redo",
    "+ / -" to "zoom in / out",
    "Home or 0" to "fit",
    "Arrow keys" to "turn the sphere",
    "PageUp or ," to "previous arrangement of a file or example entry",
    "PageDown or ." to "next arrangement of a file or example entry",
    "Mouse" to "click a face to flip, collapse or create; right-click or long press a face or arc for its menu; " +
        "drag to pan (on the sphere: to rotate); wheel or pinch to zoom",
)

private const val SHORTCUTS_NOTE = "On a Mac, Cmd works like Ctrl and Ctrl+click like a right-click. While you " +
    "type in a field or a menu is open, only Esc, Ctrl+O and Ctrl+S work."

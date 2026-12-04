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

/** The Help menu's pages, in menu order (About has its own dialog). */
enum class HelpPage(val title: String) {
    GENERAL("General"),
    VISUALIZATION("Visualization"),
    WIDGETS("Widgets"),
    FORMATS("Formats"),
    SHORTCUTS("Keyboard shortcuts"),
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
                    for (paper in VISUALIZATION_REFERENCES) Text(paper, style = MaterialTheme.typography.bodySmall)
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
        VISUALIZATION_TEXT + VISUALIZATION_REFERENCES
    HelpPage.WIDGETS -> WIDGETS_TEXT
    HelpPage.FORMATS -> FORMATS_TEXT
    HelpPage.SHORTCUTS -> SHORTCUTS.map { (key, action) -> "$key: $action" } + SHORTCUTS_NOTE
}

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

/** What arrangements of pseudocircles are (Welcome dialog and the first Help paragraph). */
internal const val PSEUDOCIRCLES_INTRO = "ArrView is a viewer for arrangements of pseudocircles: simple closed curves where every " +
    "two curves meet at most twice and cross at each meeting point. The curves need not be circles, hence " +
    "\"pseudo\"; only the combinatorics counts."

/** The Welcome dialog's text (Manfred's wording). */
internal const val WELCOME_TEXT = "$PSEUDOCIRCLES_INTRO Change an arrangement by clicking faces: flip a triangle, " +
    "collapse or create a digon, and explore and visualize its combinatorial properties."

private val GENERAL_TEXT = listOf(
    "$PSEUDOCIRCLES_INTRO ArrView shows connected arrangements: the union of the curves is connected. " +
        "Triangles are filled light orange, digons light blue.",
    "Click a triangle to flip it. Click a digon to collapse it; this is refused if the arrangement would fall " +
        "apart. Click a face where two non-crossing circles both have a side to create a digon. If there are " +
        "several ways, a menu lists them. A star marks the two sides that are pushed together. The outer face " +
        "works the same. A \"!\" appears in the face under the mouse when a click does something there; for the " +
        "outer face it appears in a corner of the canvas. The Edit menu has Undo and Redo; Make outer face can be " +
        "undone like a flip.",
    "In menus a face is written as the circles of its sides in order around it, for example 1 2 1 3. " +
        "Pointing at a menu entry highlights its face in yellow, the outer face by its boundary. For a digon " +
        "create, its two sides are orange.",
    "Right-click a face for its menu; on a Mac Ctrl+click, on touch screens long press. It offers what applies: Flip triangle, " +
        "Collapse digon, one Create digon entry per pair of circles that can create a digon there, with a submenu " +
        "if there are several ways, and Make outer face, which draws that face around the rest. Drag to pan, zoom " +
        "with the wheel or by pinching.",
    "Right-click an arc of a circle, the piece between two crossings, for the circle menu: Insert pseudocircle " +
        "here and Remove circle i. Remove is grayed out if the rest would fall apart or only one circle would be " +
        "left; the other circles keep their colors.",
    "Insert pseudocircle here starts insert mode: a bar above the canvas says what to do, the new curve is " +
        "drawn in its color from where the arc was right-clicked, and the arc pieces it can cross next pulse in " +
        "orange. Click one to cross it there; at the " +
        "start both faces next to the arc are open. When the curve can come back, an orange ring pulses around " +
        "its start point: click it to close, and the new circle is added as the last one. Only moves after which " +
        "the curve can still be closed are offered. Undo step, Backspace or Ctrl+Z take back a step, Cancel or " +
        "Esc leave without a change; other edits wait until then.",
    "Where there are several ways to create a digon of circles i and j, they are listed along circle i, the " +
        "smaller number, in the order of its sequence, then along circle j.",
    "The drawing is model 2 by default. Model 1, the legacy drawing, is chosen under Visualization in the " +
        "Settings widget and shows intersecting arrangements only. Help > Visualization explains both.",
    "In the Arrangement menu, Examples... lists the bundled arrangements in supergroups and their groups. The " +
        "supergroups are Database, Combinatorial properties, Non-circularizable and Constructions; an open " +
        "supergroup or group says what it is. A selected entry shows its description, then its sources. " +
        "Families, below the supergroups, generates a construction for the n you choose. Load opens the whole " +
        "entry at the chosen arrangement: < and > in the toolbar or PageUp and PageDown step through it. " +
        "Import... reads pasted text and Export... gives the text to copy. Open file... and Save file... read and " +
        "write files, Export SVG... saves the picture.",
    "If the arrangement has changed since it was loaded or saved, ArrView asks whether to save it before " +
        "it replaces it. On the desktop, closing the app asks too. An unapplied edit in the Encoding widget is " +
        "never saved, only discarded.",
)

private const val VISUALIZATION_INTRO = "ArrView draws an arrangement as a plane embedding of one of its graphs. " +
    "The figures show the three graphs of the start example n6-digonfree-nonr-8-triangles over its model 2 curves."

private val VISUALIZATION_TEXT = listOf(
    "Model 1, the legacy drawing, is the iterated weighted Tutte embedding of the primal graph; each circle is a " +
        "B-spline through its crossings. The Tutte embedding needs a 3-connected graph, so model 1 shows only " +
        "intersecting arrangements of at least 3 circles, where every two circles cross. The two arcs of a digon " +
        "are one edge there: the two circles touch along a short piece, marked by a blue dot.",
    "Model 2, the default, is the same on the primal-dual graph; each circle is a B-spline through its crossing " +
        "and arc vertices. It works for every connected arrangement and draws digons as regions.",
    "Iterated: the first embedding has equal edge weights; then each edge weight grows with the edge's length " +
        "and the areas of its two faces, and the graph is embedded again, up to Max. iterations times, set in the " +
        "Settings widget. The outer face is a regular polygon. By default it is the face with the most symmetries, " +
        "of those the one with the most sides, which gives a rounder drawing.",
    "References:",
)

private val VISUALIZATION_REFERENCES = PAPERS.take(2) +
    "The information page of the pseudocircles website on models and formats. The website is linked in " +
    "Help > About ArrView."

private val WIDGETS_TEXT = listOf(
    "Widgets are columns next to the canvas or below it. The toolbar and the View menu show and hide them. " +
        "Layout in the View menu says where they go: auto puts them next to the canvas in a wide window and " +
        "below it in a narrow one, portrait always below, landscape always next to it. By default at most " +
        "${AppState.DEFAULT_MAX_WIDGETS} are open, see Max. widgets in the Settings widget; opening another one " +
        "closes the one you clicked least recently. The open widgets, the divider positions, the layout and the " +
        "settings are remembered for the next start.",
    "Properties: n, the numbers of crossings and faces, the p-vector, where pk is the number of faces with k " +
        "sides, so p2 counts the digons and p3 the triangles, the pairs of circles that do not cross, the classes " +
        "and how many triples of pairwise crossing circles are Krupp or NonKrupp. Intersecting: every two circles " +
        "cross. Digon-free: no digon. Pseudo great circles: intersecting and every triple a Krupp. Cylindrical: " +
        "two faces are separated by every circle.",
    "Encoding: the sequences, the model 1 and the model 2 sparse6 string, see Help > Formats; the i icon next " +
        "to each says what it encodes. Edit one and press Apply; ArrView checks the conditions of Linhart and " +
        "Ortner and says why invalid input is rejected. Revert brings back the current text, Copy puts a sparse6 " +
        "string on the clipboard. Model 1 exists only for intersecting arrangements.",
    "Intersections: the intersection graph, the circles as vertices 1 to n in their colors, an edge where two " +
        "circles cross. A dashed edge: the two circles do not cross but can create a digon. A yellow stripe marks " +
        "every pair that can create or collapse a digon, twice as strong if there are several ways; click it to " +
        "do it. If there are several ways, a menu lists them by face. " +
        "Below the graph: the possible digon creates and collapses, e.g. possible digon creates (3): 1 3 (x2), " +
        "2 4, 2 5. (x2) marks a pair with 2 ways. The entries are links: a click does what a click on the pair " +
        "in the graph does, and pointing at one highlights the pair and its faces.",
    "Triangles: the triangle hypergraph, the same vertices, and a transparent triangle for every triple of " +
        "circles that bounds a triangle face, so overlapping triangles add up to darker areas. A triple with two " +
        "or more triangle faces is twice as strong. Click a triangle to flip it. If its triple has several " +
        "triangle faces or several triangles are under the mouse, a menu lists the faces, with a submenu per " +
        "triple if there are several triples. A " +
        "triple is always written ascending, as in the menu title Flip a triangle of 1 2 3; the entries are the " +
        "faces in their own order around, e.g. 1 3 2. Below it: the possible triangle flips, e.g. possible " +
        "triangle flips (3): 1 2 3 (x2), 1 2 4, 3 4 6; click an entry to flip it, with a menu if there are " +
        "several triangles; pointing at one highlights the triple and its faces.",
    "Settings: three groups, Display, Widgets and Layout. Display: the color scheme of the circles and the line " +
        "width, default ${AppState.DEFAULT_LINE_WIDTH.toInt()} px; Export SVG... uses both. The schemes are " +
        ColorScheme.entries.dropLast(1).joinToString(", ") { it.label } + " and ${ColorScheme.entries.last().label}; " +
        "${ColorScheme.DEFAULT.label}, the default, takes the hues by halving the gaps on the color wheel, " +
        "independent of n; " +
        "${ColorScheme.STANDARD.label} is a fixed list of 12 colors; ${ColorScheme.RAINBOW.label} and " +
        "${ColorScheme.RAINBOW2.label} are computed from n. The scheme colors the curves, their numbers " +
        "and the vertices of the graph views. Widgets: Max. widgets, default ${AppState.DEFAULT_MAX_WIDGETS}. The " +
        "Layout group is about the drawing only, not the Layout of the View menu: Visualization, default " +
        "\"${DrawModel.MODEL2.option}\", see Help > Visualization, and Max. iterations, default " +
        "${LayoutSettings().maxIterations}. Reset to defaults resets everything in the widget.",
)

private val FORMATS_TEXT = listOf(
    "Sequences: {1: [2, -2, 3, -3], 2: [...], ...}. List i has the crossings of circle i in the order of " +
        "its orientation: +j where circle j crosses from the right of circle i to its left, -j where it " +
        "crosses from left to right. So +j in list i and -i in list j are the same crossing.",
    "Model 1 sparse6: the dual graph of an intersecting arrangement, with a vertex per face and an edge per arc " +
        "between two crossings, in the sparse6 format of nauty.",
    "Model 2 sparse6: the primal-dual graph, with a vertex per crossing, arc and face and an edge from every arc " +
        "to its two crossings and two faces, plus a leaf at every face vertex, so faces can be told apart. It " +
        "works for every connected arrangement. The older encoding with marker hubs is read too.",
    "Both are the formats of the pseudocircles website, linked in Help > About ArrView. ArrView may number the " +
        "vertices differently, so its strings describe the same arrangements but need not be equal to the " +
        "website's.",
    "Save file... writes JSON {\"name\": ..., \"n\": ..., \"sequences\": [[...], ...]}, list i for circle i, plus " +
        "\"crossingColors\" if the crossings are colored, or the sequences as text. Open file... and Import... read " +
        "both, JSON also with \"mod1s6\" or \"mod2s6\" instead of \"sequences\", and plain sparse6 lines, model 1 " +
        "or model 2.",
    "Open file... accepts " + LOAD_EXTENSIONS.dropLast(1).joinToString(", ") { ".$it" } +
        " and .${LOAD_EXTENSIONS.last()} files.",
    "A file with several arrangements, for example one sparse6 string per line or a JSON object with " +
        "\"arrangements\" like the example files, is shown one arrangement at a time: < and > in the toolbar or " +
        "PageUp and PageDown step through it, and Save file... writes all of them.",
)

/** The keyboard shortcuts page: key and action (doc/USER_GUIDE.md has the same list). */
private val SHORTCUTS = listOf(
    "Esc" to "close the open menu; in insert mode cancel the new circle",
    "Ctrl+O" to "open a file",
    "Ctrl+S" to "save to a file",
    "Ctrl+Z" to "undo",
    "Backspace" to "in insert mode undo the last step",
    "Ctrl+Shift+Z or Ctrl+Y" to "redo",
    "+ / -" to "zoom in / out",
    "Home or 0" to "fit",
    "PageUp or ," to "previous arrangement of a file or example entry",
    "PageDown or ." to "next arrangement of a file or example entry",
    "Mouse" to "click a triangle to flip it, a digon to collapse it, a face to create a digon, right-click a face " +
        "or an arc, or long press it on touch screens, for its menu, in insert mode click a highlighted arc piece, " +
        "drag to pan, wheel or pinch to zoom",
)

private const val SHORTCUTS_NOTE = "On a Mac, Cmd works like Ctrl and Ctrl+click like a right-click. The keys " +
    "do nothing while you type in a field or a menu is open; Esc, Ctrl+O and Ctrl+S still work."

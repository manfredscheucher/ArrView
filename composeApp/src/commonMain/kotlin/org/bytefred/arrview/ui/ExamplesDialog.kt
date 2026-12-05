package org.bytefred.arrview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bytefred.arrview.core.ArrangementFamily
import org.bytefred.arrview.core.ExampleGroup
import org.bytefred.arrview.core.ExampleSet
import org.bytefred.arrview.core.ExampleSupergroup
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.FAMILIES

/** What is selected in the Examples dialog: a bundled set or a family (generated with n), as PoCoView's. */
sealed interface ExampleChoice {
    data class Single(val set: ExampleSet) : ExampleChoice
    data class Family(val family: ArrangementFamily) : ExampleChoice
}

/**
 * What the Examples dialog remembers between openings ([AppState.examples]): the expanded supergroups
 * and groups (everything starts collapsed), the selection, the chosen member per set, the n per family
 * and the scroll position. Reopening shows the tree exactly as it was left.
 */
class ExamplesState {
    val expanded = mutableStateListOf<String>()
    var selected by mutableStateOf<ExampleChoice?>(null)

    /** The chosen member (0-based) per set name; 0 if none was chosen. */
    val index = mutableStateMapOf<String, Int>()

    /** The chosen n per family id. */
    val familyN = mutableStateMapOf<String, Int>()

    /** The tree nodes and selected entries whose details (behind their "i") are shown. */
    val info = mutableStateListOf<String>()

    fun toggleInfo(key: String) {
        if (key in info) info.remove(key) else info.add(key)
    }
    val scroll = ScrollState(0)

    fun indexOf(set: ExampleSet): Int = index[set.name] ?: 0

    fun nOf(family: ArrangementFamily): Int = familyN[family.id] ?: DEFAULT_FAMILY_N.coerceIn(family.minN, family.maxN)

    /** Expands or collapses the node [key]; collapsing a node that holds the selection clears it (as PoCoView, RotSysView). */
    fun toggle(key: String) {
        if (key !in expanded) expanded.add(key)
        else {
            expanded.remove(key)
            if (selected?.let { key in treeKeys(it) } == true) selected = null
        }
    }
}

/** The tree keys of a supergroup and of a group (as PoCoView's). */
internal fun treeKey(sg: ExampleSupergroup) = "SG/" + sg.id

internal fun treeKey(g: ExampleGroup) = "G/" + g.supergroup.id + "/" + g.id

/** The tree key of the families node (as PoCoView's). */
internal const val FAMILIES_KEY = "Families"

/** The supergroup whose groups are shown without it (Manfred: a pointless extra level). */
private const val FLAT_SUPERGROUP = "database"

/** The n a family starts with. */
private const val DEFAULT_FAMILY_N = 12

/** The keys of the tree nodes that hold [choice] (a set's supergroup and group): collapsing one of them hides it. */
private fun treeKeys(choice: ExampleChoice): List<String> = when (choice) {
    is ExampleChoice.Single -> listOf(treeKey(choice.set.group.supergroup), treeKey(choice.set.group))
    is ExampleChoice.Family -> listOf(FAMILIES_KEY)
}

/**
 * The bundled examples ([Examples]) as a tree: supergroups, their groups (by name, what they are
 * behind an "i"; a group of one set is that set), each set a leaf. The selected set shows its
 * size and for a list a chooser for the member; its description and sources behind an "i". Then the families
 * ([FAMILIES], generated for the chosen n), as in PoCoView. Load replaces the arrangement with it
 * (after "Save changes?", [AppState.leave]). The data is compiled in, so nothing has to load.
 */
@Composable
fun ExamplesDialog(state: AppState, close: () -> Unit) {
    val ex = state.examples
    val open = ex.expanded
    // a typed member number or n out of range: Load waits until it is fixed
    var indexError by remember { mutableStateOf(false) }
    fun load() {
        when (val choice = ex.selected) {
            null -> {}
            is ExampleChoice.Single -> {
                val set = choice.set
                val i = ex.indexOf(set)
                // the whole set, shown at member i (< > steps through it)
                state.leave { state.loadSet(set.name, ArrangementSet(set.size, set::colors, set::arrangement), i); close() }
            }
            is ExampleChoice.Family -> {
                val f = choice.family
                val n = ex.nOf(f)
                state.leave { state.load(f.arrangementName(n), f.generate(n)); close() }
            }
        }
    }
    BigDialog(
        "Examples",
        onDismiss = close,
        buttons = {
            TextButton(onClick = close) { Text("Cancel") }
            TextButton(onClick = ::load, enabled = ex.selected != null && !indexError) { Text("Load") }
        },
    ) {
        ScrollColumn(Modifier.fillMaxSize(), ex.scroll) {
            // the supergroups, then their groups by name; the database's groups are on top (no level of
            // their own), a group of one set is that set
            for (sg in Examples.supergroups) {
                val flat = sg.id == FLAT_SUPERGROUP
                val sgKey = treeKey(sg)
                if (!flat) {
                    TreeHeader(sg.title, 0, sgKey in open, top = true, info = sg.description, ex = ex, key = sgKey) { ex.toggle(sgKey) }
                    HorizontalDivider()
                    if (sgKey !in open) continue
                }
                val level = if (flat) 0 else 1
                for (group in Examples.groupsIn(sg)) {
                    val sets = Examples.inGroup(group)
                    val single = sets.size == 1
                    val gKey = treeKey(group)
                    if (!single) {
                        TreeHeader(group.title, level, gKey in open, top = flat, info = group.description, ex = ex, key = gKey) { ex.toggle(gKey) }
                        HorizontalDivider(Modifier.padding(start = INDENT * level))
                        if (gKey !in open) continue
                    }
                    val depth = if (single) level else level + 1
                    for (set in sets) {
                        val choice = ExampleChoice.Single(set)
                        TreeLeaf(leafLabel(set), depth, ex.selected == choice) {
                            // the same leaf again keeps its (maybe invalid) number field
                            if (ex.selected != choice) indexError = false
                            ex.selected = choice
                        }
                        if (ex.selected == choice) key(set.name) {
                            ExampleDetails(state, ex, set, ex.indexOf(set), depth) { i ->
                                if (i != null) ex.index[set.name] = i
                                indexError = i == null
                            }
                        }
                    }
                }
            }
            TreeHeader(FAMILIES_KEY, 0, FAMILIES_KEY in open, top = true) { ex.toggle(FAMILIES_KEY) }
            HorizontalDivider()
            if (FAMILIES_KEY in open) {
                for (f in FAMILIES) {
                    val choice = ExampleChoice.Family(f)
                    TreeLeaf(f.name, 1, ex.selected == choice) {
                        if (ex.selected != choice) indexError = false
                        ex.selected = choice
                    }
                    if (ex.selected == choice) key(f.id) {
                        FamilyDetails(state, ex, f, ex.nOf(f), 1) { n ->
                            if (n != null) ex.familyN[f.id] = n
                            indexError = n == null
                        }
                    }
                }
            }
            // what there is first, feedback last
            Spacer(Modifier.height(8.dp))
            FeedbackBox("Know an arrangement that belongs here, or have general feedback?")
        }
    }
}

/** The text of a leaf: the label and, for a list, how many arrangements it has. */
internal fun leafLabel(set: ExampleSet): String = if (set.size == 1) set.label else "${set.label} (${set.size})"

/** Indentation per tree level. */
private val INDENT = 16.dp

/**
 * A clickable, expand/collapse node at [depth] with a drawn arrow (no glyph: the web font lacks them).
 * A supergroup ([top]) has the larger title font.
 */
@Composable
private fun TreeHeader(
    label: String, depth: Int, open: Boolean, top: Boolean = false,
    info: String? = null, ex: ExamplesState? = null, key: String = label, onToggle: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable { onToggle() }.padding(start = INDENT * depth).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TreeArrow(open)
        Text(
            label,
            style = if (top) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp),
        )
        if (info != null && ex != null) InfoIcon("node-$key") { ex.toggleInfo(key) }
    }
    if (info != null && ex != null && key in ex.info) {
        Text(info, Modifier.padding(start = INDENT * (depth + 1) + 8.dp, bottom = 4.dp).testTag("node-info"), style = MaterialTheme.typography.bodySmall)
    }
}

/** A triangle pointing right (collapsed) or down (expanded). */
@Composable
private fun TreeArrow(open: Boolean) {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(12.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (open) {
                moveTo(0.05f * w, 0.25f * h)
                lineTo(0.95f * w, 0.25f * h)
                lineTo(0.5f * w, 0.85f * h)
            } else {
                moveTo(0.25f * w, 0.05f * h)
                lineTo(0.85f * w, 0.5f * h)
                lineTo(0.25f * w, 0.95f * h)
            }
            close()
        }
        drawPath(path, color)
    }
}

/** An example leaf: a radio button; a click selects it. */
@Composable
private fun TreeLeaf(name: String, depth: Int, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(start = INDENT * depth)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}

/**
 * The info of the selected set: n and the number of arrangements (for a list the member number, typed
 * or with − and +); its description, links and where its data is from behind the "i". [onIndex]
 * gets the 0-based member, or null while the typed number is invalid.
 */
@Composable
private fun ExampleDetails(state: AppState, ex: ExamplesState, set: ExampleSet, index: Int, depth: Int, onIndex: (Int?) -> Unit) {
    Column(
        Modifier.padding(start = INDENT * depth + 48.dp, bottom = 8.dp).testTag("example-info"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("n = ${set.n}, " + if (set.size == 1) "1 arrangement" else "${set.size} arrangements", style = MaterialTheme.typography.bodySmall)
            InfoIcon("set") { ex.toggleInfo(set.name) }
        }
        if (set.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactNumberField(
                state, (index + 1).toString(), { it.toIntOrNull()?.takeIf { i -> i in 1..set.size } },
                "1 to ${set.size}", set.size.toString().length, "example-index",
                Steppers({ onIndex(index - 1) }, index > 0, { onIndex(index + 1) }, index < set.size - 1),
            ) { i -> onIndex(i?.minus(1)) }
            Text("of ${set.size}", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium)
        }
        // behind the "i": what it is and where it is from (links, the data file)
        if (set.name in ex.info) Column(Modifier.testTag("example-more"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(set.description, style = MaterialTheme.typography.bodySmall)
            for (link in set.links) LinkText(link.title, link.url, MaterialTheme.typography.labelSmall)
            Text(set.source?.let { "Data: $it" } ?: "Typed in as intersection sequences", style = MaterialTheme.typography.labelSmall)
        }
    }
}

/**
 * The info of the selected family (as PoCoView's): description and n (typed or with − and +), its
 * references behind the "i". [onN] gets n, or null while the typed number is not in the family's range.
 */
@Composable
private fun FamilyDetails(state: AppState, ex: ExamplesState, f: ArrangementFamily, n: Int, depth: Int, onN: (Int?) -> Unit) {
    Column(
        Modifier.padding(start = INDENT * depth + 48.dp, bottom = 8.dp).testTag("family-info"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(f.description, style = MaterialTheme.typography.bodySmall)
            if (f.references.isNotEmpty()) InfoIcon("family") { ex.toggleInfo(f.id) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("n =", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyMedium)
            CompactNumberField(
                state, n.toString(), { it.toIntOrNull()?.takeIf { v -> v in f.minN..f.maxN } },
                "${f.minN} to ${f.maxN}", f.maxN.toString().length, "family-n",
                Steppers({ onN(n - 1) }, n > f.minN, { onN(n + 1) }, n < f.maxN),
            ) { onN(it) }
        }
        // behind the "i": the references
        if (f.id in ex.info) Column(Modifier.testTag("family-more"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (link in f.references) LinkText(link.title, link.url, MaterialTheme.typography.labelSmall)
        }
    }
}

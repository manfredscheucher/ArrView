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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bytefred.arrview.core.ArrangementFamily
import org.bytefred.arrview.core.ExampleGroup
import org.bytefred.arrview.core.ExampleLink
import org.bytefred.arrview.core.ExampleSet
import org.bytefred.arrview.core.ExampleSupergroup
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.FAMILIES
import org.bytefred.arrview.core.values
import kotlin.math.abs

/** What is selected in the Examples dialog: a bundled set or a family (generated with n), as PoCoView's. */
sealed interface ExampleChoice {
    data class Single(val set: ExampleSet) : ExampleChoice
    /** [within]: the tree keys of the nodes it is listed in (Families, or a group and its supergroup). */
    data class Family(val family: ArrangementFamily, val within: List<String> = listOf(FAMILIES_KEY)) : ExampleChoice
}

/**
 * What the Examples dialog remembers between openings ([AppState.examples]): the expanded supergroups
 * and groups (everything starts collapsed), the selection, the n per family and the scroll position.
 * Reopening shows the tree exactly as it was left.
 */
class ExamplesState {
    val expanded = mutableStateListOf<String>()
    var selected by mutableStateOf<ExampleChoice?>(null)

    /** The chosen n per family id. */
    val familyN = mutableStateMapOf<String, Int>()

    /** The tree nodes and selected entries whose details (behind their "i") are shown. */
    val info = mutableStateListOf<String>()

    fun toggleInfo(key: String) {
        if (key in info) info.remove(key) else info.add(key)
    }
    val scroll = ScrollState(0)

    fun nOf(family: ArrangementFamily): Int = familyN[family.id] ?: defaultN(family)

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

/** The n a family starts with. */
private const val DEFAULT_FAMILY_N = 12

/** The n [family] starts with (in the dialog, and for a link without a valid n). */
internal fun defaultN(family: ArrangementFamily): Int = family.values.minBy { abs(it - DEFAULT_FAMILY_N) }

/** The keys of the tree nodes that hold [choice] (a set's supergroup and group): collapsing one of them hides it. */
private fun treeKeys(choice: ExampleChoice): List<String> = when (choice) {
    is ExampleChoice.Single -> listOf(treeKey(choice.set.group.supergroup), treeKey(choice.set.group))
    is ExampleChoice.Family -> choice.within
}

/**
 * The bundled examples ([Examples]) as a tree, RotSysView's style: the generated families first
 * ([FAMILIES], for the chosen n, as in PoCoView), then the supergroups and their groups (by name,
 * what they are behind an "i"; Database holds its class groups, as PoCoView's; a supergroup of one
 * group is shown as that group, a group of one set is that set unless it says
 * [ExampleGroup.showHeader]), each set a leaf with its label (no property tags, spec 2026-12-16). The
 * selected entry has an "i" (its description and its literature, inline), a family also its n. Load
 * replaces the arrangement with it (after "Save changes?", [AppState.leave]): a list at its first
 * member (the toolbar's < > step through it); choosing computes nothing. The data is compiled in.
 */
@Composable
fun ExamplesDialog(state: AppState, close: () -> Unit) {
    val ex = state.examples
    val open = ex.expanded
    // a typed n out of range: Load waits until it is fixed
    var nError by remember { mutableStateOf(false) }
    // the notice is about the link that opened the dialog only
    DisposableEffect(Unit) { onDispose { state.examplesNotice = null } }
    fun load() {
        when (val choice = ex.selected) {
            null -> {}
            is ExampleChoice.Single -> {
                val set = choice.set
                // the whole set at its first member (< > steps through it)
                state.leave { state.loadExample(set, 0); close() }
            }
            is ExampleChoice.Family -> {
                val f = choice.family
                val n = ex.nOf(f)
                state.leave { state.loadFamily(f, n); close() }
            }
        }
    }
    /** A family's leaf (under Families or in a group) and, selected, its details. */
    @Composable
    fun FamilyLeaf(choice: ExampleChoice.Family, depth: Int) {
        val f = choice.family
        val selected = ex.selected == choice
        // the info key tells the two listings of a family apart
        val infoKey = f.id + "@" + choice.within.first()
        TreeLeaf(
            AnnotatedString(f.name), depth, selected,
            info = if (selected) "family" to infoKey else null, ex = ex, checkNeeded = f.checkNeeded,
        ) {
            if (ex.selected != choice) nError = false
            ex.selected = choice
        }
        if (selected) key(infoKey) {
            FamilyDetails(state, ex, f, ex.nOf(f), depth, infoKey, onValid = { nError = !it }) { ex.familyN[f.id] = it }
        }
    }
    BigDialog(
        "Examples",
        onDismiss = close,
        buttons = {
            TextButton(onClick = close) { Text("Cancel") }
            TextButton(onClick = ::load, enabled = ex.selected != null && !nError) { Text("Load") }
        },
    ) {
        // "Example not found" of a page URL: here, the status line is behind the dialog
        state.examplesNotice?.let { ExamplesNotice(it) }
        ScrollColumn(Modifier.fillMaxSize(), ex.scroll) {
            // the most basic first: the families (UI conventions 2026-12-06)
            TreeHeader(FAMILIES_KEY, 0, FAMILIES_KEY in open, top = true) { ex.toggle(FAMILIES_KEY) }
            HorizontalDivider()
            if (FAMILIES_KEY in open) for (f in FAMILIES) FamilyLeaf(ExampleChoice.Family(f), 1)
            for (sg in Examples.supergroups) {
                val groups = Examples.groupsIn(sg)
                val flat = groups.size == 1
                val sgKey = treeKey(sg)
                if (!flat) {
                    TreeHeader(sg.title, 0, sgKey in open, top = true, info = sg.description, ex = ex, key = sgKey, checkNeeded = sg.checkNeeded) {
                        ex.toggle(sgKey)
                    }
                    HorizontalDivider()
                    if (sgKey !in open) continue
                }
                val level = if (flat) 0 else 1
                for (group in groups) {
                    val sets = Examples.inGroup(group)
                    val single = sets.size + group.families.size == 1 && !group.showHeader
                    val gKey = treeKey(group)
                    if (!single) {
                        TreeHeader(
                            group.title, level, gKey in open, top = flat, info = group.description, ex = ex, key = gKey, checkNeeded = group.checkNeeded,
                        ) { ex.toggle(gKey) }
                        HorizontalDivider(Modifier.padding(start = INDENT * level))
                        if (gKey !in open) continue
                    }
                    val depth = if (single) level else level + 1
                    // the families of the group first (generated, the most basic), as at the top
                    val within = listOf(treeKey(group), sgKey)
                    for (f in group.families) FamilyLeaf(ExampleChoice.Family(f, within), depth)
                    for (set in sets) {
                        val choice = ExampleChoice.Single(set)
                        val selected = ex.selected == choice
                        // a file listed in two groups has its own "i" in each
                        val infoKey = set.name + "@" + gKey
                        TreeLeaf(
                            leafText(set), depth, selected,
                            info = if (selected) "set" to infoKey else null, ex = ex, checkNeeded = single && group.checkNeeded,
                        ) {
                            nError = false
                            ex.selected = choice
                        }
                        if (selected && infoKey in ex.info) ExampleDetails(set, depth)
                    }
                }
            }
            // what there is first, feedback last
            Spacer(Modifier.height(8.dp))
            FeedbackBox("Know an arrangement that belongs here, or have general feedback?")
        }
    }
}

/** The text of a leaf: the label (the papers' names set with [nameText]) and, for a list, how many arrangements it has. */
internal fun leafText(set: ExampleSet): AnnotatedString = nameText(if (set.size == 1) set.label else "${set.label} (${set.size})")

/** The plain text of a leaf (what its semantics say, e.g. "N6c8:1"). */
internal fun leafLabel(set: ExampleSet): String = leafText(set).text

/** Indentation per tree level. */
private val INDENT = 16.dp

/**
 * A clickable, expand/collapse node at [depth] with a drawn arrow (no glyph: the web font lacks them).
 * A supergroup ([top]) has the larger title font. [checkNeeded] adds the [CheckNeeded] tag, [info] (if
 * any) opens inline below under its "i".
 */
@Composable
private fun TreeHeader(
    label: String, depth: Int, open: Boolean, top: Boolean = false,
    info: String? = null, ex: ExamplesState? = null, key: String = label, checkNeeded: Boolean = false, onToggle: () -> Unit,
) {
    val infoOpen = ex != null && key in ex.info
    Row(
        Modifier.fillMaxWidth().clickable { onToggle() }.padding(start = INDENT * depth).padding(vertical = 8.dp).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TreeArrow(open)
        // gives way, so the "i" stays visible next to a long heading, and right after the text when it wraps
        TightText(
            label,
            Modifier.weight(1f, fill = false).padding(start = 8.dp),
            style = if (top) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
        if (checkNeeded) CheckNeeded()
        if (info != null && ex != null) InfoIcon("node-$key", infoOpen) { ex.toggleInfo(key) }
    }
    if (info != null && infoOpen) InfoBox("node-$key", Modifier.padding(start = INDENT * depth + 20.dp, end = 8.dp, bottom = 4.dp)) {
        InfoText(info)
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

/**
 * An example leaf: a radio button and its name (with [checkNeeded] the [CheckNeeded] tag); a click
 * selects it. [info] (the selected leaf: test tag and [ExamplesState.info] key) adds the "i" at the end of the row.
 */
@Composable
private fun TreeLeaf(
    name: AnnotatedString, depth: Int, selected: Boolean,
    info: Pair<String, String>? = null, ex: ExamplesState? = null, checkNeeded: Boolean = false, onSelect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(start = INDENT * depth)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        TightText(name, Modifier.weight(1f, fill = false).padding(start = 8.dp), MaterialTheme.typography.bodyLarge)
        if (checkNeeded) CheckNeeded()
        if (info != null && ex != null) InfoIcon(info.first, info.second in ex.info) { ex.toggleInfo(info.second) }
    }
}

/** What a set or family is ([description]) and, under "Literature:", its papers one per line, linked (spec 2026-12-16). */
@Composable
private fun InfoContent(description: String, literature: List<ExampleLink>) {
    InfoText(description)
    if (literature.isEmpty()) return
    Text("Literature:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
    for (link in literature) LinkText(link.citation, link.url, MaterialTheme.typography.bodySmall)
}

/**
 * The details of the selected set, shown while its "i" is open: what it is and its literature; no line
 * in front (the label says it, Manfred 2026-12-07), no member chooser (the toolbar's < > step through
 * a list, Manfred 2026-12-16).
 */
@Composable
private fun ExampleDetails(set: ExampleSet, depth: Int) {
    InfoBox("set", Modifier.padding(start = INDENT * depth + 48.dp, end = 8.dp, bottom = 8.dp)) {
        InfoContent(set.description, set.links)
    }
}

/**
 * The details of the selected family (as PoCoView's): behind the "i" of its leaf its description and
 * references, then n (typed or with − and +). [onN] gets a valid n; [onValid] whether the typed n is in
 * the family's range.
 */
@Composable
private fun FamilyDetails(
    state: AppState, ex: ExamplesState, f: ArrangementFamily, n: Int, depth: Int, infoKey: String,
    onValid: (Boolean) -> Unit, onN: (Int) -> Unit,
) {
    Column(
        Modifier.padding(start = INDENT * depth + 48.dp, bottom = 8.dp).testTag("family-info"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (infoKey in ex.info) InfoBox("family", Modifier.padding(end = 8.dp)) { InfoContent(f.description, f.references) }
        val values = f.values
        NumberField(state, "n", n, f.minN..f.maxN, onN, onValid = onValid, tag = "family-n", allowed = if (values.size == f.maxN - f.minN + 1) null else values)
        // a family that skips values says which n it has
        if (values.size != f.maxN - f.minN + 1) InfoText("n = " + values.joinToString(", "))
    }
}

/** A notice line at the top of the Examples dialog ("Example not found: <name>"). */
@Composable
private fun ExamplesNotice(text: String) =
    Text(text, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp).testTag("examples-notice"))

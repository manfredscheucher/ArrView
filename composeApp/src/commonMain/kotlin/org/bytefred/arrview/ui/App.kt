package org.bytefred.arrview.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import org.bytefred.arrview.core.Vec3
import org.bytefred.arrview.core.exampleSearch
import org.bytefred.arrview.core.parseExampleUrl

/** The arrow keys turn the sphere view by this angle (radians, 10 degrees). */
private const val ARROW_TURN = 0.1745

private val X_AXIS = Vec3(1.0, 0.0, 0.0)
private val Y_AXIS = Vec3(0.0, 1.0, 0.0)

/** Landscape (side panel) needs at least this width in AUTO layout mode. */
private val WIDE_MIN = 760.dp

/** Below MIN_CANVAS + MIN_COLUMN per widget, the side by side widget columns scroll horizontally. */
private val MIN_COLUMN = 260.dp
private val MIN_CANVAS = 320.dp

/** The canvas's share next to widget columns of share 1 each, until a divider is dragged. */
private const val WIDE_CANVAS_WEIGHT = 2f

/**
 * The whole app: menu bar, toolbar, the canvas and the widget columns next to it or below it.
 * [initialDialog]: the dialog shown at start (default: none; then the welcome notice shows unless
 * it was turned off).
 * [closeRequests] counts the desktop window's close requests (and Cmd+Q): each one asks "Save
 * changes?" if there are unsaved changes, then calls [onClose].
 * [page] is the page URL's query (web): an example it names is opened at start (else the Examples
 * dialog), and it shows the loaded example while one is shown ([AppState.exampleUrl]).
 */
@Composable
fun App(
    initialState: AppState? = null,
    initialView: ViewTransform? = null,
    initialDialog: DialogKind? = null,
    closeRequests: Int = 0,
    onClose: () -> Unit = {},
    page: PageQuery = pageQuery,
) {
    ArrViewTheme { ProvideMonoStyle {
        val state = remember { initialState ?: AppState() }
        // an example link (?example=<name>&number=<k>) opens that example; an unknown name opens the Examples dialog
        val linkFound = remember { parseExampleUrl(page.read())?.let(state::openExampleUrl) ?: true }
        LaunchedEffect(state) {
            snapshotFlow { state.exampleUrl }.collect { page.replace(exampleSearch(page.read(), it)) }
        }
        // the display settings are stored while the app is shown
        LaunchedEffect(state) { state.keepDisplayPrefs() }
        LaunchedEffect(closeRequests) {
            if (closeRequests > 0) state.leave { state.saveDisplayPrefs(); onClose() }
        }
        val view = remember { initialView ?: ViewTransform() }
        val focus = remember { FocusRequester() }
        // scroll positions survive closing and reopening a widget
        val scrolls = remember { Widget.entries.associateWith { ScrollState(0) } }
        val columnsScroll = rememberScrollState()

        // shortcuts on the root: key events of the focused canvas, chip or button bubble up here;
        // they are ignored while a text field has focus or a menu is open (Escape closes the menu),
        // except Ctrl+O and Ctrl+S (else the browser would open or save the page)
        var dialog by remember { mutableStateOf(initialDialog ?: if (linkFound) DialogKind.NONE else DialogKind.EXAMPLES) }
        // the start notice (until 2026-12-06 the Welcome dialog), as RotSysView's and ksat-chess's
        var showWelcome by remember { mutableStateOf(initialDialog == null && loadPref(WELCOME_PREF) != "off") }
        // a dialog opening or closing (also "Save changes?" and the error dialog) or the notice bar drops
        // the canvas hover (and the outer face's "!"): the pointer may have left the canvas meanwhile
        // without an Exit; the next move sets it again
        LaunchedEffect(dialog, state.pendingLeave != null, state.error != null, state.notice, showWelcome) {
            state.hoverFace = null
        }
        val opener = rememberFileOpener(onError = { state.error = it }) { name, bytes -> state.open(name, bytes) }
        val files = FileKeys(open = { state.leave { opener() } }, save = { dialog = DialogKind.SAVE })
        Surface(Modifier.fillMaxSize().onKeyEvent { closeMenuOnEscape(it, state) || handleFileKey(it, files) || state.shortcutsActive && handleKey(it, state, view) }) {
            Dialogs(state, dialog) { dialog = DialogKind.NONE }
            Column(Modifier.fillMaxSize()) {
                MenuBar(state, view, files.open) { dialog = it }
                ToolBar(state)
                HorizontalDivider()
                // information without a dialog: one slim full-width bar under the toolbar; one at a
                // time, a notice (model 1, sets) replaces the welcome until it is closed
                val notice = state.notice
                if (notice != null) {
                    NoticeBar(notice.text, onClose = state::closeNotice, onDontShowAgain = { state.closeNotice(dontShowAgain = true) })
                } else if (showWelcome) NoticeBar(
                    welcomeNotice(), onClose = { showWelcome = false },
                    onDontShowAgain = { savePref(WELCOME_PREF, "off"); showWelcome = false },
                    tag = "welcome",
                )
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val wide = when (state.layoutMode) {
                        LayoutMode.LANDSCAPE -> true
                        LayoutMode.PORTRAIT -> false
                        LayoutMode.AUTO -> maxWidth >= WIDE_MIN
                    }
                    val open = state.openWidgets.toList()
                    val arrangeNow = when {
                        wide && maxWidth < MIN_CANVAS + MIN_COLUMN * open.size -> PanelArrangement.SCROLLED
                        wide -> PanelArrangement.COLUMNS
                        else -> PanelArrangement.STACKED
                    }
                    // a switch is applied one recomposition later, not in this measure pass: a window
                    // resize across it would dispose the canvas while the scene measures, and the
                    // popup of an open context menu would then be used after its disposal
                    // ("RootNodeOwner is already disposed"); in a recomposition it closes cleanly
                    var arrange by remember { mutableStateOf(arrangeNow) }
                    LaunchedEffect(arrangeNow) { arrange = arrangeNow }
                    val canvas = @Composable { m: Modifier ->
                        Box(m.focusRequester(focus).focusable()) {
                            // the canvas is composed inside BoxWithConstraints (subcomposition),
                            // so request the initial focus from here, once it is attached
                            // (again after a widget was opened or closed, and after a load or a set
                            // step, e.g. by the toolbar's < >: keeps the shortcuts working);
                            // not while a menu is open: the menu bar holds the focus for Escape
                            LaunchedEffect(state.openWidgets.toList(), state.fitRequest) {
                                if (state.textFieldsFocused == 0 && state.openMenu == null) focus.requestFocus()
                            }
                            if (state.pseudolineCircle != null) PseudolineCanvas(state)
                            else if (state.sphereView) SphereCanvas(state)
                            else ArrangementCanvas(state, view, onInteract = { focus.requestFocus() })
                        }
                    }
                    val column = @Composable { w: Widget, m: Modifier ->
                        Column(m.touches(state, w)) {
                            WidgetHeader(state, w)
                            ScrollColumn(Modifier.weight(1f), scrolls.getValue(w)) {
                                WidgetContent(state, w)
                            }
                        }
                    }
                    // the canvas (key null) and the widgets in opening order, with draggable dividers
                    fun panels(canvasWeight: Float): List<SplitPanel<Widget?>> =
                        listOf(SplitPanel<Widget?>(null, canvasWeight, canvas)) + open.map { w -> SplitPanel<Widget?>(w) { m -> column(w, m) } }
                    if (arrange == PanelArrangement.SCROLLED) {
                        // too narrow to split: the canvas keeps MIN_CANVAS, the MIN_COLUMN wide
                        // columns right of it scroll horizontally
                        Row(Modifier.fillMaxSize()) {
                            canvas(Modifier.width(MIN_CANVAS).fillMaxHeight())
                            ScrollbarBox(null, Modifier.weight(1f).fillMaxHeight(), columnsScroll) {
                                Row(Modifier.fillMaxHeight().horizontalScroll(columnsScroll)) {
                                    for (w in open) key(w) {
                                        VerticalDivider()
                                        column(w, Modifier.width(MIN_COLUMN).fillMaxHeight())
                                    }
                                }
                            }
                        }
                    } else if (arrange == PanelArrangement.COLUMNS) {
                        // the widgets as columns right of the canvas
                        SplitPane(panels(WIDE_CANVAS_WEIGHT), state.wideWeights, { state.wideWeights = it }, horizontal = true, Modifier.fillMaxSize())
                    } else {
                        // portrait: the widgets stacked below the canvas, each with its own scrolling
                        SplitPane(panels(1f), state.stackedWeights, { state.stackedWeights = it }, horizontal = false, Modifier.fillMaxSize())
                    }
                }
            }
        }
    } }
}

/** How the canvas and the widgets share the space below the toolbar. */
private enum class PanelArrangement {
    /** Landscape, too narrow to split: the canvas at its minimum width, the widget columns scroll. */
    SCROLLED,

    /** Landscape: the widgets as columns right of the canvas. */
    COLUMNS,

    /** Portrait: the widgets stacked below the canvas. */
    STACKED,
}


/** Any press inside a widget column makes it the most recently clicked one (not consumed; PoCoView's). */
private fun Modifier.touches(state: AppState, w: Widget) = pointerInput(w) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Press) state.touchWidget(w)
        }
    }
}

/** Escape closes the open menu (the menu bar takes the focus while one is open). */
private fun closeMenuOnEscape(e: KeyEvent, state: AppState): Boolean {
    if (e.type != KeyEventType.KeyDown || e.key != Key.Escape || state.openMenu == null) return false
    state.openMenu = null
    return true
}

/** The file actions of the shortcuts Ctrl+O and Ctrl+S (the same as the menu entries). */
private class FileKeys(val open: () -> Unit, val save: () -> Unit)

private fun handleFileKey(e: KeyEvent, files: FileKeys): Boolean {
    if (e.type != KeyEventType.KeyDown || !(e.isCtrlPressed || e.isMetaPressed) || e.isShiftPressed) return false
    when (e.key) {
        Key.O -> files.open()
        Key.S -> files.save()
        else -> return false
    }
    return true
}

private fun handleKey(e: KeyEvent, state: AppState, view: ViewTransform): Boolean {
    if (e.type != KeyEventType.KeyDown) return false
    val cmd = e.isCtrlPressed || e.isMetaPressed
    // insert mode: Esc cancels, Backspace takes back a step (Ctrl+Z too, through undo)
    if (state.insertion != null && !cmd) when (e.key) {
        Key.Escape -> return true.also { state.cancelInsertion() }
        Key.Backspace -> return true.also { state.undoInsertionStep() }
    }
    // the pseudoline view: Esc goes back to the pseudocircles
    if (state.pseudolineCircle != null && !cmd && e.key == Key.Escape) return true.also { state.closePseudolines() }
    if (state.sphereView && !cmd && handleSphereKey(e.key, state)) return true
    when {
        cmd && e.key == Key.Z && e.isShiftPressed -> state.redo()
        cmd && e.key == Key.Z -> state.undo()
        cmd && e.key == Key.Y -> state.redo()
        cmd -> return false
        e.key == Key.Plus || e.key == Key.Equals || e.key == Key.NumPadAdd -> view.zoomCenter(ZOOM_STEP)
        e.key == Key.Minus || e.key == Key.NumPadSubtract -> view.zoomCenter(1 / ZOOM_STEP)
        e.key == Key.MoveHome || e.key == Key.Zero -> state.requestFit()
        e.key == Key.PageUp || e.key == Key.Comma -> state.showSet(state.setIndex - 1)
        e.key == Key.PageDown || e.key == Key.Period -> state.showSet(state.setIndex + 1)
        else -> return false
    }
    return true
}

/** The sphere view's keys: Esc back to the plane, + / - zoom, 0 / Home reset, the arrows turn it. */
private fun handleSphereKey(key: Key, state: AppState): Boolean {
    val t = state.sphereTransform
    when (key) {
        Key.Escape -> state.closeSphere()
        Key.Plus, Key.Equals, Key.NumPadAdd -> t.zoomBy(ZOOM_STEP)
        Key.Minus, Key.NumPadSubtract -> t.zoomBy(1 / ZOOM_STEP)
        Key.MoveHome, Key.Zero -> t.reset()
        Key.DirectionLeft -> t.rotate(Y_AXIS, -ARROW_TURN)
        Key.DirectionRight -> t.rotate(Y_AXIS, ARROW_TURN)
        Key.DirectionUp -> t.rotate(X_AXIS, -ARROW_TURN)
        Key.DirectionDown -> t.rotate(X_AXIS, ARROW_TURN)
        else -> return false
    }
    return true
}

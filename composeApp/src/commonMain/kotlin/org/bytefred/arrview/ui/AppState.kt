package org.bytefred.arrview.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.ArrangementFamily
import org.bytefred.arrview.core.ArrangementFile
import org.bytefred.arrview.core.ArrangementLayout
import org.bytefred.arrview.core.CellActions
import org.bytefred.arrview.core.CircleInsertion
import org.bytefred.arrview.core.CurveCheck
import org.bytefred.arrview.core.DigonCreate
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.Drawing
import org.bytefred.arrview.core.ExampleSet
import org.bytefred.arrview.core.ExampleUrl
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.FAMILIES
import org.bytefred.arrview.core.FAMILY_N_PARAM
import org.bytefred.arrview.core.NUMBER_PARAM
import org.bytefred.arrview.core.FileFormat
import org.bytefred.arrview.core.InsertionMove
import org.bytefred.arrview.core.InsertionPicture
import org.bytefred.arrview.core.InvalidArrangementException
import org.bytefred.arrview.core.IteratedTutte
import org.bytefred.arrview.core.LayoutSettings
import org.bytefred.arrview.core.NamedArrangement
import org.bytefred.arrview.core.PseudolineView
import org.bytefred.arrview.core.SphereDrawing
import org.bytefred.arrview.core.SphereLayout
import org.bytefred.arrview.core.TextFormat
import org.bytefred.arrview.core.arrangementsFile
import org.bytefred.arrview.core.canBeOuter
import org.bytefred.arrview.core.defaultOuterFace
import org.bytefred.arrview.core.digonCollapse
import org.bytefred.arrview.core.digonCreate
import org.bytefred.arrview.core.faceKey
import org.bytefred.arrview.core.faceWithKey
import org.bytefred.arrview.core.hasModel1
import org.bytefred.arrview.core.initialSlots
import org.bytefred.arrview.core.isGreat
import org.bytefred.arrview.core.readArrangementFile
import org.bytefred.arrview.core.removeCircle
import org.bytefred.arrview.core.slotsAfterAdd
import org.bytefred.arrview.core.slotsAfterRemove
import org.bytefred.arrview.core.triangleFlip
import kotlin.coroutines.CoroutineContext
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** The panels next to the canvas; each one is a column that can be shown or hidden. */
enum class Widget(val label: String) {
    PROPERTIES("Properties"),
    ENCODING("Encoding"),
    INTERSECTIONS("Intersections"),
    TRIANGLES("Triangles"),
    SETTINGS("Settings"),
}

/** The widget stored under [id]; the ids of renamed or merged widgets ("LAYOUT", "SEQUENCES", ...) still work. */
internal fun widgetById(id: String): Widget? = when (id) {
    "LAYOUT" -> Widget.SETTINGS
    "SEQUENCES" -> Widget.ENCODING
    "INTERSECTION_GRAPH" -> Widget.INTERSECTIONS
    "TRIANGLE_HYPERGRAPH" -> Widget.TRIANGLES
    else -> Widget.entries.firstOrNull { it.name == id }
}

/** A one-line notice in the bar above the canvas ([NoticeBar]); [turnOff] is its "Don't show again". */
class Notice(val kind: NoticeKind, val text: String, val turnOff: () -> Unit)

/** What a [Notice] is about: a newer state drops the notices it makes stale. */
enum class NoticeKind { MODEL1_LEGACY, MODEL1_UNAVAILABLE, SETS }

enum class LayoutMode { AUTO, PORTRAIT, LANDSCAPE }

/**
 * A status message (shown in the toolbar). A [transient] one (pure info such as "Flipped a
 * triangle") disappears after [AppState.INFO_DURATION_MS]; the others stay until the next message.
 */
class StatusMessage(val text: String, val transient: Boolean)

/**
 * The arrangements of a loaded file or example set (PoCoView's sets), decoded when
 * first shown (an example set has up to 2131 members).
 */
class ArrangementSet(
    val size: Int,
    /** The colors of the crossings of member i as stored (JSON `"crossingColors"`), or null. */
    val colors: (Int) -> List<String>? = { null },
    private val member: (Int) -> Arrangement,
) {
    private val decoded = HashMap<Int, Arrangement>()

    operator fun get(i: Int): Arrangement = decoded.getOrPut(i) { member(i) }

    companion object {
        fun of(arrangements: List<Arrangement>) = ArrangementSet(arrangements.size) { arrangements[it] }

        /** What a file or an import holds, with the crossing colors its JSON gives. */
        fun read(read: List<NamedArrangement>) = ArrangementSet(read.size, { read[it].colors }) { read[it].arrangement }
    }
}

/**
 * One step of the undo history: the arrangement, its name (and [AppState.example]), the chosen outer face, its circles'
 * color slots, and the set it belongs to with the shown member and the edits (and slots) of the
 * other members.
 */
private class HistoryEntry(
    val arrangement: Arrangement,
    val name: String,
    val example: ExampleUrl?,
    val outerKey: String?,
    val slots: List<Int>,
    val set: ArrangementSet,
    val setIndex: Int,
    val edits: Map<Int, Arrangement>,
    val editSlots: Map<Int, List<Int>>,
)

/** What a drawing is computed from; equal keys give equal drawings (the layout cache). */
private data class LayoutKey(val arrangement: Arrangement, val model: DrawModel, val outerKey: String?, val settings: LayoutSettings)

/**
 * All GUI state and actions. Plain Compose state + a coroutine scope. The drawing is computed in
 * a cancellable background job ([layoutContext]) whenever the arrangement, the model, the outer
 * face or the layout settings change; until it is done the previous drawing stays.
 */
class AppState(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val layoutContext: CoroutineContext = Dispatchers.Default,
) {
    var arrangement by mutableStateOf(Examples.start.arrangement())
        private set

    /** Name of the loaded arrangement or set (an example name or a file name). */
    var name by mutableStateOf(Examples.start.name)
        private set

    /**
     * The example loaded from the Examples dialog or a page URL, without the member: a set's name, a
     * family's id with its n. Null for the start example, a file or an import.
     */
    private var example by mutableStateOf<ExampleUrl?>(null)

    /**
     * What the page URL shows (spec 2026-12-08 "Example links"): the loaded example, with the member
     * (`number`, 1-based) for a set of several, while the shown member is unedited; else null.
     */
    val exampleUrl: ExampleUrl?
        get() = example?.takeIf { arrangement == loaded }?.let {
            if (arrangementSet.size > 1) it.copy(params = it.params + (NUMBER_PARAM to "${setIndex + 1}")) else it
        }

    /** All arrangements of the loaded file or example set (PoCoView's sets); [arrangement] is member [setIndex], maybe edited. */
    var arrangementSet by mutableStateOf(ArrangementSet.of(listOf(arrangement)))
        private set

    var setIndex by mutableIntStateOf(0)
        private set

    /** Edited members of the set other than the shown one (kept while another one is shown, as in PoCoView). */
    private var edits by mutableStateOf<Map<Int, Arrangement>>(emptyMap())

    /**
     * The color slot of each circle of [arrangement] (scheme Incremental, see `CircleSlots.kt`):
     * 0..n-1 after a load, kept by edits that keep the circles, changed only by [changeRemovingCircle]
     * and [changeAddingCircle].
     */
    var circleSlots by mutableStateOf(initialSlots(arrangement.n))
        private set

    /** The slots of other members of the set that are not 0..n-1 (kept while another one is shown, as [edits]). */
    private var editSlots by mutableStateOf<Map<Int, List<Int>>>(emptyMap())

    /** Members as last saved where they differ from the loaded ones; anything else is an unsaved change. */
    private var savedEdits by mutableStateOf<Map<Int, Arrangement>>(emptyMap())

    /** The arrangement as loaded; anything else is shown as modified. */
    private val loaded: Arrangement get() = arrangementSet[setIndex]

    /**
     * The name for the toolbar status (an example's display name, with the papers' names as
     * `N_{6}^{tri}`, see [nameText]), with "set i/n" when the file or example set holds several (PoCoView's).
     */
    val title: String
        get() {
            val shown = Examples.displayName(name)
            val base = if (arrangementSet.size > 1) "$shown · set ${setIndex + 1}/${arrangementSet.size}" else shown
            return if (arrangement == loaded) base else "$base (modified)"
        }

    /** Member [i] of the set with its edits. */
    private fun member(i: Int): Arrangement = if (i == setIndex) arrangement else edits[i] ?: arrangementSet[i]

    /**
     * The colors of the crossings of the shown arrangement (one color word per entry of its
     * sequences): those stored with the set member while it is unedited, else null.
     */
    val crossingColors: List<String>?
        get() = arrangementSet.colors(setIndex)?.takeIf { arrangement == arrangementSet[setIndex] }

    /** Member [i] as last saved. */
    private fun savedMember(i: Int): Arrangement = savedEdits[i] ?: arrangementSet[i]

    /** The model chosen in Settings (Visualization); model 1 falls back to model 2 where it does not exist. */
    var preferredModel by mutableStateOf(DrawModel.MODEL2)
        private set

    /** The notices waiting to be shown above the canvas (model 1, a load of several arrangements), one at a time. */
    private var notices by mutableStateOf(emptyList<Notice>())

    /** The notice shown above the canvas, or null. */
    val notice: Notice? get() = notices.firstOrNull()

    /**
     * Shows [text] in the notice bar (after the ones already there) unless [off]; "Don't show again" calls
     * [turnOff]. The model 1 fallback goes first: it explains a switch that just happened.
     */
    private fun notify(kind: NoticeKind, text: String, off: Boolean, turnOff: () -> Unit) {
        dropNotices(kind)
        if (off) return
        val n = Notice(kind, text, turnOff)
        notices = if (kind == NoticeKind.MODEL1_UNAVAILABLE) listOf(n) + notices else notices + n
    }

    /** Drops the notices of the given kinds (stale now). */
    private fun dropNotices(vararg kinds: NoticeKind) {
        notices = notices.filter { it.kind !in kinds }
    }

    /** Closes the notice shown, the next one follows; [dontShowAgain] turns that kind of notice off. */
    fun closeNotice(dontShowAgain: Boolean = false) {
        if (dontShowAgain) notice?.turnOff?.invoke()
        notices = notices.drop(1)
    }

    /** Turned off by "Don't show again" of the notice that several arrangements were loaded. */
    var setsNoticeOff by mutableStateOf(false)

    /** "Don't show again" of the notice that model 1 is the legacy view. */
    var model1ConfirmOff by mutableStateOf(false)

    /** "Don't show again" of the notice that model 1 cannot show an arrangement ([model1Notice]). */
    var model1FallbackOff by mutableStateOf(false)

    /** The model drawn. */
    val model: DrawModel get() = if (preferredModel == DrawModel.MODEL1 && canUseModel1(arrangement)) DrawModel.MODEL1 else DrawModel.MODEL2

    /**
     * Arrangements whose model 1 drawing failed the curve check ([CurveCheck]): a connected one can
     * pass the 3-connectivity test and still be drawn wrong (n5-connected-all #564), so it falls back.
     */
    private var model1Failed by mutableStateOf(emptySet<Arrangement>())

    /** Whether model 1 can show [arr]: [hasModel1] and its model 1 drawing did not fail (with any outer face, this session). */
    fun canUseModel1(arr: Arrangement) = arr.hasModel1 && arr !in model1Failed

    /** The notice that model 1 cannot show this arrangement and model 2 does. */
    private fun model1Notice() {
        dropNotices(NoticeKind.MODEL1_LEGACY)
        notify(NoticeKind.MODEL1_UNAVAILABLE, MODEL1_NOTICE, model1FallbackOff) { model1FallbackOff = true }
    }

    /** The chosen outer face ([faceKey]), null for the default. */
    private var outerKey by mutableStateOf<String?>(null)

    /** The outer face of the drawing, if it shows the current arrangement and model. */
    val outerFace: Int?
        get() = currentDrawing?.outerFace

    /** The colors of the circles (Settings widget). */
    var colorScheme by mutableStateOf(ColorScheme.DEFAULT)

    /** Width of the curves in pixels, on the canvas and in the SVG export (Settings widget). */
    var lineWidth by mutableFloatStateOf(DEFAULT_LINE_WIDTH)

    /** Everything of the Settings widget is at its default. */
    val settingsAreDefault: Boolean
        get() = colorScheme == ColorScheme.DEFAULT && lineWidth == DEFAULT_LINE_WIDTH && maxColumns == DEFAULT_MAX_WIDGETS &&
            preferredModel == DrawModel.MODEL2 && layoutSettings == LayoutSettings()

    /** Settings widget "Reset to defaults": color scheme, line width, max. widgets, visualization, max. iterations. */
    fun resetSettings() {
        colorScheme = ColorScheme.DEFAULT
        lineWidth = DEFAULT_LINE_WIDTH
        changeMaxColumns(DEFAULT_MAX_WIDGETS)
        preferredModel = DrawModel.MODEL2
        layoutSettings = LayoutSettings()
        // the notices turned off by "Don't show again" show again
        model1ConfirmOff = false
        model1FallbackOff = false
        setsNoticeOff = false
        relayout()
    }

    /** Settings of the iterated Tutte embedding (edited in a widget). */
    var layoutSettings by mutableStateOf(LayoutSettings())
        private set

    /** The drawing if it shows the current arrangement and model (null while the next one is computed). */
    val currentDrawing: Drawing? get() = drawing?.takeIf { it.arrangement == arrangement && it.model == model }

    /** The latest finished drawing; it may still show the previous arrangement while the next one is computed. */
    var drawing by mutableStateOf<Drawing?>(null)
        private set

    /** The face under the mouse (indices of the drawing's arrangement). */
    var hoverFace by mutableStateOf<Int?>(null)

    /** The faces and sides (of the current arrangement) highlighted in the canvas while the pointer is on a menu entry for them. */
    var menuHighlight by mutableStateOf<Highlight?>(null)

    /** The pair or triple (circles) of a hovered list entry below a graph view, highlighted in the graph. */
    var graphHighlight by mutableStateOf<List<Int>?>(null)

    private var actionsCache: CellActions? = null

    /** What can be flipped, collapsed or created in the current arrangement (computed once per arrangement). */
    val actions: CellActions
        get() = actionsCache?.takeIf { it.arrangement == arrangement } ?: CellActions(arrangement).also { actionsCache = it }

    /** Number of focused text fields: keyboard shortcuts are off while one has focus. */
    var textFieldsFocused by mutableIntStateOf(0)

    /** The open menu's title (one for all menus), or null; keyboard shortcuts are off while a menu is open. */
    var openMenu by mutableStateOf<String?>(null)

    /** The keyboard shortcuts apply: no text field has focus and no menu is open. */
    val shortcutsActive: Boolean get() = textFieldsFocused == 0 && openMenu == null

    /** When an outside click last closed a menu (see [closeMenuByOutsideClick]). */
    private var menuClosedAt: TimeMark? = null

    /** An outside click closed the open menu; that click must not also act on the canvas. */
    fun closeMenuByOutsideClick() {
        menuClosedAt = TimeSource.Monotonic.markNow()
        openMenu = null
    }

    /**
     * Whether a canvas press only closes the menu: one is open, or it was just closed by this
     * same press (the menu's outside-click dismissal comes before the canvas sees the press).
     * The mark is used up, so only the closing press is swallowed.
     */
    fun consumeMenuPress(): Boolean {
        val justClosed = menuClosedAt?.let { it.elapsedNow() < MENU_CLICK_GUARD } == true
        menuClosedAt = null
        return openMenu != null || justClosed
    }

    var layoutMode by mutableStateOf(LayoutMode.AUTO)

    /**
     * Shares of the canvas (key null) and the widget columns, changed by dragging the dividers;
     * kept apart for side by side ([wideWeights]) and stacked ([stackedWeights]).
     */
    var wideWeights by mutableStateOf<Map<Widget?, Float>>(emptyMap())
    var stackedWeights by mutableStateOf<Map<Widget?, Float>>(emptyMap())

    /** Open widget columns, in opening order. */
    val openWidgets = mutableStateListOf(Widget.PROPERTIES)

    /** At most this many widget columns are open; opening one more closes the least recently clicked (PoCoView's). */
    var maxColumns by mutableIntStateOf(DEFAULT_MAX_WIDGETS)
        private set

    private val lastClicked = mutableMapOf<Widget, Long>()
    private var clickCounter = 0L

    init {
        for (w in openWidgets) touchWidget(w)
    }

    /** A click into a widget column (or opening it): it becomes the most recently used one. */
    fun touchWidget(w: Widget) {
        lastClicked[w] = ++clickCounter
    }

    fun toggleWidget(w: Widget) {
        if (w in openWidgets) {
            openWidgets.remove(w)
        } else {
            openWidgets.add(w)
            touchWidget(w)
            closeExtraWidgets()
        }
    }

    fun changeMaxColumns(k: Int) {
        maxColumns = k.coerceIn(1, Widget.entries.size)
        closeExtraWidgets()
    }

    private fun closeExtraWidgets() {
        while (openWidgets.size > maxColumns) openWidgets.remove(openWidgets.minBy { lastClicked[it] ?: 0L })
    }

    /** The status message (see [showInfo] and [showNote]). */
    var status by mutableStateOf<StatusMessage?>(null)
        private set

    /** A load error, shown in a modal error dialog until the user clears it with OK. */
    var error by mutableStateOf<String?>(null)

    /** The Help page the Help dialog shows. */
    var helpPage by mutableStateOf(HelpPage.GENERAL)

    /** What the Examples dialog shows, kept while it is closed. */
    val examples = ExamplesState()

    /** Unapplied edits of the Encoding widget, per format; text equal to the current arrangement's is no draft. */
    val drafts = mutableStateMapOf<TextFormat, String>()

    /** Incremented to ask the canvas to fit the view to the drawing. */
    var fitRequest by mutableIntStateOf(0)
        private set

    private val undoStack = ArrayDeque<HistoryEntry>()
    private val redoStack = ArrayDeque<HistoryEntry>()
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    private val cache = LinkedHashMap<LayoutKey, Drawing>()
    private var layoutJob: Job? = null

    // ---- sphere view: the arrangement on a rotatable sphere ------------------------------
    // (before the init below, whose relayout() reads [sphereView])

    /** Whether the canvas shows the arrangement on the sphere ([SphereCanvas], spec 2026-12-14 "Sphere view"). */
    var sphereView by mutableStateOf(false)
        private set

    /** The sphere drawing shown: of [arrangement], or of the previous one while [sphereComputing]; null before the first. */
    var sphere by mutableStateOf<SphereDrawing?>(null)
        private set

    /** The rotation and zoom of the sphere view (kept while the arrangement changes, reset on entering). */
    val sphereTransform = SphereTransform()

    private var sphereJob: Job? = null

    private data class SphereKey(val arrangement: Arrangement, val settings: LayoutSettings)

    private val sphereCache = LinkedHashMap<SphereKey, SphereDrawing>()

    /** Why the sphere view cannot be entered now (the View menu shows it), or null. */
    fun sphereReason(): String? = if (insertion != null && !sphereView) "not while inserting" else null

    /** View menu "Sphere (3D)": on or off. */
    fun toggleSphere() = if (sphereView) closeSphere() else showSphere()

    /** Shows the arrangement on the sphere (any arrangement; not while a pseudocircle is threaded in). */
    fun showSphere() {
        if (sphereView || blockedByInsertion()) return
        closePseudolines()
        hoverFace = null
        menuHighlight = null
        sphereTransform.reset()
        sphereView = true
        relayoutSphere()
    }

    /** Back to the plane drawing. */
    fun closeSphere() {
        sphereJob?.cancel()
        sphereJob = null
        sphereJobKey = null
        sphereView = false
        sphereComputing = false
        sphere = null
    }

    /** Whether the sphere drawing of the shown arrangement is being computed (the previous one may still show). */
    var sphereComputing by mutableStateOf(false)
        private set

    /** The key of the running sphere job. */
    private var sphereJobKey: SphereKey? = null

    /** Computes the sphere drawing of the current arrangement in the background (the previous one stays until then). */
    private fun relayoutSphere() {
        val key = SphereKey(arrangement, layoutSettings)
        // already being computed (a model switch or an outer face change calls this too)
        if (key == sphereJobKey && sphereJob?.isActive == true) return
        sphereJob?.cancel()
        sphereCache.remove(key)?.let {
            // most recently used last
            sphereCache[key] = it
            sphere = it
            sphereComputing = false
            return
        }
        sphereComputing = true
        sphereJobKey = key
        sphereJob = scope.launch {
            val result = try {
                withContext(layoutContext) {
                    val layout = SphereLayout(key.arrangement, key.settings)
                    while (!layout.step()) yield()
                    layout.drawing()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // not seen so far: a note instead of a crash, no stale drawing of another arrangement
                showNote("Cannot draw on the sphere: ${e.message}")
                if (sphereJobKey == key) {
                    sphereComputing = false
                    if (sphere?.arrangement != arrangement) sphere = null
                }
                return@launch
            }
            sphereCache[key] = result
            while (sphereCache.size > SPHERE_CACHE_SIZE) sphereCache.remove(sphereCache.keys.first())
            if (sphereView && arrangement == key.arrangement && layoutSettings == key.settings) {
                sphere = result
                sphereComputing = false
            }
        }
    }

    /** Waits until the sphere drawing is computed (tests). */
    suspend fun awaitSphere() {
        sphereJob?.join()
    }

    init {
        loadDisplayPrefs()
        relayout()
    }

    // ---- remembered display settings ---------------------------------------------------

    /** The remembered display settings, encoded as pref key -> value. */
    private fun displayPrefs(): Map<String, String> = mapOf(
        LAYOUT_PREF to layoutMode.name,
        OPEN_WIDGETS_PREF to openWidgets.joinToString(",") { it.name },
        WIDE_WEIGHTS_PREF to encodeWeights(wideWeights),
        STACKED_WEIGHTS_PREF to encodeWeights(stackedWeights),
        MAX_WIDGETS_PREF to maxColumns.toString(),
        MODEL_PREF to preferredModel.name,
        MODEL1_CONFIRM_PREF to onOff(model1ConfirmOff),
        MODEL1_FALLBACK_PREF to onOff(model1FallbackOff),
        SETS_NOTICE_PREF to onOff(setsNoticeOff),
        MAX_ITERATIONS_PREF to layoutSettings.maxIterations.toString(),
        COLOR_SCHEME_PREF to colorScheme.name,
        LINE_WIDTH_PREF to lineWidth.toString(),
    )

    /** A "Don't show again" flag as stored: "off" once ticked (as the welcome notice's), else "on". */
    private fun onOff(off: Boolean) = if (off) "off" else "on"

    /** What [displayPrefs] was at the last load or save: only changed settings are written. */
    private var savedDisplay: Map<String, String> = emptyMap()

    /** Stores the display settings that changed since the last save. */
    fun saveDisplayPrefs() {
        val now = displayPrefs()
        for ((key, value) in now) if (savedDisplay[key] != value) savePref(key, value)
        savedDisplay = now
    }

    /**
     * Stores the display settings whenever they change, a moment after the last change (a divider
     * drag is written once). Runs while the app is shown (App starts it).
     */
    suspend fun keepDisplayPrefs() {
        snapshotFlow { displayPrefs() }.collectLatest {
            delay(PREF_SAVE_DELAY_MS)
            saveDisplayPrefs()
        }
    }

    private fun loadDisplayPrefs() {
        enumPref<LayoutMode>(LAYOUT_PREF)?.let { layoutMode = it }
        loadPref(OPEN_WIDGETS_PREF)?.let { stored ->
            val open = stored.split(',').mapNotNull(::widgetById).distinct()
            openWidgets.clear()
            openWidgets.addAll(open)
            for (w in open) touchWidget(w)
        }
        loadPref(WIDE_WEIGHTS_PREF)?.let { wideWeights = decodeWeights(it) }
        loadPref(STACKED_WEIGHTS_PREF)?.let { stackedWeights = decodeWeights(it) }
        loadPref(MAX_WIDGETS_PREF)?.toIntOrNull()?.let { changeMaxColumns(it) }
        closeExtraWidgets()
        enumPref<DrawModel>(MODEL_PREF)?.let { preferredModel = it }
        model1ConfirmOff = loadPref(MODEL1_CONFIRM_PREF) == "off"
        model1FallbackOff = loadPref(MODEL1_FALLBACK_PREF) == "off"
        setsNoticeOff = loadPref(SETS_NOTICE_PREF) == "off"
        loadPref(MAX_ITERATIONS_PREF)?.toIntOrNull()?.takeIf { it in 1..MAX_ITERATIONS }?.let { layoutSettings = layoutSettings.copy(maxIterations = it) }
        enumPref<ColorScheme>(COLOR_SCHEME_PREF)?.let { colorScheme = it }
        loadPref(LINE_WIDTH_PREF)?.toFloatOrNull()?.takeIf { it.isFinite() }?.let { lineWidth = it.coerceIn(LINE_WIDTH_RANGE) }
        savedDisplay = displayPrefs()
    }

    // ---- status ------------------------------------------------------------------------

    /** Pure info ("Flipped a triangle"): disappears after [INFO_DURATION_MS]. */
    fun showInfo(text: String) {
        val m = StatusMessage(text, transient = true)
        status = m
        scope.launch {
            delay(INFO_DURATION_MS)
            if (status === m) status = null
        }
    }

    /** A result or warning: stays until the next message. */
    fun showNote(text: String?) {
        status = text?.let { StatusMessage(it, transient = false) }
    }

    // ---- view --------------------------------------------------------------------------

    fun requestFit() {
        fitRequest++
    }

    /** Switches to [m] (tests, the model dialogs); the Settings dropdown goes through [chooseModel]. */
    fun changeModel(m: DrawModel) {
        preferredModel = m
        if (m == DrawModel.MODEL2) dropNotices(NoticeKind.MODEL1_LEGACY)
        relayout()
    }

    /**
     * The Visualization dropdown: model 2 switches at once; model 1 too, with the notice that it is
     * the legacy view, or the notice that it cannot show this arrangement (model 2 stays).
     */
    fun chooseModel(m: DrawModel) {
        when {
            m == DrawModel.MODEL2 -> changeModel(m)
            !canUseModel1(arrangement) -> model1Notice()
            else -> {
                changeModel(m)
                notify(NoticeKind.MODEL1_LEGACY, MODEL1_LEGACY_NOTICE, model1ConfirmOff) { model1ConfirmOff = true }
            }
        }
    }

    /**
     * Runs [action], which shows [next]. If model 1 is chosen but cannot show it, model 2 is chosen
     * and the notice says so.
     */
    private fun showing(next: Arrangement, action: () -> Unit) {
        if (preferredModel == DrawModel.MODEL1 && !canUseModel1(next)) {
            preferredModel = DrawModel.MODEL2
            model1Notice()
        }
        action()
    }

    fun changeLayoutSettings(settings: LayoutSettings) {
        layoutSettings = settings
        relayout()
    }

    /** Draws face [f] (of the current arrangement) as the outer face (undoable). */
    fun makeOuterFace(f: Int) {
        if (!arrangement.canBeOuter(f, model) || f == outerFace || blockedByInsertion()) return
        undoStack.addLast(snapshot())
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        redoStack.clear()
        updateUndoFlags()
        outerKey = arrangement.faceKey(f)
        relayout()
    }

    /**
     * Starts computing the drawing of the current state (canceling a running one), or takes it
     * from the cache. The previous drawing stays until the new one is done.
     */
    private fun relayout() {
        if (sphereView) relayoutSphere()
        layoutJob?.cancel()
        val key = LayoutKey(arrangement, model, outerKey, layoutSettings)
        cache[key]?.let { drawing = it; return }
        layoutJob = scope.launch {
            val result = try {
                withContext(layoutContext) { computeDrawing(key) }
            } catch (e: IllegalArgumentException) {
                showNote("Cannot draw: ${e.message}")
                return@launch
            }
            // the safety net: a model 1 drawing that fails the curve check is not shown (an intersecting
            // arrangement only up to CHECK_MAX_N: the check takes 1.6 s for n = 24, 23 s for n = 42, and
            // none of the 802 bundled intersecting ones up to n = 6 failed)
            val check = key.model == DrawModel.MODEL1 && (!key.arrangement.isIntersecting || key.arrangement.n <= CHECK_MAX_N)
            if (check && withContext(layoutContext) { CurveCheck.model1Defects(result).isNotEmpty() }) {
                model1Failed = model1Failed + key.arrangement
                if (preferredModel == DrawModel.MODEL1 && arrangement == key.arrangement) {
                    preferredModel = DrawModel.MODEL2
                    model1Notice()
                }
                relayout()
                return@launch
            }
            cache[key] = result
            while (cache.size > CACHE_SIZE) cache.remove(cache.keys.first())
            drawing = result
        }
    }

    private suspend fun computeDrawing(key: LayoutKey): Drawing {
        val arr = key.arrangement
        // the chosen outer face if it exists and fits the model, else the default one
        val outer = key.outerKey?.let { arr.faceWithKey(it) }?.takeIf { arr.canBeOuter(it, key.model) }
            ?: arr.defaultOuterFace(key.model)
        val layout = ArrangementLayout(arr, key.model, outer)
        val tutte = IteratedTutte(layout.problem, key.settings)
        // one embedding per step; in between the UI runs (the web has one thread) or the job is canceled
        while (!tutte.step()) yield()
        return layout.drawing(tutte.positions)
    }

    /** Waits until the drawing of the current state is done (tests). */
    suspend fun awaitLayout() {
        layoutJob?.join()
    }

    // ---- editing -----------------------------------------------------------------------

    private fun snapshot() = HistoryEntry(arrangement, name, example, outerKey, circleSlots, arrangementSet, setIndex, edits, editSlots)

    private fun restore(e: HistoryEntry) {
        arrangement = e.arrangement
        name = e.name
        example = e.example
        outerKey = e.outerKey
        circleSlots = e.slots
        arrangementSet = e.set
        setIndex = e.setIndex
        edits = e.edits
        editSlots = e.editSlots
        endInsertion()
        closePseudolines()
        hoverFace = null
        menuHighlight = null
        graphHighlight = null
        relayout()
    }

    /**
     * Replaces the arrangement (undoable) and shows [info]; the outer face is kept if it still
     * exists. The circles get the color [slots]: by default they keep theirs, or get 0..n-1 if
     * [next] has another number of circles (an applied text). Model 1 falls back if needed ([showing]).
     */
    private fun change(
        next: Arrangement,
        info: String,
        slots: List<Int> = if (next.n == arrangement.n) circleSlots else initialSlots(next.n),
    ) = if (blockedByInsertion()) Unit else showing(next) {
        // the face drawn outside now stays outside if the change keeps it
        val keep = outerFace?.let { arrangement.faceKey(it) } ?: outerKey
        undoStack.addLast(snapshot())
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        redoStack.clear()
        updateUndoFlags()
        arrangement = next
        circleSlots = slots
        outerKey = keep
        closePseudolines()
        hoverFace = null
        menuHighlight = null
        graphHighlight = null
        relayout()
        showInfo(info)
    }

    private fun updateUndoFlags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    /** Undo; while a pseudocircle is threaded in, its last step ([undoInsertionStep]). */
    fun undo() {
        if (insertion != null) return undoInsertionStep()
        val prev = undoStack.lastOrNull() ?: return
        showing(prev.arrangement) {
            undoStack.removeLast()
            redoStack.addLast(snapshot())
            updateUndoFlags()
            restore(prev)
            status = null
        }
    }

    fun redo() {
        if (blockedByInsertion()) return
        val next = redoStack.lastOrNull() ?: return
        showing(next.arrangement) {
            redoStack.removeLast()
            undoStack.addLast(snapshot())
            updateUndoFlags()
            restore(next)
            status = null
        }
    }

    /** Shows [arr] under [name] (undoable), with the default outer face and a fitted view; [example] as [loadSet]. */
    fun load(name: String, arr: Arrangement, example: ExampleUrl? = null) = loadSet(name, ArrangementSet.of(listOf(arr)), example = example)

    /**
     * Loads all arrangements of a file or an example set (undoable) and shows member [start]; the
     * others are a click (or PageUp / PageDown) away, as PoCoView's sets. [example] is the example for
     * the page URL ([exampleUrl]), null for a file or an import.
     */
    fun loadSet(name: String, arrangements: ArrangementSet, start: Int = 0, example: ExampleUrl? = null) {
        require(start in 0 until arrangements.size) { "no member ${start + 1} in ${arrangements.size}" }
        showing(arrangements[start]) {
            undoStack.addLast(snapshot())
            redoStack.clear()
            updateUndoFlags()
            restore(HistoryEntry(arrangements[start], name, example, null, initialSlots(arrangements[start].n), arrangements, start, emptyMap(), emptyMap()))
            savedEdits = emptyMap()
            drafts.clear()
            status = null
            requestFit()
            if (arrangements.size > 1) notify(NoticeKind.SETS, setsNotice(arrangements.size), setsNoticeOff) { setsNoticeOff = true }
            else dropNotices(NoticeKind.SETS)
        }
    }

    /**
     * Shows member [index] of the set (PoCoView's showSet): the shown member's edits are kept, and
     * the undo history, which belongs to one member, is cleared. An unapplied widget edit would be
     * lost: "Save changes?" asks first.
     */
    fun showSet(index: Int) {
        if (index !in 0 until arrangementSet.size || index == setIndex) return
        if (unappliedDraft) pendingLeave = { switchToSet(index) } else switchToSet(index)
    }

    private fun switchToSet(index: Int) = showing(member(index)) {
        val next = member(index)
        edits = storedEdits()
        editSlots = (editSlots + (setIndex to circleSlots)).filter { (i, slots) -> slots != initialSlots(member(i).n) }
        circleSlots = editSlots[index]?.takeIf { it.size == next.n } ?: initialSlots(next.n)
        setIndex = index
        arrangement = next
        outerKey = null
        endInsertion()
        closePseudolines()
        hoverFace = null
        menuHighlight = null
        graphHighlight = null
        drafts.clear()
        undoStack.clear()
        redoStack.clear()
        updateUndoFlags()
        status = null
        relayout()
        requestFit()
    }

    /** Loads member [index] of the bundled example [set] (undoable), as the Examples dialog's Load. */
    fun loadExample(set: ExampleSet, index: Int) =
        loadSet(set.name, ArrangementSet(set.size, set::colors, set::arrangement), index, example = ExampleUrl(set.name))

    /** Loads family [f] at [n] (undoable), as the Examples dialog's Load. */
    fun loadFamily(f: ArrangementFamily, n: Int) = load(f.arrangementName(n), f.generate(n), ExampleUrl(f.id, mapOf(FAMILY_N_PARAM to "$n")))

    /**
     * The loaded family and its n (from the Examples dialog, a link or the toolbar), also after edits;
     * null for anything else. The toolbar offers n there (spec 2026-12-16).
     */
    val loadedFamily: Pair<ArrangementFamily, Int>?
        get() {
            val e = example ?: return null
            val f = FAMILIES.firstOrNull { it.id == e.name } ?: return null
            val n = e.params[FAMILY_N_PARAM]?.toIntOrNull()?.takeIf(f::accepts) ?: return null
            return f to n
        }

    /** The loaded family at another [n]: generated and loaded as the Examples dialog's Load (undoable, "Save changes?" first). */
    fun changeFamilyN(n: Int) {
        val (f, current) = loadedFamily ?: return
        if (n != current && f.accepts(n)) leave { loadFamily(f, n) }
    }

    /** "Example not found: <name>" for a page URL, shown at the top of the Examples dialog (the status line is behind it). */
    var examplesNotice by mutableStateOf<String?>(null)

    /**
     * Opens the example a page URL names ([ExampleUrl]) instead of the start example, not undoable: a
     * set at member `number` (member 1 and a note if it is no member), a family by its id at `n`
     * (its default n and a note if `n` is out of range). Returns false, with [examplesNotice]
     * "Example not found", if no example has that name.
     */
    fun openExampleUrl(url: ExampleUrl): Boolean {
        val set = Examples.byName(url.name)
        val family = FAMILIES.firstOrNull { it.id == url.name }
        val warning = when {
            set != null -> {
                val typed = url.params[NUMBER_PARAM]
                val k = typed?.toIntOrNull()?.takeIf { it in 1..set.size }
                loadExample(set, (k ?: 1) - 1)
                if (typed != null && k == null) "${url.name} has no number $typed, showing number 1" else null
            }
            family != null -> {
                val typed = url.params[FAMILY_N_PARAM]
                val n = typed?.toIntOrNull()?.takeIf(family::accepts)
                loadFamily(family, n ?: defaultN(family))
                if (typed != null && n == null) "${url.name}: no n = $typed, showing n = ${defaultN(family)}" else null
            }
            else -> {
                examplesNotice = "Example not found: ${url.name}"
                return false
            }
        }
        if (warning != null) showNote(warning)
        undoStack.clear()
        updateUndoFlags()
        return true
    }

    /** [edits] with the shown member's. */
    private fun storedEdits(): Map<Int, Arrangement> =
        if (arrangement == arrangementSet[setIndex]) edits - setIndex else edits + (setIndex to arrangement)

    /** Opens a file: JSON, intersection sequences or sparse6 lines, every arrangement of it; errors go to the error dialog. */
    fun open(fileName: String, bytes: ByteArray) {
        try {
            val file = readArrangementFile(bytes.decodeToString())
            val read = file.arrangements
            loadSet(file.name ?: read.singleOrNull()?.name ?: fileName.substringBeforeLast('.'), ArrangementSet.read(read))
            showInfo("Opened $fileName" + if (read.size > 1) ": ${read.size} arrangements" else "")
        } catch (e: InvalidArrangementException) {
            error = "Cannot open $fileName: ${e.message}"
        }
    }

    /** The arrangements in pasted [text] (Import, format detected), or null after setting [error]. */
    fun parseImport(text: String): ArrangementFile? =
        try {
            readArrangementFile(text)
        } catch (e: InvalidArrangementException) {
            error = "Cannot import the text: ${e.message}"
            null
        }

    /** Loads what [parseImport] read (undoable). */
    fun loadImport(read: ArrangementFile) =
        loadSet(read.name ?: read.arrangements.singleOrNull()?.name ?: "imported", ArrangementSet.read(read.arrangements))

    /** The file name for saving, without extension. */
    val fileName: String get() = name.replace(Regex("[^A-Za-z0-9._#-]+"), "_")

    /** The suggested file name for saving as [format]. */
    fun saveName(format: FileFormat): String = "$fileName.${format.extension}"

    // ---- unsaved changes ---------------------------------------------------------------

    /** A member of the set differs from the last load or save (PoCoView's sets). */
    val arrangementUnsaved: Boolean
        get() = (edits.keys + savedEdits.keys + setIndex).any { member(it) != savedMember(it) }

    /**
     * The Encoding widget shows an edit that differs from the current arrangement's text (compared
     * live, as in PoCoView: after an undo a draft may equal it again). A model 1 edit is hidden, and
     * does not count, while the arrangement is not intersecting.
     */
    val unappliedDraft: Boolean
        get() = drafts.any { (format, text) -> format.availableFor(arrangement) && text != text(format) }

    /** The arrangement is unsaved or a widget has an unapplied edit. */
    val unsavedChanges: Boolean get() = arrangementUnsaved || unappliedDraft

    /**
     * What Load / Import / Open file or closing the app wants to do once the user has answered
     * "Save changes?" (PoCoView's); the dialog shows while it is set.
     */
    var pendingLeave by mutableStateOf<(() -> Unit)?>(null)
        private set

    /** Runs [action] (which replaces the arrangement or quits), asking "Save changes?" first if there are unsaved changes. */
    fun leave(action: () -> Unit) {
        if (unsavedChanges) pendingLeave = action else action()
    }

    /** "Discard": drops the changes and goes on with the pending action. */
    fun discardAndLeave() {
        val action = pendingLeave ?: return
        pendingLeave = null
        action()
    }

    fun cancelLeave() {
        pendingLeave = null
    }

    /** The members being written by the file save in progress ([beginSave] .. [fileSaved]). */
    private var saving: List<Arrangement>? = null

    /** The file content to save as [format], every member of the set; [fileSaved] reports how the save ended. */
    fun beginSave(format: FileFormat): ByteArray {
        val all = (0 until arrangementSet.size).map(::member)
        saving = all
        return arrangementsFile(name, all, format) { i -> arrangementSet.colors(i)?.takeIf { all[i] == arrangementSet[i] } }.encodeToByteArray()
    }

    /**
     * A file save finished as [fileName], or was canceled or failed (null). The saved arrangement
     * is the new clean state; a pending action goes on once nothing is unsaved (else "Save
     * changes?" stays), a canceled or failed save cancels it.
     */
    fun fileSaved(fileName: String?) {
        val done = saving
        saving = null
        if (fileName == null) {
            cancelLeave()
            return
        }
        if (done != null) savedEdits = done.withIndex().filter { (i, arr) -> arr != arrangementSet[i] }.associate { it.index to it.value }
        showInfo("Saved $fileName")
        if (!unsavedChanges) discardAndLeave()
    }

    // ---- text forms ----------------------------------------------------------------------

    /** The texts of the current arrangement, computed once per arrangement (model 2 of n = 42 is long). */
    private var texts: Pair<Arrangement, MutableMap<TextFormat, String>>? = null

    /** The current arrangement in [format] (Export, the Encoding widget); see [TextFormat.availableFor]. */
    fun text(format: TextFormat): String {
        val cache = texts?.takeIf { it.first == arrangement }?.second ?: mutableMapOf<TextFormat, String>().also { texts = arrangement to it }
        return cache.getOrPut(format) { format.write(arrangement) }
    }

    /** A widget edit of the [format] text; text equal to the current one is no draft. */
    fun editDraft(format: TextFormat, text: String) {
        if (format.availableFor(arrangement) && text == text(format)) drafts.remove(format) else drafts[format] = text
    }

    fun revertDraft(format: TextFormat) {
        drafts.remove(format)
    }

    /**
     * Applies the edited [format] text (undoable) and fits the view. Invalid text goes to the error dialog with the
     * reason (sequences: the Linhart-Ortner condition that fails) and the draft stays.
     */
    fun applyDraft(format: TextFormat) {
        val text = drafts[format] ?: return
        if (blockedByInsertion()) return
        val next = try {
            format.read(text)
        } catch (e: InvalidArrangementException) {
            error = "Cannot apply the ${format.label.lowercase()}: ${e.message}"
            return
        }
        drafts.remove(format)
        if (next == arrangement) return
        change(next, "Applied the ${format.label.lowercase()}")
        // as PoCoView's Apply: a fresh fit (and the automatic fit on resize again)
        requestFit()
    }

    /**
     * A click on face [f] of the [drawing] (the outer face too): a triangle flips, a digon
     * collapses, a face with exactly one digon create does it (with several, the canvas opens a
     * menu instead); other faces do nothing. Ignored while the drawing still shows a previous
     * arrangement.
     */
    fun clickFace(f: Int) {
        if (outerFace == null) return
        when (arrangement.faces.getOrNull(f)?.size) {
            null -> return
            3 -> flipTriangle(f)
            2 -> collapseDigon(f)
            else -> actions.createsIn(f).singleOrNull()?.let(::createDigon)
        }
    }

    /**
     * Replaces the arrangement by [next], which is it without circle [i] (undoable; [removeCircle]): the removed circle's color slot is freed, the others keep theirs.
     */
    fun changeRemovingCircle(next: Arrangement, i: Int, info: String) {
        require(next.n == arrangement.n - 1) { "removing a circle leaves ${arrangement.n - 1} circles, not ${next.n}" }
        change(next, info, slotsAfterRemove(circleSlots, i))
    }

    /**
     * Replaces the arrangement by [next], which is it with one more circle as the last one
     * (undoable; the closing [stepInsertion]): the new circle gets the smallest free slot.
     */
    fun changeAddingCircle(next: Arrangement, info: String) {
        require(next.n == arrangement.n + 1) { "adding a circle gives ${arrangement.n + 1} circles, not ${next.n}" }
        change(next, info, slotsAfterAdd(circleSlots))
    }

    // ---- remove and insert a circle -------------------------------------------------------

    /**
     * Why circle [c] cannot be removed (the canvas menu shows it), or null: the rest would be
     * disconnected, or fewer than 2 circles.
     */
    fun removeCircleReason(c: Int): String? = when {
        arrangement.n <= 2 -> "needs at least 2 circles"
        c !in 0 until arrangement.n -> "no circle ${c + 1}"
        arrangement.removeCircle(c) == null -> "would disconnect the arrangement"
        else -> null
    }

    /** Removes circle [c] (undoable); its color slot is freed, the others keep theirs. */
    fun removeCircle(c: Int) {
        if (c !in 0 until arrangement.n) return
        val next = arrangement.removeCircle(c)
        if (next == null) {
            showNote("Cannot remove circle ${c + 1}: ${removeCircleReason(c)}")
            return
        }
        changeRemovingCircle(next, c, "Removed circle ${c + 1}")
    }

    /**
     * The pseudocircle being threaded in (insert mode), or null. While it is set the canvas offers
     * its candidate moves and every other edit is refused; a load or a set step ends it ([undo]
     * takes back a step of it).
     */
    var insertion by mutableStateOf<CircleInsertion?>(null)
        private set

    /**
     * Where the points of the [insertion] lie, one per point: the fraction of its arc from the
     * arc's crossing k (see [InsertionPicture]); where the user clicked, kept when more points come.
     */
    var insertionAt by mutableStateOf<List<Double>>(emptyList())
        private set

    /**
     * Starts threading a new pseudocircle at a point inside the edge of [dart] (insert mode), at
     * fraction [at] of its arc (where the user right-clicked; the middle if null).
     */
    fun startInsertion(dart: Int, at: Double? = null) {
        if (insertion != null || dart !in 0 until arrangement.dartCount) return
        insertion = CircleInsertion.start(arrangement, dart)
        insertionAt = listOf(InsertionPicture.startFraction(at))
        hoverFace = null
        menuHighlight = null
    }

    /**
     * One move of the insertion (a candidate), a crossing at fraction [at] of its arc (where the
     * user clicked, kept inside the crossed part; its middle if null). When it closes the curve the
     * new circle is added (one undoable change, the new circle gets the smallest free color slot)
     * and the mode ends.
     */
    fun stepInsertion(move: InsertionMove, at: Double? = null) {
        val ins = insertion ?: return
        if (ins.arrangement != arrangement || move !in ins.candidates) return
        val next = ins.step(move)
        if (!next.isClosed) {
            if (move is InsertionMove.Cross) insertionAt = insertionAt + InsertionPicture.place(ins, insertionAt, move, at)
            insertion = next
            return
        }
        endInsertion()
        val result = try {
            next.result()
        } catch (e: InvalidArrangementException) {
            showNote("Cannot insert the pseudocircle: ${e.message}")
            return
        } ?: return
        changeAddingCircle(result, "Inserted circle ${result.n}")
    }

    /** Takes back the last move of the insertion (nothing at its start). */
    fun undoInsertionStep() {
        val back = insertion?.let { it.previous ?: it } ?: return
        insertion = back
        insertionAt = insertionAt.take(back.points.size)
    }

    /** Leaves insert mode (no picture state stays behind). */
    private fun endInsertion() {
        insertion = null
        insertionAt = emptyList()
    }

    /** A click in insert mode that is no move: says what to click. */
    fun missInsertion() {
        if (insertion != null) showInfo("Click a highlighted edge")
    }

    /** Leaves insert mode without a change. */
    fun cancelInsertion() {
        if (insertion == null) return
        endInsertion()
        showInfo("Canceled the new pseudocircle")
    }

    // ---- pseudolines: a great circle at infinity --------------------------------------

    /**
     * The pseudoline view of a great-pseudocircle arrangement (Felsner, Scheucher): [view] with its
     * circle at infinity, the hemisphere on its left as a Tutte embedding with the 2n - 2 crossings on
     * the circle as a regular polygon, at the vertex [positions].
     */
    class PseudolinePicture(val view: PseudolineView, val positions: DoubleArray)

    /** The circle at infinity of the pseudoline view, or null (the usual drawing). */
    var pseudolineCircle by mutableStateOf<Int?>(null)
        private set

    /** The pseudoline view's drawing, null while it is computed. */
    var pseudolines by mutableStateOf<PseudolinePicture?>(null)
        private set

    private var pseudolineJob: Job? = null

    /** Why the arrangement has no pseudoline view (the arc menu shows it), or null. */
    fun pseudolineReason(): String? = if (arrangement.isGreat) null else "needs great pseudocircles"

    /** Shows the arrangement as pseudolines with circle [c] at infinity (only for great arrangements). */
    fun showPseudolines(c: Int) {
        val arr = arrangement
        if (pseudolineReason() != null || c !in 0 until arr.n || blockedByInsertion()) return
        closeSphere()
        pseudolineJob?.cancel()
        pseudolineCircle = c
        pseudolines = null
        val settings = layoutSettings
        pseudolineJob = scope.launch {
            val picture = withContext(layoutContext) {
                val view = PseudolineView(arr, c)
                val tutte = IteratedTutte(view.problem, settings)
                while (!tutte.step()) yield()
                PseudolinePicture(view, tutte.positions.copyOf())
            }
            if (arrangement == arr && pseudolineCircle == c) pseudolines = picture
        }
        showInfo("Circle ${c + 1} at infinity")
    }

    /** Back to the usual drawing (also after a load, an edit, undo or a set step). */
    fun closePseudolines() {
        pseudolineJob?.cancel()
        pseudolineJob = null
        pseudolineCircle = null
        pseudolines = null
    }

    /** Waits until the pseudoline view is computed (tests). */
    suspend fun awaitPseudolines() {
        pseudolineJob?.join()
    }

    /** True (with a note) while a pseudocircle is threaded in: other edits wait until it is done or canceled. */
    private fun blockedByInsertion(): Boolean {
        if (insertion == null) return false
        showNote("Finish or cancel the new pseudocircle first")
        return true
    }

    /** Digon create (undoable): circles i and j get two crossings and a digon in the face. */
    fun createDigon(op: DigonCreate) {
        val next = try {
            arrangement.digonCreate(op)
        } catch (e: IllegalArgumentException) {
            showNote("Cannot create the digon: ${e.message}")
            return
        }
        change(next, "Created a digon of ${op.i + 1} and ${op.j + 1}")
    }

    /** Triangle flip of face [f] (undoable). */
    fun flipTriangle(f: Int) {
        if (arrangement.faces.getOrNull(f)?.size != 3) return
        try {
            change(arrangement.triangleFlip(f), "Flipped a triangle")
        } catch (e: InvalidArrangementException) {
            showNote("Cannot flip: ${e.message}")
        }
    }

    /** Digon collapse of face [f] (undoable); refused if the arrangement would fall apart. */
    fun collapseDigon(f: Int) {
        if (arrangement.faces.getOrNull(f)?.size != 2) return
        val next = try {
            arrangement.digonCollapse(f)
        } catch (e: InvalidArrangementException) {
            showNote("Cannot collapse: ${e.message}")
            return
        }
        if (next == null) {
            showNote("the arrangement would fall apart")
            return
        }
        change(next, "Collapsed a digon")
    }

    companion object {
        /** How long a [StatusMessage.transient] message stays. */
        const val INFO_DURATION_MS = 3000L

        /** Display settings are stored this long after their last change. */
        private const val PREF_SAVE_DELAY_MS = 500L

        private const val MAX_UNDO = 500

        const val DEFAULT_LINE_WIDTH = 5f
        val LINE_WIDTH_RANGE = 0.5f..8f

        /** Widgets open at a time by default (PoCoView's). */
        const val DEFAULT_MAX_WIDGETS = 2

        /** Drawings kept for undo / redo and switching back and forth. */
        private const val CACHE_SIZE = 32

        /** Sphere drawings kept (undo / redo and set steps are instant). */
        private const val SPHERE_CACHE_SIZE = 8

        /** The model 1 safety net checks an intersecting arrangement up to this many circles (n = 12: well under 0.1 s). */
        private const val CHECK_MAX_N = 12
    }
}

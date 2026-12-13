package org.bytefred.arrview.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.CircleInsertion
import org.bytefred.arrview.core.Cubic
import org.bytefred.arrview.core.Drawing
import org.bytefred.arrview.core.InsertionMove
import org.bytefred.arrview.core.InsertionPicture
import org.bytefred.arrview.core.Point
import org.bytefred.arrview.core.arcOfDart
import org.bytefred.arrview.core.canBeOuter
import org.bytefred.arrview.core.initialSlots
import org.bytefred.arrview.core.slotsAfterAdd
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow

/** World (drawing coordinates, y up) <-> screen (pixels, y down): screen = origin + (x, -y) * scale. */
class ViewTransform {
    var scale by mutableDoubleStateOf(1.0)
    var ox by mutableDoubleStateOf(0.0)
    var oy by mutableDoubleStateOf(0.0)
    var size by mutableStateOf(IntSize.Zero)

    /** The [AppState.fitRequest] this view was last fitted for: a re-created canvas keeps the zoom. */
    var fittedRequest = -1

    /**
     * Number of circles of the drawing last fitted: until the user zooms or pans, a drawing with
     * another number (a circle removed or inserted, or that undone) is fitted again.
     */
    var fittedCircles = -1
        private set

    /**
     * The user zoomed or panned since the last fit: a new canvas size keeps the view. Until then the
     * view is refitted on every size change. Editing (flips, collapses, creates) does not count.
     */
    var userAdjusted = false
        private set

    fun toScreen(p: Point) = Offset((ox + p.x * scale).toFloat(), (oy - p.y * scale).toFloat())
    fun toWorld(s: Offset) = Point((s.x - ox) / scale, (oy - s.y) / scale)

    fun zoomAt(anchor: Offset, factor: Double) {
        userAdjusted = true
        val f = factor.coerceIn(0.02, 50.0)
        val newScale = (scale * f).coerceIn(1e-3, 1e7)
        val k = newScale / scale
        ox = anchor.x - (anchor.x - ox) * k
        oy = anchor.y - (anchor.y - oy) * k
        scale = newScale
    }

    fun pan(dx: Double, dy: Double) {
        userAdjusted = true
        ox += dx
        oy += dy
    }

    /**
     * New canvas size (window resize, the insert bar, a widget opened or closed, a divider moved):
     * refit to [drawing] (the shown one, null while there is none) unless the user zoomed or panned
     * since the last fit; then the view keeps its center.
     */
    fun resize(newSize: IntSize, drawing: Drawing?) {
        // keep the last real size while the canvas is squeezed to nothing
        if (newSize.width == 0 || newSize.height == 0) return
        val old = size
        size = newSize
        if (old == IntSize.Zero || newSize == old) return
        if (!userAdjusted && drawing != null) fit(drawing)
        else {
            ox += (newSize.width - old.width) / 2.0
            oy += (newSize.height - old.height) / 2.0
        }
    }

    fun zoomCenter(factor: Double) = zoomAt(Offset(size.width / 2f, size.height / 2f), factor)

    /** Shows [drawing] in the middle, with room for the labels around it. */
    fun fit(drawing: Drawing) {
        if (size.width == 0 || size.height == 0) return
        fit(drawing.bounds)
        fittedCircles = drawing.arrangement.n
    }

    /** Shows the box (minX, minY, maxX, maxY) in the middle, with room for the labels around it. */
    fun fit(bounds: DoubleArray) {
        if (size.width == 0 || size.height == 0) return
        userAdjusted = false
        val (minX, minY, maxX, maxY) = bounds.toList()
        val w = maxOf(1e-9, maxX - minX)
        val h = maxOf(1e-9, maxY - minY)
        // room for the labels, and on a large canvas for the box of the insert mode's outer chords
        val room = InsertionPicture.BOX_MARGIN * maxOf(w, h)
        scale = minOf(
            (size.width - 2 * FIT_MARGIN) / w, (size.height - 2 * FIT_MARGIN) / h,
            size.width / (w + 2 * room), size.height / (h + 2 * room),
        ).coerceAtLeast(1e-3)
        ox = size.width / 2.0 - (minX + maxX) / 2 * scale
        oy = size.height / 2.0 + (minY + maxY) / 2 * scale
    }

    private companion object {
        /** Pixels left free around the drawing (labels). */
        const val FIT_MARGIN = 36.0
    }
}


internal val TRIANGLE_FILL = Color(0xFFFFE3A3)
internal val DIGON_FILL = Color(0xFFC9D8F7)
internal val DIGON_MARK = Color(0xFF5577CC)
private val HOVER_FILL = Color(0x332F5D62)

/** Pixels a press may move and still be a click. */
private const val TOUCH_SLOP = 4f

/** Pixels around a model 1 touching point that hit its digon. */
private const val TOUCH_RADIUS = 10.0

/** Pixels around an arc that hit it (right-click, long press; see [canvasTarget]). */
private const val ARC_RADIUS = 8.0

/** Pixels around a candidate piece or the start point that pick it in insert mode. */
private const val PICK_RADIUS = 12.0

/** Milliseconds of one breath (in or out) of the candidates in insert mode. */
private const val BREATH_MS = 700

/** Radius of the start point of a new curve. */
private const val START_DOT = 5f


/** Width of a highlighted side under its curve. */
private const val SIDE_WIDTH = 10f

/**
 * The drawing of the arrangement: faces (triangles and digons filled), the curves and their labels.
 * Click a triangle to flip it, a digon to collapse it; right-click (or long press) a face for its
 * menu (also "Make outer face"), an arc for its circle's menu (insert a pseudocircle, remove the
 * circle); drag to pan, wheel to zoom. In insert mode ([AppState.insertion]) a click on a
 * highlighted arc piece or the start point is the next move.
 */
@Composable
fun ArrangementCanvas(state: AppState, view: ViewTransform, modifier: Modifier = Modifier, onInteract: () -> Unit = {}) {
    val st by rememberUpdatedState(state)
    val textMeasurer = rememberTextMeasurer()
    val drawing = state.drawing

    // fit on request once the canvas has a size and the drawing of the current arrangement (not the
    // previous one while the new layout is computed); a later resize refits until the user zooms or
    // pans, and so does a drawing with another number of circles (its size differs; a resize by the
    // insert bar may have fitted the previous drawing meanwhile)
    val ready = view.size.width > 0 && view.size.height > 0 && state.currentDrawing != null
    LaunchedEffect(state.fitRequest, ready, state.currentDrawing) {
        val d = st.currentDrawing
        if (!ready || d == null) return@LaunchedEffect
        if (view.fittedRequest != st.fitRequest) {
            view.fit(d)
            view.fittedRequest = st.fitRequest
        } else if (!view.userAdjusted && view.fittedCircles != d.arrangement.n) view.fit(d)
    }

    // the face or arc whose context menu is open (right-click or long press on it) and where it opens
    val gestures = LocalMenuGestures.current
    var canvasMenu by remember { mutableStateOf<Triple<Arrangement, CanvasTarget, Offset>?>(null) }
    // the face with several digon creates whose menu is open, where it opens and for which
    // arrangement (not a remember key: the pointer handler below keeps the state object it saw first)
    var createMenu by remember { mutableStateOf<Triple<Arrangement, Int, Offset>?>(null) }

    /** The face at a screen position, if the drawing shows the current arrangement. */
    fun hit(pos: Offset): Int? {
        val d = st.drawing ?: return null
        if (d.arrangement != st.arrangement) return null
        return d.faceAt(view.toWorld(pos), TOUCH_RADIUS / view.scale)
    }

    /** The face or arc a right-click or long press at a screen position is for (see [canvasTarget]). */
    fun target(pos: Offset): CanvasTarget? {
        val d = st.drawing ?: return null
        if (d.arrangement != st.arrangement) return null
        return canvasTarget(d, view.toWorld(pos), view.scale)
    }

    // insert mode: the new curve and its candidates over the drawing (null if the drawing is stale)
    val insertion = state.insertion
    // the previous picture lends its chords of faces that did not change
    val last = remember { LastPicture() }
    // the circle numbers as the chords' obstacles, seen at the view's scale rounded down to a power of
    // LABEL_SCALE_STEP (a bit larger than drawn): only a zoom across a step renews them (and the chords)
    val scaleStep by remember(view) { derivedStateOf { floor(ln(view.scale) / ln(LABEL_SCALE_STEP)).toInt() } }
    val sized = view.size != IntSize.Zero
    val labelDiscs = remember(drawing, insertion != null, scaleStep, sized) {
        if (drawing == null || insertion == null || !sized) emptyList()
        else InsertionPicture.labelDiscs(drawing, LABEL_SCALE_STEP.pow(scaleStep), LABEL_OFFSET, List(drawing.labels.size) { c -> labelRadius(textMeasurer, c) })
    }
    val picture = remember(drawing, insertion, state.insertionAt, labelDiscs) {
        insertionPicture(drawing, insertion, state.insertionAt, last.picture, labelDiscs).also { last.picture = it }
    }
    val currentPicture by rememberUpdatedState(picture)
    // the candidate under the mouse (drawn stronger)
    var hoverMove by remember { mutableStateOf<InsertionMove?>(null) }

    /** The picture of the current insertion, if it is drawn. */
    fun shownPicture(): InsertionPicture? = currentPicture?.takeIf { it.insertion == st.insertion }

    /** The insertion move a click at a screen position means, if any. */
    fun moveAt(pos: Offset): InsertionMove? = shownPicture()?.moveAt(view.toWorld(pos), PICK_RADIUS / view.scale)

    /** A click at a screen position in insert mode: the move there, the point where clicked; else a note. */
    fun clickInInsertMode(pos: Offset) {
        val pic = shownPicture() ?: return
        when (val move = moveAt(pos)) {
            null -> st.missInsertion()
            is InsertionMove.Cross -> st.stepInsertion(move, pic.placeAt(move, view.toWorld(pos)))
            else -> st.stepInsertion(move)
        }
    }

    // the candidates breathe (alpha and width) while threading
    val breath = if (insertion != null) {
        rememberInfiniteTransition(label = "breath").animateFloat(0f, 1f, infiniteRepeatable(tween(BREATH_MS), RepeatMode.Reverse), label = "breath")
    } else null

    // in insert mode its bar above the canvas (not over it: it would hide candidates)
    Column(modifier.fillMaxSize()) {
        if (insertion != null) InsertBar(state, insertion, picture?.canClose == true)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .testTag("canvas")
                    .clipToBounds()
                    .background(MaterialTheme.colorScheme.surface)
                    .onSizeChanged { view.resize(it, st.drawing) }
                    .pointerInput(gestures) {
                        awaitPointerEventScope {
                            var down: Offset? = null
                            var last = Offset.Zero
                            var moved = false
                            var pinchDist = 0f
                            var pinchCenter = Offset.Zero
                            // a one-finger press held still until then is a long press (event time)
                            var longPressAt: Long? = null
                            var lastTime = 0L
                            while (true) {
                                val deadline = longPressAt?.takeIf { down != null && !moved }
                                val ev = if (deadline == null) awaitPointerEvent()
                                else withTimeoutOrNull((deadline - lastTime).coerceAtLeast(0L)) { awaitPointerEvent() }
                                if (ev == null) {
                                    // long press: the menu like a right-click, the release then does nothing
                                    // (nothing in insert mode)
                                    longPressAt = null
                                    val at = down
                                    val t = if (at != null && st.insertion == null) target(at) else null
                                    if (at != null && t != null) { canvasMenu = Triple(st.arrangement, t, at); down = null }
                                    continue
                                }
                                lastTime = ev.changes.first().uptimeMillis
                                val pressed = ev.changes.filter { it.pressed }
                                when (ev.type) {
                                    PointerEventType.Scroll -> {
                                        val c = ev.changes.first()
                                        // mouse wheels report about 1 per notch; some browsers report pixels
                                        val dy = c.scrollDelta.y.toDouble()
                                        val notches = (if (abs(dy) >= 10) dy / 100 else dy).coerceIn(-5.0, 5.0)
                                        view.zoomAt(c.position, 1.15.pow(-notches))
                                        c.consume()
                                    }
                                    PointerEventType.Press -> {
                                        if (st.consumeMenuPress()) {
                                            // the press only closes the open menu (its popup is not focusable)
                                            st.openMenu = null
                                            down = null
                                        } else {
                                            onInteract()
                                            if (gestures.rightClick && (ev.buttons.isSecondaryPressed || ctrlClickIsRightClick && ev.keyboardModifiers.isCtrlPressed)) {
                                                down = null
                                                if (pressed.size == 1 && st.insertion == null) target(pressed[0].position)?.let { canvasMenu = Triple(st.arrangement, it, pressed[0].position) }
                                            } else if (pressed.size == 1) {
                                                down = pressed[0].position
                                                last = pressed[0].position
                                                moved = false
                                                // only a finger or a pen (PoCoView's): a mouse has the right-click,
                                                // and a mouse button held still must stay a click
                                                val touch = pressed[0].type == PointerType.Touch || pressed[0].type == PointerType.Stylus
                                                longPressAt = if (gestures.longPress && touch) lastTime + viewConfiguration.longPressTimeoutMillis else null
                                            } else if (pressed.size == 2) {
                                                // second finger: pinch zoom + two-finger pan
                                                moved = true
                                                pinchDist = (pressed[0].position - pressed[1].position).getDistance()
                                                pinchCenter = (pressed[0].position + pressed[1].position) / 2f
                                            }
                                        }
                                        ev.changes.forEach { it.consume() }
                                    }
                                    PointerEventType.Move -> {
                                        if (pressed.size >= 2) {
                                            val d = (pressed[0].position - pressed[1].position).getDistance()
                                            val center = (pressed[0].position + pressed[1].position) / 2f
                                            view.pan((center.x - pinchCenter.x).toDouble(), (center.y - pinchCenter.y).toDouble())
                                            if (pinchDist > 0f && d > 0f) view.zoomAt(center, (d / pinchDist).toDouble())
                                            pinchDist = d
                                            pinchCenter = center
                                        } else if (pressed.size == 1 && down != null) {
                                            val pos = pressed[0].position
                                            if (!moved && (pos - down).getDistance() > TOUCH_SLOP) moved = true
                                            if (moved) {
                                                view.pan((pos.x - last.x).toDouble(), (pos.y - last.y).toDouble())
                                            }
                                            last = pos
                                        } else if (pressed.isEmpty()) {
                                            val at = ev.changes.firstOrNull()?.position
                                            if (st.insertion != null) {
                                                st.hoverFace = null
                                                hoverMove = at?.let(::moveAt)
                                            } else st.hoverFace = at?.let(::hit)
                                        }
                                        ev.changes.forEach { it.consume() }
                                    }
                                    PointerEventType.Release -> {
                                        if (pressed.isEmpty()) {
                                            val start = down
                                            if (start != null && !moved) {
                                                if (st.insertion != null) clickInInsertMode(start)
                                                else hit(start)?.let { f ->
                                                    if (st.actions.createsIn(f).size >= 2) createMenu = Triple(st.arrangement, f, start)
                                                    else st.clickFace(f)
                                                }
                                            }
                                            down = null
                                            pinchDist = 0f
                                        } else {
                                            // back from pinch to one finger: continue panning from here
                                            last = pressed[0].position
                                            pinchDist = 0f
                                        }
                                        ev.changes.forEach { it.consume() }
                                    }
                                    PointerEventType.Exit -> {
                                        st.hoverFace = null
                                        hoverMove = null
                                    }
                                }
                            }
                        }
                    },
            ) {
                if (drawing != null) {
                    val current = drawing.arrangement == state.arrangement
                    val hover = state.hoverFace.takeIf { current }
                    val pic = picture?.takeIf { current }
                    drawArrangement(drawing, view, hover, state.menuHighlight.takeIf { current }, state.colorScheme, state.circleSlots, state.lineWidth) {
                        if (pic != null) drawCandidates(pic, view, breath?.value ?: 1f, hoverMove)
                    }
                    if (pic != null) {
                        val arr = drawing.arrangement
                        val color = state.colorScheme.color(arr.n, arr.n + 1, slotsAfterAdd(state.circleSlots.takeIf { it.size == arr.n } ?: initialSlots(arr.n)))
                        drawNewCurve(pic, view, color, state.lineWidth, breath?.value ?: 1f, hoverMove == InsertionMove.Close)
                    }
                    // crossings colored in the data (JSON "crossingColors", e.g. the triangle-saturated
                    // examples) while the arrangement is unedited
                    if (current) state.crossingColors?.let { drawCrossingColors(drawing, view, it) }
                    // "!" in the hovered cell when a click does something there; for the outer face in a corner
                    if (hover != null && state.actions.hasAction(hover)) {
                        if (hover == drawing.outerFace) {
                            outerMarkCorner(drawing, view, size.width, size.height)?.let { drawActionMark(it) }
                        } else drawing.interiorPoint(hover)?.let { p ->
                            val shift = if (hover in drawing.touchings) Offset(0f, -MARK_LIFT) else Offset.Zero
                            drawActionMark(view.toScreen(p) + shift)
                        }
                    }
                }
                drawing?.labels?.forEachIndexed { c, (at, outward) ->
                    val s = view.toScreen(at) + Offset((outward.x * LABEL_OFFSET).toFloat(), (-outward.y * LABEL_OFFSET).toFloat())
                    val layout = textMeasurer.measure("${c + 1}", LABEL_STYLE.copy(color = state.colorScheme.color(c, drawing.arrangement.n, state.circleSlots)))
                    val topLeft = s - Offset(layout.size.width / 2f, layout.size.height / 2f)
                    // only labels inside the canvas: drawText needs room right of / below its position
                    if (topLeft.x >= 0f && topLeft.y >= 0f && topLeft.x + layout.size.width < size.width && topLeft.y + layout.size.height < size.height)
                        drawText(layout, topLeft = topLeft)
                }
            }
            // menus of a previous arrangement are dropped
            LaunchedEffect(state.arrangement) {
                if (createMenu?.first != state.arrangement) createMenu = null
                if (canvasMenu?.first != state.arrangement) canvasMenu = null
            }
            // the piece under the mouse belongs to the previous step
            LaunchedEffect(insertion) { hoverMove = null }
            canvasMenu?.takeIf { it.first == state.arrangement }?.let { (_, t, at) ->
                when (t) {
                    is CanvasTarget.Face -> FaceMenu(state, t.face, at) { canvasMenu = null }
                    is CanvasTarget.Arc -> {
                        // where on the arc the menu was opened: there the new curve starts
                        val line = drawing?.takeIf { it.arrangement == state.arrangement }?.arcLines?.getOrNull(t.arc)
                        val fraction = line?.let { InsertionPicture.fractionOn(it, view.toWorld(at)) }
                        ArcMenu(state, t.arc, at, fraction) { canvasMenu = null }
                    }
                }
            }
            createMenu?.takeIf { it.first == state.arrangement }?.let { (_, f, at) ->
                val entries = remember(state.arrangement, f) { state.createEntries(f) }
                if (entries.isNotEmpty()) ActionMenu(state, at, state.createHeading(f), entries) { createMenu = null }
            }
        }
    }
}

/** Pixels between a curve and its label. */
internal const val LABEL_OFFSET = 14.0

/** The circle numbers on the canvas. */
internal val LABEL_STYLE = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)

/** The insert mode chords keep out of the labels as seen at a scale; a zoom by this factor renews that. */
private const val LABEL_SCALE_STEP = 1.25

/** Pixels around the middle of label [c] (its number) that its text covers. */
private fun labelRadius(textMeasurer: TextMeasurer, c: Int): Double =
    textMeasurer.measure("${c + 1}", LABEL_STYLE).size.let { hypot(it.width.toDouble(), it.height.toDouble()) / 2 }

/**
 * The context menu of face [f] at [at]: what can be done with it (Flip triangle, Collapse digon,
 * its digon creates with submenus, Make outer face).
 */
@Composable
private fun FaceMenu(state: AppState, f: Int, at: Offset, close: () -> Unit) {
    val arr = state.arrangement
    val size = arr.faces.getOrNull(f)?.size ?: return
    val outer = f == state.outerFace
    val entries = remember(arr, f, outer, state.model) {
        val cell = Highlight(setOf(f))
        buildList {
            if (size == 3) add(MenuNode("Flip triangle", cell) { state.flipTriangle(f) })
            if (size == 2) add(MenuNode("Collapse digon", cell) { state.collapseDigon(f) })
            addAll(state.faceCreateEntries(f))
            if (!outer && arr.canBeOuter(f, state.model)) add(MenuNode("Make outer face", cell) { state.makeOuterFace(f) })
        }
    }
    ActionMenu(state, at, faceName(size) + if (outer) " (outer face)" else "", entries, close)
}

/**
 * The context menu of arc [k] (from crossing k along its circle) at [at]: "Insert pseudocircle
 * here" starts insert mode on it, at [fraction] of the arc (where the menu was opened), "Remove
 * circle i" removes its circle (disabled with the reason when the rest would not be an arrangement),
 * "View arrangement of pseudolines" opens the pseudoline view with circle i at infinity (great arrangements only).
 */
@Composable
private fun ArcMenu(state: AppState, k: Int, at: Offset, fraction: Double?, close: () -> Unit) {
    val arr = state.arrangement
    if (k !in 0 until arr.size) return
    val c = arr.circleOfCrossing(k)
    val entries = remember(arr, k, fraction) {
        val reason = state.removeCircleReason(c)
        val lines = state.pseudolineReason()
        val circle = (arr.offset(c) until arr.offset(c + 1)).map { 2 * it }.toSet()
        listOf(
            MenuNode("Insert pseudocircle here", Highlight(emptySet(), setOf(2 * k))) { state.startInsertion(2 * k, fraction) },
            MenuNode("Remove circle ${c + 1}", Highlight(emptySet(), circle), enabled = reason == null, detail = reason) { state.removeCircle(c) },
            MenuNode("View arrangement of pseudolines", Highlight(emptySet(), circle), enabled = lines == null, detail = lines) {
                state.showPseudolines(c)
            },
        )
    }
    ActionMenu(state, at, "Circle ${c + 1}", entries, close)
}

/**
 * The bar above the canvas in insert mode: what to do, Undo step (also Backspace, Ctrl+Z) and Cancel
 * (also Esc).
 */
@Composable
private fun InsertBar(state: AppState, insertion: CircleInsertion, canClose: Boolean) {
    Surface(Modifier.fillMaxWidth().testTag("insert-bar"), color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Inserting a pseudocircle: click a highlighted edge" + if (canClose) " or the start point to close" else "",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = state::undoInsertionStep, enabled = insertion.previous != null, modifier = Modifier.testTag("insert-undo")) { Text("Undo step") }
            TextButton(onClick = state::cancelInsertion, modifier = Modifier.testTag("insert-cancel")) { Text("Cancel") }
        }
    }
}

/** What a right-click or long press on the canvas is for: a face or an arc (k, from crossing k). */
internal sealed interface CanvasTarget {
    data class Face(val face: Int) : CanvasTarget
    data class Arc(val arc: Int) : CanvasTarget
}

/**
 * The target of a right-click or long press at [p] (world) when the view has [scale] pixels per
 * unit: a model 1 digon within [TOUCH_RADIUS] pixels of its touching point; else an arc within
 * [ARC_RADIUS] pixels, but at most a third of the inradius of its thinner side, so a thin face's
 * inside still opens the face menu; else the face at [p].
 */
internal fun canvasTarget(d: Drawing, p: Point, scale: Double): CanvasTarget {
    val f = d.faceAt(p, TOUCH_RADIUS / scale)
    if (f in d.touchings) return CanvasTarget.Face(f)
    val (k, dist) = d.arcAt(p, ARC_RADIUS / scale) ?: return CanvasTarget.Face(f)
    val arr = d.arrangement
    val sides = listOf(arr.faceOfDart[2 * k], arr.faceOfDart[arr.alpha(2 * k)]).filter { it !in d.touchings }
    val thin = (sides.minOfOrNull { d.inradius(it) } ?: 0.0) * scale
    return if (dist * scale <= minOf(ARC_RADIUS, thin / 3)) CanvasTarget.Arc(k) else CanvasTarget.Face(f)
}

/** The insert mode picture drawn last (the next one reuses its chords). */
private class LastPicture {
    var picture: InsertionPicture? = null
}

/**
 * The picture of [insertion] over [drawing] with its points at [at], its chords out of the [labels]
 * (reusing [reuse]'s chords where they did not change), or null if there is none or the drawing
 * shows another arrangement.
 */
private fun insertionPicture(
    drawing: Drawing?, insertion: CircleInsertion?, at: List<Double>, reuse: InsertionPicture?, labels: List<InsertionPicture.Disc>,
): InsertionPicture? {
    if (drawing == null || insertion == null || drawing.arrangement != insertion.arrangement) return null
    return try {
        InsertionPicture(drawing, insertion, at, reuse, labels)
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** A polyline (world) as a path in screen coordinates. */
private fun linePath(points: List<Point>, view: ViewTransform): Path = Path().apply {
    if (points.isEmpty()) return@apply
    val s = view.toScreen(points.first())
    moveTo(s.x, s.y)
    for (p in points.drop(1)) {
        val q = view.toScreen(p)
        lineTo(q.x, q.y)
    }
}

/** The candidate arc pieces as breathing bands ([breath] 0..1); the one under the mouse stronger. */
private fun DrawScope.drawCandidates(pic: InsertionPicture, view: ViewTransform, breath: Float, hover: InsertionMove?) {
    for ((move, line) in pic.pieces) {
        val strong = move == hover
        drawPath(
            linePath(line, view), HIGHLIGHT_SIDE.copy(alpha = if (strong) 1f else 0.35f + 0.65f * breath),
            style = Stroke(if (strong) SIDE_WIDTH + 8f else SIDE_WIDTH + 6f * breath, cap = StrokeCap.Round),
        )
    }
}

/** The new curve so far in [color] and its start point; a ring around it breathes when closing is offered. */
private fun DrawScope.drawNewCurve(pic: InsertionPicture, view: ViewTransform, color: Color, width: Float, breath: Float, hoverClose: Boolean) {
    for (chord in pic.chords) drawPath(linePath(chord, view), color, style = Stroke(width, cap = StrokeCap.Round))
    val s = view.toScreen(pic.start)
    if (pic.canClose) {
        drawCircle(HIGHLIGHT_SIDE.copy(alpha = if (hoverClose) 1f else 0.35f + 0.65f * breath), if (hoverClose) 14f else 9f + 5f * breath, s)
    }
    drawCircle(Color.White, START_DOT + 2f, s)
    drawCircle(color, START_DOT, s)
    // the curve's end: where it goes on from
    pic.points.lastOrNull()?.takeIf { pic.points.size > 1 && !pic.insertion.isClosed }?.let { drawCircle(color, START_DOT - 1.5f, view.toScreen(it)) }
}

private fun faceName(sides: Int) = when (sides) {
    2 -> "Digon"
    3 -> "Triangle"
    else -> "Face with $sides sides"
}

/** The curve pieces as a path in screen coordinates. */
private fun path(pieces: List<Cubic>, view: ViewTransform, close: Boolean): Path = Path().apply {
    if (pieces.isEmpty()) return@apply
    val start = view.toScreen(pieces.first().p0)
    moveTo(start.x, start.y)
    for (c in pieces) {
        val a = view.toScreen(c.c1)
        val b = view.toScreen(c.c2)
        val e = view.toScreen(c.p3)
        cubicTo(a.x, a.y, b.x, b.y, e.x, e.y)
    }
    if (close) close()
}

/** Pixels a "!" is lifted above a model 1 touching point, so the dot stays visible. */
private const val MARK_LIFT = 16f

internal val MARK_FILL = Color(0xFF2F5D62)

/** The "!" of a cell with an action: a round badge with a bar and a dot, drawn (no font needed). */
private fun DrawScope.drawActionMark(at: Offset) {
    drawCircle(MARK_FILL, 9f, at)
    drawLine(Color.White, at + Offset(0f, -5f), at + Offset(0f, 1.5f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawCircle(Color.White, 1.5f, at + Offset(0f, 5f))
}

/** Pixels from the canvas corners to the outer face's "!". */
internal const val CORNER_INSET = 28f

/**
 * Where the outer face's "!" goes: of the four canvas corners (moved [CORNER_INSET] inwards) that
 * lie in the outer face, the one farthest from the curves; null if none does.
 */
internal fun outerMarkCorner(d: Drawing, view: ViewTransform, width: Float, height: Float): Offset? {
    val corners = listOf(
        Offset(CORNER_INSET, CORNER_INSET), Offset(width - CORNER_INSET, CORNER_INSET),
        Offset(CORNER_INSET, height - CORNER_INSET), Offset(width - CORNER_INSET, height - CORNER_INSET),
    )
    val points = d.curvePoints
    return corners
        .filter { d.faceAt(view.toWorld(it), 0.0) == d.outerFace }
        .maxByOrNull { c -> val w = view.toWorld(c); points.minOfOrNull { (it - w).length } ?: 0.0 }
}

/** The sides of a menu entry (a digon create) highlighted along the curves. */
internal val HIGHLIGHT_SIDE = Color(0xFFFFB300)

/** A face highlighted from a menu entry: yellow, stronger than the hover. */
internal val HIGHLIGHT_FILL = Color(0x88FFD600)

/** Color of a color word (PoCoView's tokens: R, G, B, as the website's drawings color the crossings). */
fun tokenColor(token: String?): Color? = when (token?.uppercase()) {
    "R" -> Color(0xFFC62828)
    "B" -> Color(0xFF1565C0)
    "G" -> Color(0xFF2E7D32)
    else -> null
}

/**
 * The colored crossings of [d]: where each crossing lies and the color of its word ([AppState.crossingColors],
 * one per entry of the sequences); a word without a color ([tokenColor]) gives none.
 */
internal fun coloredCrossings(d: Drawing, colors: List<String>): List<Pair<Point, Color>> {
    val arr = d.arrangement
    return (0 until arr.size).mapNotNull { k ->
        if (arr.partners[k] < k) return@mapNotNull null
        val color = tokenColor(colors.getOrNull(k)) ?: return@mapNotNull null
        val at = d.arcs.getOrNull(k)?.firstOrNull()?.p0 ?: return@mapNotNull null
        at to color
    }
}

/** Radius of a colored crossing's disc and of its dark rim. */
internal const val CROSSING_DISC = 5f
internal const val CROSSING_RIM = 6.5f

/** A filled disc with a dark rim at every colored crossing ([coloredCrossings]). */
private fun DrawScope.drawCrossingColors(d: Drawing, view: ViewTransform, colors: List<String>) {
    for ((at, color) in coloredCrossings(d, colors)) {
        val s = view.toScreen(at)
        drawCircle(Color.Black, CROSSING_RIM, s)
        drawCircle(color, CROSSING_DISC, s)
    }
}

/** The drawing [d]: faces, highlights, [under] (more bands under the curves), the curves. */
private fun DrawScope.drawArrangement(
    d: Drawing, view: ViewTransform, hover: Int?, highlight: Highlight?, scheme: ColorScheme, slots: List<Int>, lineWidth: Float,
    under: DrawScope.() -> Unit = {},
) {
    val faces = d.arrangement.faces
    for ((f, pieces) in d.faces.withIndex()) {
        if (pieces.isEmpty()) continue
        val fill = when (faces[f].size) {
            3 -> TRIANGLE_FILL
            2 -> DIGON_FILL
            else -> null
        }
        if (fill != null) drawPath(path(pieces, view, close = true), fill)
    }
    if (hover != null && hover != d.outerFace) d.faces.getOrNull(hover)?.takeIf { it.isNotEmpty() }?.let {
        drawPath(path(it, view, close = true), HOVER_FILL)
    }
    if (highlight != null) {
        for (f in highlight.faces) {
            val pieces = d.faces.getOrNull(f).orEmpty()
            when {
                f == d.outerFace -> drawPath(path(d.outerBoundary, view, close = true), HIGHLIGHT_FILL, style = Stroke(12f, cap = StrokeCap.Round))
                pieces.isNotEmpty() -> drawPath(path(pieces, view, close = true), HIGHLIGHT_FILL)
            }
        }
        // the two sides of a digon create: a wide band under the curves
        for (a in highlight.darts) {
            val arc = d.arcs.getOrNull(d.arrangement.arcOfDart(a)).orEmpty()
            if (arc.isNotEmpty()) drawPath(path(arc, view, close = false), HIGHLIGHT_SIDE, style = Stroke(SIDE_WIDTH, cap = StrokeCap.Round))
        }
    }
    under()
    for ((c, pieces) in d.circles.withIndex()) {
        drawPath(path(pieces, view, close = true), scheme.color(c, d.arrangement.n, slots), style = Stroke(lineWidth, cap = StrokeCap.Round))
    }
    // model 1: a digon is the point where its two circles touch
    for ((f, at) in d.touchings) {
        val s = view.toScreen(at)
        if (highlight != null && f in highlight.faces) drawCircle(HIGHLIGHT_FILL, 14f, s)
        drawCircle(DIGON_MARK, if (f == hover) 7f else 4.5f, s)
    }
}

package org.bytefred.arrview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import org.bytefred.arrview.core.SphereDrawing
import org.bytefred.arrview.core.Vec3
import org.bytefred.arrview.core.angleBetween
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The rotation and zoom of the sphere view. [rotation] (row-major 3 x 3) takes a point of the
 * [SphereDrawing] to view coordinates: x right, y up, z towards the viewer (the eye is at
 * z = [EYE], see [SphereProjection]).
 */
class SphereTransform {
    var rotation by mutableStateOf(START)
        private set

    var zoom by mutableStateOf(1.0)
        private set

    fun reset() {
        rotation = START
        zoom = 1.0
    }

    /** View coordinates of [p]. */
    fun apply(p: Vec3): Vec3 {
        val m = rotation
        return Vec3(m[0] * p.x + m[1] * p.y + m[2] * p.z, m[3] * p.x + m[4] * p.y + m[5] * p.z, m[6] * p.x + m[7] * p.y + m[8] * p.z)
    }

    /**
     * Arcball (Shoemake): a drag from ([x0], [y0]) to ([x1], [y1]), screen pixels relative to the
     * sphere's center (y down), on a sphere whose outline has [radius] pixels. Both points are lifted
     * onto the sphere as seen in the view ([lift]) and the sphere turns the first onto the second, so
     * the point under the pointer stays under it.
     */
    fun arcball(x0: Double, y0: Double, x1: Double, y1: Double, radius: Double) {
        val a = lift(x0, y0, radius) ?: return
        val b = lift(x1, y1, radius) ?: return
        val axis = a.cross(b).normalizedOrNull() ?: return
        rotate(axis, angleBetween(a, b))
    }

    /** Turns the sphere by [angle] about the view [axis] (a unit vector). */
    fun rotate(axis: Vec3, angle: Double) {
        if (!angle.isFinite()) return
        rotation = orthonormalized(multiply(rotationMatrix(axis, angle), rotation))
    }

    fun zoomBy(factor: Double) {
        if (factor.isFinite() && factor > 0.0) zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    companion object {
        const val MIN_ZOOM = 0.5
        const val MAX_ZOOM = 6.0

        /** Tilted a little, so the sphere looks round from the start (the layout's poles are arbitrary). */
        val START: DoubleArray = multiply(rotationMatrix(Vec3.Y_AXIS, 0.35), rotationMatrix(Vec3.X_AXIS, -0.45))

        private val IDENTITY get() = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)

        /** The rotation by [angle] about the unit vector [axis] (Rodrigues), row-major. */
        private fun rotationMatrix(axis: Vec3, angle: Double): DoubleArray {
            val (x, y, z) = axis
            val c = cos(angle)
            val s = sin(angle)
            val t = 1 - c
            return doubleArrayOf(
                t * x * x + c, t * x * y - s * z, t * x * z + s * y,
                t * x * y + s * z, t * y * y + c, t * y * z - s * x,
                t * x * z - s * y, t * y * z + s * x, t * z * z + c,
            )
        }

        private fun multiply(a: DoubleArray, b: DoubleArray) = DoubleArray(9) { i ->
            val r = i / 3
            val c = i % 3
            a[3 * r] * b[c] + a[3 * r + 1] * b[3 + c] + a[3 * r + 2] * b[6 + c]
        }

        /** Gram-Schmidt on the rows (rounding errors add up over many drags); the identity if they degenerate. */
        private fun orthonormalized(m: DoubleArray): DoubleArray {
            val r0 = Vec3(m[0], m[1], m[2]).normalizedOrNull() ?: return IDENTITY
            val r1 = Vec3(m[3], m[4], m[5]).let { it - r0 * it.dot(r0) }.normalizedOrNull() ?: return IDENTITY
            val r2 = r0.cross(r1)
            return doubleArrayOf(r0.x, r0.y, r0.z, r1.x, r1.y, r1.z, r2.x, r2.y, r2.z)
        }
    }
}

/**
 * The sphere view ([AppState.sphereView], spec 2026-12-14 "Sphere view") in place of the canvas: a
 * bar (what it is behind the (i), Reset view, Back to plane, also Esc) and the sphere in a slight
 * perspective. Depth cues: a lit, shaded sphere body with a highlight and a shadow, front faces shaded
 * by the light, curves thinner towards the rim; the back side shows through the body, tinted, its
 * curves dashed and its crossings marked. Drag (mouse or finger) turns the sphere (arcball), the wheel
 * or a pinch zooms. Only a view: no clicks on faces.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SphereCanvas(state: AppState, modifier: Modifier = Modifier, onInteract: () -> Unit = {}) {
    val d = state.sphere
    val transform = state.sphereTransform
    val textMeasurer = rememberTextMeasurer()
    Column(modifier.fillMaxSize()) {
        Surface(Modifier.fillMaxWidth().testTag("sphere-bar"), color = MaterialTheme.colorScheme.secondaryContainer) {
            // wraps on narrow screens (the tag must not be squeezed)
            FlowRow(Modifier.padding(start = 12.dp, end = 4.dp), verticalArrangement = Arrangement.Center) {
                Row(Modifier.align(Alignment.CenterVertically), verticalAlignment = Alignment.CenterVertically) {
                    InfoLabel("Sphere: drag to rotate", SPHERE_INFO, "sphere", MaterialTheme.typography.bodyMedium)
                    CheckNeeded()
                    // the certificate failed (not seen so far): say so instead of showing it as checked
                    if (d != null && !d.valid) Text(NOT_VERIFIED, Modifier.padding(start = 8.dp).testTag("sphere-not-verified"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = transform::reset, modifier = Modifier.testTag("sphere-reset")) { Text("Reset view") }
                TextButton(onClick = state::closeSphere, modifier = Modifier.testTag("sphere-close")) { Text("Back to plane") }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val surface = MaterialTheme.colorScheme.surface
            val geometry = remember(d) { d?.let(::SphereGeometry) }
            Canvas(
                Modifier.fillMaxSize().testTag("sphere-canvas").clipToBounds().background(surface)
                    .pointerInput(transform) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val from = centroid - pan - center
                            val to = centroid - center
                            val r = sphereRadius(size.width.toFloat(), size.height.toFloat(), transform.zoom)
                            transform.arcball(from.x.toDouble(), from.y.toDouble(), to.x.toDouble(), to.y.toDouble(), r)
                            if (zoom != 1f) transform.zoomBy(zoom.toDouble())
                        }
                    }
                    .pointerInput(transform) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
                                // a press takes the focus back to the keys (arrows, + / -, 0)
                                if (ev.type == PointerEventType.Press) onInteract()
                                if (ev.type != PointerEventType.Scroll) continue
                                val c = ev.changes.first()
                                // as the canvas: about 1 per notch, some browsers report pixels
                                val dy = c.scrollDelta.y.toDouble()
                                val notches = (if (abs(dy) >= 10) dy / 100 else dy).coerceIn(-5.0, 5.0)
                                transform.zoomBy(1.15.pow(-notches))
                                c.consume()
                            }
                        }
                    },
            ) {
                if (geometry == null) return@Canvas
                val r = sphereRadius(size.width, size.height, transform.zoom).toFloat()
                val center = Offset(size.width / 2, size.height / 2)
                val view = SphereProjection(transform, center, r)
                drawSphere(geometry, view, state, surface, textMeasurer)
            }
            // over the canvas: while the drawing of the shown arrangement is computed (the previous one stays)
            if (state.sphereComputing) Text("Computing…", Modifier.align(Alignment.TopCenter).padding(top = 8.dp).testTag("sphere-computing"), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The points of a [SphereDrawing] that the view draws, collected once per drawing (a frame only turns them). */
private class SphereGeometry(d: SphereDrawing) {
    val arrangement = d.arrangement

    /** The boundary of every triangle and digon (the filled faces), empty for the others. */
    val boundaries: List<List<Vec3>> = arrangement.faces.indices.map { f -> if (faceFill(arrangement.faces[f].size) != null) d.boundary(f) else emptyList() }

    val centers: List<Vec3> = d.faceCenters

    val circles: List<List<Vec3>> = (0 until arrangement.n).map(d::circle)

    /** One point per crossing. */
    val crossings: List<Vec3> = (0 until arrangement.size).filter { arrangement.partners[it] > it }.map(d::crossing)
}

/** The sphere's radius in pixels (its outline on the screen) in a canvas of [width] x [height] at [zoom]. */
private fun sphereRadius(width: Float, height: Float, zoom: Double): Double =
    ((min(width, height) / 2 - SPHERE_MARGIN).coerceAtLeast(1f) * zoom).takeIf { it.isFinite() } ?: 1.0

/** The eye's distance from the sphere's center, in sphere radii: a slight perspective. */
internal const val EYE = 5.0

/** Points with z above this are seen (the eye's horizon on the unit sphere), the rest is the back side. */
internal const val HORIZON = 1 / EYE

/**
 * The point of the unit sphere (view coordinates) seen at ([px], [py]) screen pixels from the center
 * (y down) when the outline has [radius] pixels: where the ray from the eye through that pixel first
 * meets the sphere ([SphereProjection]); outside the outline the horizon point in that direction.
 * Null for degenerate input.
 */
internal fun lift(px: Double, py: Double, radius: Double): Vec3? {
    if (!px.isFinite() || !py.isFinite() || !(radius > 0.0) || !radius.isFinite()) return null
    // image coordinates: a point (x, y, z) shows at (x, y) * EYE / (EYE - z) * scale
    val scale = radius * sqrt(EYE * EYE - 1) / EYE
    val u = px / scale
    val v = -py / scale
    // (x, y) = (u, v) (EYE - z) / EYE on the unit sphere: (1 + a) z^2 - 2 a EYE z + a EYE^2 - 1 = 0
    val a = (u * u + v * v) / (EYE * EYE)
    val disc = 1 - a * (EYE * EYE - 1)
    if (disc < 0) {
        val len = sqrt(u * u + v * v)
        val rho = sqrt(1 - HORIZON * HORIZON)
        return Vec3(u / len * rho, v / len * rho, HORIZON)
    }
    val z = (a * EYE + sqrt(disc)) / (1 + a)
    return Vec3(u * (EYE - z) / EYE, v * (EYE - z) / EYE, z)
}

/**
 * Perspective from the eye at (0, 0, [EYE]) (view coordinates after [transform]) to the screen, scaled
 * so that the sphere's outline has [radius] pixels.
 */
internal class SphereProjection(val transform: SphereTransform, val center: Offset, val radius: Float) {
    // the outline (the horizon circle) appears at radius EYE / sqrt(EYE^2 - 1) without scaling
    private val scale = radius * sqrt(EYE * EYE - 1) / EYE

    fun screen(v: Vec3): Offset {
        val k = scale * EYE / (EYE - v.z)
        return Offset(center.x + (k * v.x).toFloat(), center.y - (k * v.y).toFloat())
    }
}

/** The light (view coordinates): from the upper left, in front. */
private val LIGHT = Vec3(-0.45, 0.55, 0.7).normalizedOrNull()!!

/**
 * The drawing on the sphere: a shadow, the back side (tinted faces, dashed curves, crossing dots), the
 * lit translucent sphere body over it, the front side (shaded faces, curves thinner towards the rim),
 * a highlight and the outline.
 */
private fun DrawScope.drawSphere(g: SphereGeometry, view: SphereProjection, state: AppState, surface: Color, textMeasurer: TextMeasurer) {
    val arr = g.arrangement
    val t = view.transform
    val boundaries = g.boundaries.map { it.map(t::apply) }
    val circles = g.circles.map { it.map(t::apply) }
    val centers = g.centers.map(t::apply)
    val crossings = g.crossings.map(t::apply)
    fun circleColor(c: Int) = state.colorScheme.color(c, arr.n, state.circleSlots)
    val r = view.radius
    // a soft shadow just under the sphere (a radial gradient squeezed to an ellipse)
    scale(1f, SHADOW_FLATNESS, pivot = view.center + Offset(0f, 1.06f * r)) {
        drawCircle(Brush.radialGradient(listOf(SHADOW, Color.Transparent), center = view.center + Offset(0f, 1.06f * r), radius = 0.8f * r), 0.8f * r, view.center + Offset(0f, 1.06f * r))
    }
    // the body behind everything (light only tints the back side, which stays readable)
    val lit = view.center + Offset(-0.38f * r, -0.42f * r)
    drawCircle(Brush.radialGradient(listOf(surface, BODY, BODY_RIM), center = lit, radius = 1.55f * r), r, view.center)
    // the back side, seen through: tinted faces, dashed curves, its crossings as small dots
    for (f in arr.faces.indices) {
        val fill = faceFill(arr.faces[f].size) ?: continue
        drawPath(facePath(boundaries[f], centers[f], front = false, view), fill.copy(alpha = BACK_FILL_ALPHA))
    }
    val w = state.lineWidth
    val dashed = Stroke(BACK_WIDTH * w, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH * w, GAP * w)))
    for ((c, points) in circles.withIndex()) drawPath(curvePath(points, front = false, view), circleColor(c).copy(alpha = BACK_CURVE_ALPHA), style = dashed)
    // many crossings: smaller dots (else they speckle the sphere)
    val dot = if (crossings.size > MANY_CROSSINGS) SMALL_BACK_DOT_RADIUS else BACK_DOT_RADIUS
    for (x in crossings) if (!x.on(front = true)) drawCircle(BACK_DOT, dot, view.screen(x))
    // a veil over the back side: the glass of the sphere, darker towards the rim
    drawCircle(Brush.radialGradient(listOf(surface.copy(alpha = 0.35f), BODY.copy(alpha = 0.45f), BODY_RIM.copy(alpha = 0.6f)), center = lit, radius = 1.55f * r), r, view.center)
    // the front side
    for (f in arr.faces.indices) {
        val fill = faceFill(arr.faces[f].size) ?: continue
        drawPath(facePath(boundaries[f], centers[f], front = true, view), shaded(fill, centers[f]).copy(alpha = FRONT_FILL_ALPHA))
    }
    for ((c, points) in circles.withIndex()) {
        // thinner towards the rim (depth), in bands
        for ((band, path) in frontBands(points, view)) {
            val width = w * (FRONT_MIN_WIDTH + (1 - FRONT_MIN_WIDTH) * (band + 1) / WIDTH_BANDS)
            drawPath(path, circleColor(c), style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    // a soft highlight and the outline
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent), center = lit, radius = 0.55f * r), r, view.center)
    drawCircle(OUTLINE, r, view.center, style = Stroke(1.5f))
    drawLabels(circles, view, state, textMeasurer)
}

/**
 * The number of every circle on its front part, at the point nearest to the viewer where its text
 * (with [LABEL_MARGIN]) does not overlap the numbers placed before; none if there is no such point
 * or the circle is not well on the front ([LABEL_MIN_Z]).
 */
private fun DrawScope.drawLabels(circles: List<List<Vec3>>, view: SphereProjection, state: AppState, textMeasurer: TextMeasurer) {
    val placed = ArrayList<Rect>()
    for ((c, points) in circles.withIndex()) {
        val layout = textMeasurer.measure("${c + 1}", LABEL_STYLE.copy(color = state.colorScheme.color(c, circles.size, state.circleSlots)))
        val box = Size(layout.size.width.toFloat(), layout.size.height.toFloat())
        fun rectAt(p: Vec3): Rect {
            val at = view.screen(p)
            val out = (at - view.center).let { o -> o.getDistance().takeIf { it > 1f }?.let { o / it } } ?: Offset(0f, -1f)
            val middle = at + out * LABEL_OFFSET.toFloat()
            return Rect(middle - Offset(box.width / 2, box.height / 2), box)
        }
        val rect = points.filter { it.z > LABEL_MIN_Z }.sortedByDescending { it.z }.asSequence().map(::rectAt)
            .firstOrNull { r -> placed.none { it.inflate(LABEL_MARGIN).overlaps(r) } } ?: continue
        placed += rect
        drawText(layout, topLeft = rect.topLeft)
    }
}

/** The fill of a face with [sides] sides as on the canvas: triangles and digons, null for the others. */
private fun faceFill(sides: Int): Color? = when (sides) {
    3 -> TRIANGLE_FILL
    2 -> DIGON_FILL
    else -> null
}

/** [color] lit by [LIGHT] at the face whose center is [normal] (on the unit sphere the normal). */
private fun shaded(color: Color, normal: Vec3): Color {
    val light = (0.78 + 0.22 * maxOf(0.0, normal.dot(LIGHT))).toFloat().takeIf { it.isFinite() } ?: 1f
    return Color(color.red * light, color.green * light, color.blue * light, color.alpha)
}

/** Which side a point is on: the front (seen by the eye) or the back. */
private fun Vec3.on(front: Boolean) = if (front) z > HORIZON else z <= HORIZON

/** Where the segment from [a] to [b] crosses the horizon plane. */
private fun horizonPoint(a: Vec3, b: Vec3): Vec3 = a + (b - a) * ((a.z - HORIZON) / (a.z - b.z))

/**
 * The part of a face on one side (its [boundary] and [center], view coordinates). A face on that
 * side is its polygon; a boundary that crosses the horizon is cut there, the cut ends joined along the
 * horizon circle (the outline), keeping the face on the right as the boundary does. Otherwise (a
 * boundary all on one side, the face around the other) the triangles from the center to the
 * boundary pieces, which make up the face (see `SphereLayout`), subdivided where they may cross the
 * horizon and clipped. Points that are not finite give nothing.
 */
private fun facePath(boundary: List<Vec3>, center: Vec3, front: Boolean, view: SphereProjection): Path {
    val path = Path()
    if (boundary.size < 2 || !center.isFinite || boundary.any { !it.isFinite }) return path
    val on = boundary.map { it.on(front) }
    if (on.all { it } && center.on(front)) return path.also { polygon(it, boundary, view) }
    // one piece on this side (the boundary leaves it once): cut along the outline; several pieces: the fans
    val exits = on.indices.count { on[it] && !on[(it + 1) % on.size] }
    if (exits == 1) return path.also { polygon(it, cutAtHorizon(boundary, on, front), view) }
    fun triangle(a: Vec3, b: Vec3, c: Vec3, depth: Int) {
        val sides = listOf(a, b, c).count { it.on(front) }
        val long = maxOf(angleBetween(a, b), angleBetween(b, c), angleBetween(c, a)) > MAX_FILL_SIDE
        // the front cap is convex: a triangle with its corners in it lies in it
        if (sides == 3 && (front || !long)) return polygon(path, listOf(a, b, c), view)
        if (sides == 0 && !long) return
        if (long && depth < MAX_FILL_DEPTH) {
            val ab = (a + b).normalizedOrNull() ?: return
            val bc = (b + c).normalizedOrNull() ?: return
            val ca = (c + a).normalizedOrNull() ?: return
            triangle(a, ab, ca, depth + 1)
            triangle(ab, b, bc, depth + 1)
            triangle(ca, bc, c, depth + 1)
            triangle(ab, bc, ca, depth + 1)
            return
        }
        val clipped = clip(listOf(a, b, c), front)
        if (clipped.size >= 3) polygon(path, clipped, view)
    }
    for (i in boundary.indices) triangle(center, boundary[i], boundary[(i + 1) % boundary.size], 0)
    return path
}

/**
 * The closed [boundary] (face on the right, i.e. clockwise seen from outside) cut to one side: the
 * points on it ([on]), and where it leaves and re-enters the side, the horizon circle in between. On
 * the front the face's part of the horizon runs clockwise (seen from the eye: decreasing angle), on the
 * back counterclockwise.
 */
private fun cutAtHorizon(boundary: List<Vec3>, on: List<Boolean>, front: Boolean): List<Vec3> {
    val n = boundary.size
    val start = on.indexOf(true)
    val out = ArrayList<Vec3>(n + 16)
    var exit: Vec3? = null
    for (j in 0 until n) {
        val i = (start + j) % n
        val a = boundary[i]
        val b = boundary[(i + 1) % n]
        if (on[i]) out += a
        if (on[i] == on[(i + 1) % n]) continue
        val h = onHorizon(horizonPoint(a, b))
        if (on[i]) { out += h; exit = h } else {
            exit?.let { out += horizonArc(it, h, clockwise = front) }
            out += h
            exit = null
        }
    }
    return out
}

/** [p] moved onto the horizon circle (same angle). */
private fun onHorizon(p: Vec3): Vec3 {
    val rho = sqrt(1 - HORIZON * HORIZON)
    val len = sqrt(p.x * p.x + p.y * p.y).takeIf { it > 0.0 } ?: return Vec3(rho, 0.0, HORIZON)
    return Vec3(p.x / len * rho, p.y / len * rho, HORIZON)
}

/** Points of the horizon circle strictly between [from] and [to], going [clockwise] (seen from the eye) or not. */
private fun horizonArc(from: Vec3, to: Vec3, clockwise: Boolean): List<Vec3> {
    val a0 = atan2(from.y, from.x)
    var sweep = atan2(to.y, to.x) - a0
    if (clockwise) { while (sweep > 0) sweep -= 2 * PI } else { while (sweep < 0) sweep += 2 * PI }
    val steps = (abs(sweep) / HORIZON_STEP).toInt()
    val rho = sqrt(1 - HORIZON * HORIZON)
    return (1..steps).map { i -> (a0 + sweep * i / (steps + 1)).let { Vec3(rho * cos(it), rho * sin(it), HORIZON) } }
}

/** [poly] cut at the horizon plane, the part on the [front] or back side (Sutherland-Hodgman). */
private fun clip(poly: List<Vec3>, front: Boolean): List<Vec3> {
    val out = ArrayList<Vec3>(poly.size + 2)
    for (i in poly.indices) {
        val a = poly[i]
        val b = poly[(i + 1) % poly.size]
        if (a.on(front)) out += a
        if (a.on(front) != b.on(front)) out += horizonPoint(a, b)
    }
    return out
}

private fun polygon(path: Path, points: List<Vec3>, view: SphereProjection) {
    points.forEachIndexed { i, p -> view.screen(p).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
    path.close()
}

/**
 * The pieces of the closed curve [points] (view coordinates) on one side, cut at the horizon, as one
 * path per depth band (the front: 0 near the rim .. [WIDTH_BANDS] - 1 facing the eye; [bandOf]).
 */
private fun curvePaths(points: List<Vec3>, front: Boolean, view: SphereProjection, bandOf: (Vec3) -> Int): Map<Int, Path> {
    val paths = HashMap<Int, Path>()
    var last: Pair<Int, Offset>? = null
    fun segment(a: Vec3, b: Vec3) {
        val band = bandOf(a + b)
        val path = paths.getOrPut(band) { Path() }
        val sa = view.screen(a)
        val sb = view.screen(b)
        if (last != band to sa) path.moveTo(sa.x, sa.y)
        path.lineTo(sb.x, sb.y)
        last = band to sb
    }
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        if (!a.isFinite || !b.isFinite) continue
        when {
            a.on(front) && b.on(front) -> segment(a, b)
            a.on(front) != b.on(front) -> {
                val h = horizonPoint(a, b)
                if (a.on(front)) segment(a, h) else segment(h, b)
            }
        }
    }
    return paths
}

private fun curvePath(points: List<Vec3>, front: Boolean, view: SphereProjection): Path =
    curvePaths(points, front, view) { 0 }[0] ?: Path()

/** The front pieces of a curve by depth band (a segment's band by the height of its middle). */
private fun frontBands(points: List<Vec3>, view: SphereProjection): Map<Int, Path> =
    curvePaths(points, front = true, view) { m ->
        val z = (m.normalizedOrNull()?.z ?: 1.0).coerceIn(HORIZON, 1.0)
        ((z - HORIZON) / (1 - HORIZON) * WIDTH_BANDS).toInt().coerceIn(0, WIDTH_BANDS - 1)
    }

/** Pixels between the sphere (zoom 1) and the canvas edge (room for the numbers). */
private const val SPHERE_MARGIN = 36f

/** A circle's number shows where it comes this close to the viewer (z of its nearest point). */
private const val LABEL_MIN_Z = 0.3

/** Fan triangles of a face on the rim are cut into pieces at most this long (radians) before clipping. */
private const val MAX_FILL_SIDE = 0.15

private const val MAX_FILL_DEPTH = 5

/** Points along the outline where a face is cut at the horizon, in radians. */
private const val HORIZON_STEP = 0.03

/** The front faces let the back side show through a little. */
private const val FRONT_FILL_ALPHA = 0.78f

/** The front curves are drawn in this many widths, from [FRONT_MIN_WIDTH] times the line width at the rim to the full one. */
private const val WIDTH_BANDS = 8

private const val FRONT_MIN_WIDTH = 0.55f

/** The back side: curves dashed at this fraction of the line width and alpha, faces at this alpha. */
private const val BACK_WIDTH = 0.55f
private const val BACK_CURVE_ALPHA = 0.85f
private const val BACK_FILL_ALPHA = 0.7f

/** The back curves' dashes and gaps, in line widths. */
private const val DASH = 1.6f
private const val GAP = 1.2f

/** The back side's crossings: small dark dots. */
private const val BACK_DOT_RADIUS = 2.8f
private val BACK_DOT = Color(0xCC4A5562)

/** The shadow's height over its width. */
private const val SHADOW_FLATNESS = 0.09f

/** Pixels kept free around a circle's number. */
private const val LABEL_MARGIN = 3f

/** From this many crossings on, the back dots are [SMALL_BACK_DOT_RADIUS]. */
private const val MANY_CROSSINGS = 300
private const val SMALL_BACK_DOT_RADIUS = 1.4f

/** The sphere body: light, a darker rim; its shadow. */
private val BODY = Color(0xFFE6ECF3)
private val BODY_RIM = Color(0xFFB9C4D1)
private val SHADOW = Color(0x55303A46)

private val OUTLINE = Color(0xFF8C98A6)

/** In the bar when the drawing failed its check (not seen so far). */
internal const val NOT_VERIFIED = "not verified: curves may cross"

/** The (i) of the sphere view. */
internal const val SPHERE_INFO =
    "The arrangement on the sphere, where no face is the outer one. The crossings are spread out by a " +
        "spherical Tutte iteration, started from the plane drawing, then the circles are pulled towards real " +
        "circles. Drag to rotate, wheel or pinch to zoom; the back side shows through, dashed. Faces cannot " +
        "be clicked here; undo, the widgets and the example steps still work."

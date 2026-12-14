package org.bytefred.arrview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import org.bytefred.arrview.core.SphereDrawing
import org.bytefred.arrview.core.Vec3
import org.bytefred.arrview.core.angleBetween
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The rotation and zoom of the sphere view. [rotation] (row-major 3 x 3) takes a point of the
 * [SphereDrawing] to view coordinates: x right, y up, z towards the viewer (the front side is z > 0).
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
     * A drag by ([dx], [dy]) screen pixels (y down) on a sphere of [radius] pixels: the sphere turns
     * with the pointer, about the axis in the view plane perpendicular to the drag, by the dragged
     * length over the radius.
     */
    fun drag(dx: Double, dy: Double, radius: Double) {
        val len = sqrt(dx * dx + dy * dy)
        if (!(len > 0.0) || !len.isFinite() || !(radius > 0.0)) return
        // screen y is down: a drag to the right turns about +y, a drag down about +x (view axes)
        rotate(Vec3(dy / len, dx / len, 0.0), len / radius)
    }

    /** Turns the sphere by [angle] about the view [axis] (a unit vector). */
    fun rotate(axis: Vec3, angle: Double) {
        if (!angle.isFinite()) return
        val (x, y, z) = axis
        val c = cos(angle)
        val s = sin(angle)
        val t = 1 - c
        val r = doubleArrayOf(
            t * x * x + c, t * x * y - s * z, t * x * z + s * y,
            t * x * y + s * z, t * y * y + c, t * y * z - s * x,
            t * x * z - s * y, t * y * z + s * x, t * z * z + c,
        )
        rotation = orthonormalized(multiply(r, rotation))
    }

    fun zoomBy(factor: Double) {
        if (factor.isFinite() && factor > 0.0) zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
    }

    companion object {
        const val MIN_ZOOM = 0.5
        const val MAX_ZOOM = 6.0

        /** Tilted a little, so the sphere looks round from the start (the layout's poles are arbitrary). */
        val START: DoubleArray = run {
            val tilt = SphereTransform()
            tilt.rotation = IDENTITY
            tilt.rotate(Vec3(1.0, 0.0, 0.0), -0.45)
            tilt.rotate(Vec3(0.0, 1.0, 0.0), 0.35)
            tilt.rotation
        }

        private val IDENTITY get() = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)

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
 * bar (what it is behind the (i), Reset view, Back to plane, also Esc) and the sphere in orthographic
 * projection. The front side is drawn solid, the back side faint through it; triangles and digons
 * are filled as on the canvas. Drag (mouse or finger) turns the sphere, the wheel or a pinch zooms.
 * Only a view: no clicks on faces.
 */
@Composable
fun SphereCanvas(state: AppState, modifier: Modifier = Modifier) {
    val d = state.sphere
    val transform = state.sphereTransform
    val textMeasurer = rememberTextMeasurer()
    Column(modifier.fillMaxSize()) {
        Surface(Modifier.fillMaxWidth().testTag("sphere-bar"), color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    InfoLabel("Sphere: drag to rotate", SPHERE_INFO, "sphere", MaterialTheme.typography.bodyMedium)
                    CheckNeeded()
                }
                TextButton(onClick = transform::reset, modifier = Modifier.testTag("sphere-reset")) { Text("Reset view") }
                TextButton(onClick = state::closeSphere, modifier = Modifier.testTag("sphere-close")) { Text("Back to plane") }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (d == null || d.arrangement != state.arrangement) {
                Text("Computing…", Modifier.align(Alignment.Center), style = MaterialTheme.typography.bodyMedium)
                if (d == null) return@Box
            }
            val surface = MaterialTheme.colorScheme.surface
            Canvas(
                Modifier.fillMaxSize().testTag("sphere-canvas").clipToBounds().background(surface)
                    .pointerInput(transform) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            transform.drag(pan.x.toDouble(), pan.y.toDouble(), sphereRadius(size.width.toFloat(), size.height.toFloat(), transform.zoom))
                            if (zoom != 1f) transform.zoomBy(zoom.toDouble())
                        }
                    }
                    .pointerInput(transform) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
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
                val r = sphereRadius(size.width, size.height, transform.zoom).toFloat()
                val center = Offset(size.width / 2, size.height / 2)
                val view = SphereProjection(transform, center, r)
                drawSphere(d, view, state, surface)
                // the number of every circle at its point nearest to the viewer, if that is well on the front
                for (c in 0 until d.arrangement.n) {
                    val nearest = d.circle(c).map(transform::apply).maxByOrNull { it.z } ?: continue
                    if (!(nearest.z > LABEL_MIN_Z)) continue
                    val at = view.screen(nearest)
                    val out = (at - center).let { o -> o.getDistance().takeIf { it > 1f }?.let { o / it } } ?: Offset(0f, -1f)
                    val layout = textMeasurer.measure("${c + 1}", LABEL_STYLE.copy(color = state.colorScheme.color(c, d.arrangement.n, state.circleSlots)))
                    val s = at + out * LABEL_OFFSET.toFloat()
                    drawText(layout, topLeft = s - Offset(layout.size.width / 2f, layout.size.height / 2f))
                }
            }
        }
    }
}

/** The sphere's radius in pixels in a canvas of [width] x [height] at [zoom]. */
private fun sphereRadius(width: Float, height: Float, zoom: Double): Double =
    ((min(width, height) / 2 - SPHERE_MARGIN).coerceAtLeast(1f) * zoom).takeIf { it.isFinite() } ?: 1.0

/** Orthographic projection: view coordinates (after [transform]) to the screen. */
private class SphereProjection(val transform: SphereTransform, val center: Offset, val radius: Float) {
    fun screen(v: Vec3) = Offset(center.x + radius * v.x.toFloat(), center.y - radius * v.y.toFloat())
}

/**
 * The drawing on the sphere: the back side (faces and curves), a translucent disc over it (so it shows
 * faint), then the front side and the outline.
 */
private fun DrawScope.drawSphere(d: SphereDrawing, view: SphereProjection, state: AppState, surface: Color) {
    val arr = d.arrangement
    val t = view.transform
    val boundaries = arr.faces.indices.map { f -> if (arr.faces[f].size <= 3) d.boundary(f).map(t::apply) else emptyList() }
    val circles = (0 until arr.n).map { c -> d.circle(c).map(t::apply) }
    val centers = d.faceCenters.map(t::apply)
    val stroke = Stroke(state.lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    for (front in listOf(false, true)) {
        for (f in arr.faces.indices) {
            val fill = when (arr.faces[f].size) {
                3 -> TRIANGLE_FILL
                2 -> DIGON_FILL
                else -> null
            } ?: continue
            drawPath(facePath(boundaries[f], centers[f], front, view), fill)
        }
        for ((c, points) in circles.withIndex()) {
            drawPath(curvePath(points, front, view), state.colorScheme.color(c, arr.n, state.circleSlots), style = stroke)
        }
        if (!front) {
            // the sphere itself: dims the back side, lighter towards the upper left (a light from there)
            drawCircle(
                Brush.radialGradient(
                    listOf(surface.copy(alpha = 0.72f), SHADE.copy(alpha = 0.80f)),
                    center = view.center + Offset(-0.35f, -0.35f) * view.radius, radius = 1.6f * view.radius,
                ),
                view.radius, view.center,
            )
        }
    }
    drawCircle(OUTLINE, view.radius, view.center, style = Stroke(1.5f))
}

/** Which side a point is on: the front (z > 0) or the back. */
private fun Vec3.on(front: Boolean) = if (front) z > 0.0 else z <= 0.0

/**
 * The part of a face on one side: the whole polygon if the face (its [boundary] and [center], view
 * coordinates) lies on that side, else the triangles from the center to the boundary pieces (they
 * make up the face, see `SphereLayout`), subdivided and clipped at the rim. Points that are not
 * finite give nothing.
 */
private fun facePath(boundary: List<Vec3>, center: Vec3, front: Boolean, view: SphereProjection): Path {
    val path = Path()
    if (boundary.size < 2 || !center.isFinite || boundary.any { !it.isFinite }) return path
    if (center.on(front) && boundary.all { it.on(front) }) return path.also { polygon(it, boundary, view) }
    if (!center.on(front) && boundary.none { it.on(front) }) return path
    fun triangle(a: Vec3, b: Vec3, c: Vec3, depth: Int) {
        val long = maxOf(angleBetween(a, b), angleBetween(b, c), angleBetween(c, a)) > MAX_FILL_SIDE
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

/** [poly] cut at the plane z = 0, the part on the [front] or back side (Sutherland-Hodgman). */
private fun clip(poly: List<Vec3>, front: Boolean): List<Vec3> {
    val out = ArrayList<Vec3>(poly.size + 2)
    for (i in poly.indices) {
        val a = poly[i]
        val b = poly[(i + 1) % poly.size]
        if (a.on(front)) out += a
        if (a.on(front) != b.on(front)) out += a + (b - a) * (a.z / (a.z - b.z))
    }
    return out
}

private fun polygon(path: Path, points: List<Vec3>, view: SphereProjection) {
    points.forEachIndexed { i, p -> view.screen(p).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
    path.close()
}

/** The pieces of the closed curve [points] (view coordinates) on one side, cut at the rim. */
private fun curvePath(points: List<Vec3>, front: Boolean, view: SphereProjection): Path {
    val path = Path()
    var open = false
    fun to(p: Vec3) = view.screen(p).let { if (open) path.lineTo(it.x, it.y) else path.moveTo(it.x, it.y); open = true }
    for (i in points.indices) {
        val a = points[i]
        val b = points[(i + 1) % points.size]
        if (!a.isFinite || !b.isFinite) { open = false; continue }
        when {
            a.on(front) && b.on(front) -> { if (!open) to(a); to(b) }
            a.on(front) != b.on(front) -> {
                val rim = (a + (b - a) * (a.z / (a.z - b.z))).normalizedOrNull() ?: a
                if (a.on(front)) { if (!open) to(a); to(rim); open = false } else { open = false; to(rim); to(b) }
            }
            else -> open = false
        }
    }
    return path
}

/** Pixels between the sphere (zoom 1) and the canvas edge (room for the numbers). */
private const val SPHERE_MARGIN = 30f

/** A circle's number shows where it comes this close to the viewer (z of its nearest point). */
private const val LABEL_MIN_Z = 0.25

/** Fan triangles of a face on the rim are cut into pieces at most this long (radians) before clipping. */
private const val MAX_FILL_SIDE = 0.15

private const val MAX_FILL_DEPTH = 5

/** The shaded edge of the sphere. */
private val SHADE = Color(0xFFDDE3EA)

private val OUTLINE = Color(0xFF9AA5B1)

/** The (i) of the sphere view. */
internal const val SPHERE_INFO =
    "The arrangement on the sphere, where no face is the outer one. The crossings are spread out by a " +
        "spherical Tutte iteration, started from the plane drawing. Drag to rotate, wheel or pinch to zoom; " +
        "the back side shows faint. A view only: edits happen in the plane."

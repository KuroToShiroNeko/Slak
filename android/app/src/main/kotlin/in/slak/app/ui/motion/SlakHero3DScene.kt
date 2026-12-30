package `in`.slak.app.ui.motion

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import `in`.slak.app.ui.theme.SlakColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class Vec3(val x: Float, val y: Float, val z: Float)

private fun rotateVec(v: Vec3, ax: Float, ay: Float): Vec3 {
    val cosY = cos(ay)
    val sinY = sin(ay)
    val x1 = v.x * cosY + v.z * sinY
    val z1 = -v.x * sinY + v.z * cosY
    val cosX = cos(ax)
    val sinX = sin(ax)
    val y2 = v.y * cosX - z1 * sinX
    val z2 = v.y * sinX + z1 * cosX
    return Vec3(x1, y2, z2)
}

private fun project(v: Vec3, cx: Float, cy: Float, scale: Float, cameraZ: Float = 3.4f): Triple<Float, Float, Float> {
    val invZ = cameraZ / (cameraZ + v.z)
    return Triple(cx + v.x * scale * invZ, cy + v.y * scale * invZ, invZ)
}

/**
 * Pure Jetpack Compose 3D perspective-projected hero motion graphic (zero WebView / zero INTERNET).
 * Renders a depth-sorted rotating icosahedron glass core, orbiting split-ledger nodes, energy arcs,
 * and floating ambient dust particles — with interactive 1:1 pointer drag-to-orbit!
 * Automatically settles to a crisp static isometric angle under Android Reduced Motion.
 */
@Composable
fun SlakHero3DScene(
    modifier: Modifier = Modifier,
    mode: Int = 0,
) {
    val reduced = rememberReducedMotion()
    val accent = SlakColors.AccentLime
    val emerald = SlakColors.PositiveEmerald
    val ink = SlakColors.BgScreen
    val muted = SlakColors.TextMuted

    var dragYaw by remember { mutableFloatStateOf(0f) }
    var dragPitch by remember { mutableFloatStateOf(0f) }

    val animAngle = if (reduced) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "hero3d")
        val a by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
            label = "orbitAngle",
        )
        a
    }

    val pulse = if (reduced) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "heroPulse")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3_200, easing = LinearEasing), RepeatMode.Reverse),
            label = "pulseVal",
        )
        p
    }

    // Golden-ratio icosahedron vertices (normalized)
    val geometry = remember {
        val phi = ((1.0 + sqrt(5.0)) / 2.0).toFloat()
        val raw = listOf(
            Vec3(-1f, phi, 0f), Vec3(1f, phi, 0f), Vec3(-1f, -phi, 0f), Vec3(1f, -phi, 0f),
            Vec3(0f, -1f, phi), Vec3(0f, 1f, phi), Vec3(0f, -1f, -phi), Vec3(0f, 1f, -phi),
            Vec3(phi, 0f, -1f), Vec3(phi, 0f, 1f), Vec3(-phi, 0f, -1f), Vec3(-phi, 0f, 1f),
        ).map { v ->
            val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
            Vec3(v.x / len, v.y / len, v.z / len)
        }
        val edges = mutableListOf<Pair<Int, Int>>()
        for (i in raw.indices) {
            for (j in i + 1 until raw.size) {
                val dx = raw[i].x - raw[j].x
                val dy = raw[i].y - raw[j].y
                val dz = raw[i].z - raw[j].z
                val d = sqrt(dx * dx + dy * dy + dz * dz)
                if (d < 1.15f) edges += i to j
            }
        }
        val particles = List(22) { idx ->
            val t = idx * 2.39996f
            val r = 1.25f + (idx % 5) * 0.16f
            val y = ((idx % 7) - 3) * 0.28f
            Vec3(cos(t) * r, y, sin(t) * r)
        }
        Triple(raw, edges, particles)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics {}
            .pointerInput(Unit) {
                detectTapGestures {
                    dragYaw += 0.9f
                }
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    dragPitch = (dragPitch - dragAmount * 0.008f).coerceIn(-1.1f, 1.1f)
                }
            },
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseScale = minOf(size.width, size.height) * 0.30f

        // Layered atmospheric aurora glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    (if (mode == 2) emerald else accent).copy(alpha = 0.20f + 0.06f * pulse),
                    emerald.copy(alpha = 0.07f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = baseScale * 2.15f,
            ),
            center = Offset(cx, cy),
            radius = baseScale * 2.15f,
        )

        val yaw = animAngle + dragYaw
        val pitch = 0.38f + sin(animAngle) * 0.18f + dragPitch

        when (mode) {
            1 -> {
                // Mode 1: Split Graph — 1 central payment exploding along glowing curved arcs to 3 friends
                val hub = Offset(cx, cy - baseScale * 0.36f)
                val satellites = listOf(
                    Offset(cx - baseScale * 1.05f, cy + baseScale * 0.58f) to emerald,
                    Offset(cx, cy + baseScale * 0.78f) to accent,
                    Offset(cx + baseScale * 1.05f, cy + baseScale * 0.58f) to emerald,
                )
                // Dashed arc rings behind
                drawCircle(
                    color = muted.copy(alpha = 0.18f),
                    radius = baseScale * 1.05f,
                    center = Offset(cx, cy + baseScale * 0.10f),
                    style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), animAngle * 40f)),
                )
                satellites.forEachIndexed { idx, (dest, col) ->
                    val ctrl = Offset((hub.x + dest.x) * 0.5f, hub.y + (dest.y - hub.y) * 0.18f - 24f)
                    val path = Path().apply {
                        moveTo(hub.x, hub.y)
                        quadraticTo(ctrl.x, ctrl.y, dest.x, dest.y)
                    }
                    drawPath(path, col.copy(alpha = 0.42f), style = Stroke(width = 3f, cap = StrokeCap.Round))
                    // Moving energy bead along each arc
                    val t = ((animAngle / (2f * PI).toFloat()) * 2f + idx * 0.33f) % 1f
                    val bx = (1 - t) * (1 - t) * hub.x + 2 * (1 - t) * t * ctrl.x + t * t * dest.x
                    val by = (1 - t) * (1 - t) * hub.y + 2 * (1 - t) * t * ctrl.y + t * t * dest.y
                    drawCircle(col, radius = 8f, center = Offset(bx, by))
                    drawCircle(col.copy(alpha = 0.28f), radius = 18f, center = Offset(bx, by))
                    // Satellite node
                    drawCircle(col.copy(alpha = 0.22f), radius = 34f, center = dest)
                    drawCircle(ink, radius = 23f, center = dest)
                    drawCircle(col, radius = 23f, center = dest, style = Stroke(width = 3f))
                    drawCircle(col, radius = 7f, center = dest)
                }
                // Glowing central ₹3,000 hub
                drawCircle(accent.copy(alpha = 0.20f + 0.08f * pulse), radius = 64f, center = hub)
                drawCircle(ink, radius = 44f, center = hub)
                drawCircle(accent, radius = 44f, center = hub, style = Stroke(width = 3.5f))
                drawCircle(accent.copy(alpha = 0.85f), radius = 14f, center = hub)
            }
            2 -> {
                // Mode 2: Local Vault Radar Shield — 3D tilted concentric orbital rings
                for (ring in 1..4) {
                    val r = baseScale * (0.45f + ring * 0.30f + pulse * 0.05f)
                    drawCircle(
                        color = emerald.copy(alpha = 0.34f - ring * 0.06f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(
                            width = if (ring == 2) 2.5f else 1.5f,
                            pathEffect = if (ring % 2 == 1) PathEffect.dashPathEffect(floatArrayOf(12f, 12f), animAngle * 35f * ring) else null,
                        ),
                    )
                }
                // Orbiting encrypted key particles
                for (k in 0 until 6) {
                    val ang = animAngle * (if (k % 2 == 0) 1f else -0.8f) + k * (PI.toFloat() / 3f)
                    val v = rotateVec(Vec3(cos(ang) * 1.15f, sin(ang) * 0.45f, sin(ang) * 1.0f), pitch * 0.7f, yaw * 0.3f)
                    val (px, py, sc) = project(v, cx, cy, baseScale)
                    drawCircle(
                        color = (if (k % 2 == 0) accent else emerald).copy(alpha = (0.35f + 0.55f * sc).coerceIn(0f, 1f)),
                        radius = (5f + 6f * sc),
                        center = Offset(px, py),
                    )
                }
                // Solid glowing shield silhouette at center
                val sw = baseScale * 0.72f
                val sh = baseScale * 0.84f
                val shield = Path().apply {
                    moveTo(cx, cy - sh * 0.58f)
                    lineTo(cx + sw * 0.52f, cy - sh * 0.34f)
                    lineTo(cx + sw * 0.49f, cy + sh * 0.08f)
                    cubicTo(cx + sw * 0.44f, cy + sh * 0.34f, cx + sw * 0.24f, cy + sh * 0.50f, cx, cy + sh * 0.58f)
                    cubicTo(cx - sw * 0.24f, cy + sh * 0.50f, cx - sw * 0.44f, cy + sh * 0.34f, cx - sw * 0.49f, cy + sh * 0.08f)
                    lineTo(cx - sw * 0.52f, cy - sh * 0.34f)
                    close()
                }
                drawPath(shield, brush = Brush.verticalGradient(listOf(emerald.copy(alpha = 0.26f), ink.copy(alpha = 0.90f))))
                drawPath(shield, color = emerald, style = Stroke(width = 4f))
                val tick = Path().apply {
                    moveTo(cx - sw * 0.19f, cy + sh * 0.02f)
                    lineTo(cx - sw * 0.04f, cy + sh * 0.17f)
                    lineTo(cx + sw * 0.22f, cy - sh * 0.12f)
                }
                drawPath(tick, color = accent, style = Stroke(width = 5f, cap = StrokeCap.Round))
            }
            else -> {
                // Mode 0: True 3D-projected rotating icosahedron glass prism + orbiting nodes
                val (rawVerts, edges, particles) = geometry
                val transformed = rawVerts.map { rotateVec(it, pitch, yaw) }
                val projected = transformed.map { project(it, cx, cy, baseScale) }

                // Subtle tilted outer orbit ring
                val orbitPts = (0..48).map { step ->
                    val a = step * (2f * PI.toFloat() / 48f)
                    val v = rotateVec(Vec3(cos(a) * 1.48f, 0f, sin(a) * 1.48f), 0.52f, -yaw * 0.4f)
                    project(v, cx, cy, baseScale)
                }
                val orbitPath = Path().apply {
                    orbitPts.forEachIndexed { i, (ox, oy, _) ->
                        if (i == 0) moveTo(ox, oy) else lineTo(ox, oy)
                    }
                }
                drawPath(orbitPath, color = accent.copy(alpha = 0.22f), style = Stroke(width = 2f))

                // Ambient depth-sorted dust particles
                particles.forEachIndexed { idx, p ->
                    val rp = rotateVec(p, pitch * 0.3f, yaw * 0.65f + idx * 0.1f)
                    val (px, py, sc) = project(rp, cx, cy, baseScale)
                    drawCircle(
                        color = (if (idx % 3 == 0) accent else emerald).copy(alpha = (0.14f + 0.36f * sc).coerceIn(0f, 0.7f)),
                        radius = (1.8f + 3.2f * sc),
                        center = Offset(px, py),
                    )
                }

                // Depth-sorted edges (back edges dim emerald, front edges luminous lime)
                val sortedEdges = edges.sortedByDescending { (a, b) -> (transformed[a].z + transformed[b].z) * 0.5f }
                for ((a, b) in sortedEdges) {
                    val (ax, ay, aScale) = projected[a]
                    val (bx, by, bScale) = projected[b]
                    val depth = ((aScale + bScale) * 0.5f).coerceIn(0.65f, 1.4f)
                    val frontness = ((depth - 0.65f) / 0.75f).coerceIn(0f, 1f)
                    drawLine(
                        color = androidx.compose.ui.graphics.lerp(emerald, accent, frontness)
                            .copy(alpha = 0.18f + frontness * 0.68f),
                        start = Offset(ax, ay),
                        end = Offset(bx, by),
                        strokeWidth = 1.4f + frontness * 2.4f,
                        cap = StrokeCap.Round,
                    )
                }

                // Glowing vertices
                projected.forEachIndexed { idx, (vx, vy, sc) ->
                    val frontness = ((sc - 0.65f) / 0.75f).coerceIn(0f, 1f)
                    val col = if (idx % 3 == 0) accent else emerald
                    drawCircle(col.copy(alpha = 0.20f + frontness * 0.25f), radius = (6f + frontness * 10f), center = Offset(vx, vy))
                    drawCircle(col.copy(alpha = 0.55f + frontness * 0.45f), radius = (2.5f + frontness * 3.8f), center = Offset(vx, vy))
                }
            }
        }
    }
}

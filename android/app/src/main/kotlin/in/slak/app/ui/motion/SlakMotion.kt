package `in`.slak.app.ui.motion

import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import `in`.slak.app.ui.theme.SlakColors
import kotlinx.coroutines.delay

/**
 * Centralized compositor-only motion tokens & curves mirroring motion-craft-audit.
 * - Exit durations run ~0.67x of enter durations so UI gets out of the user's way quickly.
 * - Standard UI transitions stay <= 300ms.
 * - Zero scale(0) entrances (uses 0.93f-0.97f + alpha).
 */
object SlakMotionTokens {
    val EaseOutCubic = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)
    val EaseOutQuint = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
    val EaseSheet = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    const val MICRO_MS = 150
    const val UI_MS = 200
    const val ENTER_MS = 280
    const val EXIT_MS = 180
    const val REDUCED_FADE_MS = 120
    const val THEME_WIPE_MS = 420
}

/**
 * Dual-track reduced-motion check mirroring CSS `prefers-reduced-motion: reduce`.
 * Re-checks Android Settings.Global.ANIMATOR_DURATION_SCALE on every ON_RESUME so
 * toggling "Remove animations" in system settings takes effect immediately.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    fun readScale(): Boolean = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)

    var reduced by remember(context) { mutableStateOf(readScale()) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reduced = readScale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return reduced
}

/**
 * Compositor-only tactile press scale (0.97f) using graphicsLayer.
 * Drops spatial scale under reduced motion.
 */
fun Modifier.slakPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
): Modifier = composed {
    val reduced = rememberReducedMotion()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) pressedScale else 1f,
        animationSpec = tween(
            durationMillis = if (pressed) 90 else SlakMotionTokens.MICRO_MS,
            easing = SlakMotionTokens.EaseOutCubic,
        ),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Core Pattern #2 — Number Odometer with tabular numerals (`tnum`) and clean single-value TalkBack semantics.
 * Slides smoothly vertically when the value changes; crisp 120ms opacity crossfade under reduced motion.
 */
@Composable
fun SlakOdometerText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Bold,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    AnimatedContent(
        targetState = text,
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = text },
        transitionSpec = {
            if (reduced) {
                fadeIn(tween(SlakMotionTokens.REDUCED_FADE_MS)) togetherWith
                    fadeOut(tween(SlakMotionTokens.REDUCED_FADE_MS))
            } else {
                (slideInVertically(
                    animationSpec = tween(SlakMotionTokens.ENTER_MS, easing = SlakMotionTokens.EaseOutQuint),
                ) { fullHeight -> (fullHeight * 0.45f).toInt() } +
                    fadeIn(tween(SlakMotionTokens.UI_MS, easing = SlakMotionTokens.EaseOutCubic))) togetherWith
                    (slideOutVertically(
                        animationSpec = tween(SlakMotionTokens.EXIT_MS, easing = SlakMotionTokens.EaseOutCubic),
                    ) { fullHeight -> -(fullHeight * 0.45f).toInt() } +
                        fadeOut(tween(SlakMotionTokens.EXIT_MS, easing = SlakMotionTokens.EaseOutCubic)))
            }
        },
        label = "odometer",
    ) { value ->
        Text(
            text = value,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = FontFamily.Monospace,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * Core Pattern #8 — Checkmark Draw-In (ring traces first, tick follows after 180ms delay).
 * Decorative canvas is hidden from TalkBack; callers show visible status copy alongside it.
 */
@Composable
fun SlakCheckmarkDraw(
    color: Color,
    size: Dp = 20.dp,
    strokeWidth: Dp = 2.2.dp,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val ringProgress = remember { Animatable(if (reduced) 1f else 0f) }
    val tickProgress = remember { Animatable(if (reduced) 1f else 0f) }

    LaunchedEffect(reduced) {
        if (reduced) {
            ringProgress.snapTo(1f)
            tickProgress.snapTo(1f)
        } else {
            ringProgress.animateTo(1f, tween(340, easing = SlakMotionTokens.EaseOutCubic))
        }
    }
    LaunchedEffect(reduced) {
        if (!reduced) {
            delay(180)
            tickProgress.animateTo(1f, tween(240, easing = SlakMotionTokens.EaseOutQuint))
        }
    }

    Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
        val sw = strokeWidth.toPx()
        val inset = sw / 2f
        val arcSize = Size(this.size.width - sw, this.size.height - sw)
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * ringProgress.value,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = sw, cap = StrokeCap.Round),
        )
        if (tickProgress.value > 0f) {
            val w = this.size.width
            val h = this.size.height
            val fullTick = Path().apply {
                moveTo(w * 0.28f, h * 0.52f)
                lineTo(w * 0.44f, h * 0.67f)
                lineTo(w * 0.72f, h * 0.35f)
            }
            val partial = Path()
            val measure = PathMeasure().apply { setPath(fullTick, false) }
            measure.getSegment(0f, measure.length * tickProgress.value, partial, true)
            drawPath(
                path = partial,
                color = color,
                style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/**
 * Core Pattern #10 — Smooth Delete / Disclosure Collapse (exit faster than enter).
 */
@Composable
fun SlakCollapsibleSection(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    val reduced = rememberReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reduced) {
            fadeIn(tween(SlakMotionTokens.REDUCED_FADE_MS))
        } else {
            expandVertically(tween(SlakMotionTokens.ENTER_MS, easing = SlakMotionTokens.EaseOutQuint)) +
                fadeIn(tween(SlakMotionTokens.UI_MS, easing = SlakMotionTokens.EaseOutCubic))
        },
        exit = if (reduced) {
            fadeOut(tween(SlakMotionTokens.REDUCED_FADE_MS))
        } else {
            shrinkVertically(tween(SlakMotionTokens.EXIT_MS, easing = SlakMotionTokens.EaseOutCubic)) +
                fadeOut(tween(150, easing = SlakMotionTokens.EaseOutCubic))
        },
    ) {
        content()
    }
}

/**
 * Data Feedback — GPU-composited progress bar using scaleX (transform-origin 0, 0.5)
 * with a subtle top specular sheen highlight. Never animates layout width directly.
 */
@Composable
fun SlakProgressBar(
    progress: Float,
    color: Color,
    trackColor: Color = SlakColors.BgCanvas,
    contentDesc: String,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val target = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = if (reduced) {
            tween(SlakMotionTokens.REDUCED_FADE_MS)
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "progressFill",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(trackColor)
            .semantics { contentDescription = contentDesc },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .graphicsLayer {
                    scaleX = animated
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .clip(CircleShape)
                .background(color),
        ) {
            // Subtle top specular highlight sheen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.22f)),
            )
        }
    }
}

/**
 * Notification Badge Pop — runs strictly once when count increases (never loops infinitely).
 */
@Composable
fun SlakBadgePop(
    count: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = rememberReducedMotion()
    var lastCount by remember { mutableIntStateOf(count) }
    val popScale = remember { Animatable(1f) }

    LaunchedEffect(count, reduced) {
        if (!reduced && count > lastCount) {
            popScale.snapTo(0.84f)
            popScale.animateTo(1.12f, tween(110, easing = SlakMotionTokens.EaseOutCubic))
            popScale.animateTo(1f, tween(140, easing = SlakMotionTokens.EaseOutQuint))
        }
        lastCount = count
    }

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = popScale.value
            scaleY = popScale.value
        },
    ) {
        content()
    }
}

/**
 * Material 3 Fade-Through + grounded scale (0.96 -> 1, never scale(0)) for peer tab switches.
 */
@Composable
fun <T> SlakFadeThrough(
    targetState: T,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val reduced = rememberReducedMotion()
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            if (reduced) {
                fadeIn(tween(SlakMotionTokens.REDUCED_FADE_MS)) togetherWith
                    fadeOut(tween(SlakMotionTokens.REDUCED_FADE_MS))
            } else {
                (fadeIn(tween(220, delayMillis = 55, easing = SlakMotionTokens.EaseOutCubic)) +
                    scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(260, easing = SlakMotionTokens.EaseOutQuint),
                    )) togetherWith
                    fadeOut(tween(110, easing = SlakMotionTokens.EaseOutCubic))
            }
        },
        label = "fadeThrough",
    ) { state ->
        content(state)
    }
}

/**
 * Grounded entrance wrapper for cards & sections (starts at scale 0.97 + alpha 0, never scale(0)).
 */
@Composable
fun SlakEntrance(
    visible: Boolean = true,
    content: @Composable () -> Unit,
) {
    val reduced = rememberReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = if (reduced) {
            fadeIn(tween(SlakMotionTokens.REDUCED_FADE_MS))
        } else {
            fadeIn(tween(SlakMotionTokens.UI_MS, easing = SlakMotionTokens.EaseOutCubic)) +
                scaleIn(
                    initialScale = 0.97f,
                    animationSpec = tween(SlakMotionTokens.ENTER_MS, easing = SlakMotionTokens.EaseOutQuint),
                )
        },
        exit = fadeOut(tween(SlakMotionTokens.EXIT_MS, easing = SlakMotionTokens.EaseOutCubic)),
    ) {
        content()
    }
}

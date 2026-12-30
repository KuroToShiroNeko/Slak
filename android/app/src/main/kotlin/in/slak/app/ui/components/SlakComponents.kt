package `in`.slak.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.slak.app.ui.motion.SlakCheckmarkDraw
import `in`.slak.app.ui.motion.SlakMotionTokens
import `in`.slak.app.ui.motion.rememberReducedMotion
import `in`.slak.app.ui.motion.slakPressScale
import `in`.slak.app.ui.theme.SlakColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient atmospheric radial mesh behind every screen (Impeccable / modern fintech polish).
 * Pure GPU Canvas; freezes gracefully under reduced motion.
 */
@Composable
fun SlakAuroraBackdrop(modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val bgScreen = SlakColors.BgScreen
    val bgCanvas = SlakColors.BgCanvas
    val accent = SlakColors.AccentLime
    val emerald = SlakColors.PositiveEmerald
    val isDark = SlakColors.palette.isDark

    val drift = if (reduced) {
        0f
    } else {
        val t = rememberInfiniteTransition(label = "aurora")
        val v by t.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(22_000, easing = LinearEasing), RepeatMode.Restart),
            label = "drift",
        )
        v
    }

    Canvas(modifier = modifier.fillMaxSize().clearAndSetSemantics {}) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(bgScreen, bgCanvas),
            ),
        )
        val orb1 = Offset(
            size.width * (0.20f + 0.10f * sin(drift)),
            size.height * (0.12f + 0.04f * cos(drift)),
        )
        val orb2 = Offset(
            size.width * (0.85f + 0.08f * cos(drift)),
            size.height * (0.26f + 0.06f * sin(drift)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = if (isDark) 0.11f else 0.07f),
                    Color.Transparent,
                ),
                center = orb1,
                radius = size.width * 0.85f,
            ),
            center = orb1,
            radius = size.width * 0.85f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    emerald.copy(alpha = if (isDark) 0.12f else 0.08f),
                    Color.Transparent,
                ),
                center = orb2,
                radius = size.width * 0.72f,
            ),
            center = orb2,
            radius = size.width * 0.72f,
        )
    }
}

@Composable
fun slakTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SlakColors.AccentLime,
    unfocusedBorderColor = SlakColors.Border,
    focusedTextColor = SlakColors.TextPrimary,
    unfocusedTextColor = SlakColors.TextPrimary,
    focusedLabelColor = SlakColors.AccentLime,
    unfocusedLabelColor = SlakColors.TextMuted,
    cursorColor = SlakColors.AccentLime,
    focusedContainerColor = SlakColors.BgCanvas.copy(alpha = 0.55f),
    unfocusedContainerColor = SlakColors.BgCanvas.copy(alpha = 0.35f),
)

/**
 * Elevated botanical glass card with diagonal gradient depth & subtle top-lit rim bevel.
 */
@Composable
fun SlakCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val isDark = SlakColors.palette.isDark
    val surfaceTop = if (isDark) Color(0xFF1D3E2C) else Color(0xFFFFFFFF)
    val surfaceBot = if (isDark) Color(0xFF12281C) else Color(0xFFF3F8F5)
    val rimTop = if (isDark) Color(0x38D5E8D5) else Color(0x281B5E3A)
    val rimBot = SlakColors.Border

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(colors = listOf(surfaceTop, surfaceBot)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(colors = listOf(rimTop, rimBot)),
                shape = RoundedCornerShape(24.dp),
            )
            .padding(16.dp),
    ) {
        content()
    }
}

/**
 * Spotlight Hero Card with radial lime glow & elevated top bevel.
 */
@Composable
fun SlakHeroCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val isDark = SlakColors.palette.isDark
    val top = if (isDark) Color(0xFF214A34) else Color(0xFFFFFFFF)
    val bot = if (isDark) Color(0xFF11261B) else Color(0xFFEDF6F0)
    val glow = SlakColors.AccentLime.copy(alpha = if (isDark) 0.14f else 0.08f)
    val rimTop = SlakColors.AccentLime.copy(alpha = if (isDark) 0.34f else 0.25f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(colors = listOf(top, bot)))
            .background(
                Brush.radialGradient(
                    colors = listOf(glow, Color.Transparent),
                    center = Offset(120f, 80f),
                    radius = 540f,
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(colors = listOf(rimTop, SlakColors.Border)),
                shape = RoundedCornerShape(28.dp),
            )
            .padding(20.dp),
    ) {
        content()
    }
}

@Composable
fun SlakScreenTitle(title: String, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = SlakColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            modifier = Modifier.semantics { heading() },
        )
        if (trailing != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SlakColors.Surface2)
                    .border(1.dp, SlakColors.Border, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = trailing,
                    color = SlakColors.TextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
fun SlakErrorText(message: String?) {
    message?.let {
        Text(
            text = it,
            color = SlakColors.NegativeCoral,
            fontSize = 12.sp,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/**
 * Animated radial arc gauge showing remaining discretionary budget ratio cleanly.
 */
@Composable
fun SlakBudgetArcGauge(
    ratio: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val track = SlakColors.Border
    val anim by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = if (reduced) {
            tween(SlakMotionTokens.REDUCED_FADE_MS)
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow)
        },
        label = "arcGauge",
    )
    Canvas(modifier = modifier.clearAndSetSemantics {}) {
        val sw = 8.dp.toPx()
        val inset = sw / 2f
        val arcSize = Size(size.width - sw, size.height - sw)
        drawArc(
            color = track,
            startAngle = 140f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = sw, cap = StrokeCap.Round),
        )
        if (anim > 0f) {
            drawArc(
                color = color,
                startAngle = 140f,
                sweepAngle = 260f * anim,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Proportional dual-tone split bar: shows Personal Spend (lime) vs Receivable IOU (emerald).
 */
@Composable
fun SlakProportionalSplitBar(
    personalFraction: Float,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val frac by animateFloatAsState(
        targetValue = personalFraction.coerceIn(0.05f, 0.95f),
        animationSpec = if (reduced) {
            tween(SlakMotionTokens.REDUCED_FADE_MS)
        } else {
            spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "splitBar",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(SlakColors.PositiveEmerald),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .graphicsLayer {
                    scaleX = frac
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .clip(CircleShape)
                .background(SlakColors.AccentLime),
        )
    }
}

/**
 * Shared-element sliding pill indicator (Motion `layoutId` equivalent in Jetpack Compose).
 */
@Composable
fun <T> SlakSegmentedTabs(
    items: List<Pair<T, String>>,
    selectedItem: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = rememberReducedMotion()
    val selectedIndex = items.indexOfFirst { it.first == selectedItem }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SlakColors.Surface1)
            .border(1.dp, SlakColors.Border, RoundedCornerShape(16.dp))
            .padding(4.dp),
    ) {
        val segWidth = maxWidth / items.size
        val pillOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = if (reduced) {
                tween(SlakMotionTokens.REDUCED_FADE_MS)
            } else {
                spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
            },
            label = "pillOffset",
        )

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(12.dp))
                .background(SlakColors.AccentLime),
        )

        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            items.forEach { (value, label) ->
                val active = value == selectedItem
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .slakPressScale(interaction, 0.96f)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(value) },
                        )
                        .semantics { selected = active },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (active) SlakColors.OnAccent else SlakColors.TextMuted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

/**
 * Morphing Submit Button (idle -> ring-then-tick checkmark confirmation) with tactile press scale.
 */
@Composable
fun SlakMorphSubmitButton(
    label: String,
    confirmedLabel: String,
    isConfirmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val reduced = rememberReducedMotion()
    Button(
        onClick = onClick,
        interactionSource = interaction,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isConfirmed) SlakColors.PositiveEmerald else SlakColors.AccentLime,
            contentColor = SlakColors.OnAccent,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .slakPressScale(interaction, 0.97f),
    ) {
        AnimatedContent(
            targetState = isConfirmed,
            transitionSpec = {
                fadeIn(tween(if (reduced) SlakMotionTokens.REDUCED_FADE_MS else SlakMotionTokens.UI_MS)) togetherWith
                    fadeOut(tween(if (reduced) SlakMotionTokens.REDUCED_FADE_MS else SlakMotionTokens.MICRO_MS))
            },
            label = "submitMorph",
        ) { done ->
            if (done) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SlakCheckmarkDraw(color = SlakColors.OnAccent, size = 18.dp, strokeWidth = 2.4.dp)
                    Text(
                        confirmedLabel,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            } else {
                Text(
                    label,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/**
 * Styled floating pill SnackbarHost matching the Slak forest design system.
 */
@Composable
fun SlakSnackbarHost(hostState: SnackbarHostState) {
    SnackbarHost(hostState = hostState) { data: SnackbarData ->
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(SlakColors.Surface3)
                .border(1.dp, SlakColors.AccentLime.copy(alpha = 0.40f), RoundedCornerShape(999.dp))
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SlakIcons.Spark(color = SlakColors.AccentLime, size = 14.dp)
                Text(
                    text = data.visuals.message,
                    color = SlakColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                )
            }
        }
    }
}

/**
 * WCAG SC 1.4.1 status badge: pairs color with explicit text label + dot indicator.
 */
@Composable
fun SlakStatusBadge(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
        Text(
            text = label,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

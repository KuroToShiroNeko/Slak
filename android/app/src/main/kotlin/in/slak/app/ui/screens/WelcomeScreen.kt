package `in`.slak.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.slak.app.ui.components.SlakIcons
import `in`.slak.app.ui.motion.SlakHero3DScene
import `in`.slak.app.ui.motion.SlakMotionTokens
import `in`.slak.app.ui.motion.rememberReducedMotion
import `in`.slak.app.ui.motion.slakPressScale
import `in`.slak.app.ui.theme.SlakColors
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class WelcomeSlide(
    val eyebrow: String,
    val title: String,
    val body: String,
    val metricLeftLabel: String,
    val metricLeftValue: String,
    val metricRightLabel: String,
    val metricRightValue: String,
    val sceneMode: Int,
)

private val welcomeSlides = listOf(
    WelcomeSlide(
        eyebrow = "LOCAL-FIRST PERSONAL FINANCE",
        title = "Spend clearly.\nSplit without chaos.",
        body = "Your real Safe-to-Spend allowance and group IOUs live in one calm, private double-entry ledger on your phone.",
        metricLeftLabel = "Math engine",
        metricLeftValue = "Long paise",
        metricRightLabel = "Cloud PII",
        metricRightValue = "Zero bytes",
        sceneMode = 0,
    ),
    WelcomeSlide(
        eyebrow = "TRUE NET-SPEND REALITY",
        title = "Split ₹3,000 four ways\nin one line.",
        body = "Stop letting group dinners wreck your monthly budget. Slak posts ₹750 personal food and ₹2,250 receivable automatically.",
        metricLeftLabel = "Your net hit",
        metricLeftValue = "₹750",
        metricRightLabel = "Friends owe you",
        metricRightValue = "+₹2,250",
        sceneMode = 1,
    ),
    WelcomeSlide(
        eyebrow = "DPDP & PLAY PRIVACY BY DESIGN",
        title = "Your money stays\nstrictly yours.",
        body = "No account sign-ups, no ads, no READ_SMS, no INTERNET permission, and AES-256-GCM encrypted .slakbak backups.",
        metricLeftLabel = "Backup cipher",
        metricLeftValue = "AES-256-GCM",
        metricRightLabel = "Network perms",
        metricRightValue = "0 required",
        sceneMode = 2,
    ),
)

/**
 * Full-bleed first-run Welcome & Landing Showcase featuring a live 3D perspective-projected
 * Jetpack Compose hero canvas (drag-to-orbit!), animated split diagram, and vault shield.
 */
@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { welcomeSlides.size })
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    val haptics = LocalHapticFeedback.current
    val ctaInteraction = remember { MutableInteractionSource() }
    val isLast = pagerState.currentPage == welcomeSlides.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        // Minimal brand header
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SlakIcons.BrandLogo(
                    bgColor = SlakColors.AccentLime,
                    leafColor = SlakColors.OnAccent,
                    size = 34.dp,
                )
                Text(
                    "Slak",
                    color = SlakColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                )
            }
            if (!isLast) {
                TextButton(
                    onClick = onGetStarted,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Skip", color = SlakColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Spacer(Modifier.height(48.dp))
            }
        }

        // Interactive 3D Hero Pager with Carousel Depth (#9: scale + alpha + parallax linked to offset)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            val slide = welcomeSlides[page]
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (!reduced) {
                            val s = 1f - 0.08f * pageOffset
                            scaleX = s
                            scaleY = s
                            alpha = 1f - 0.42f * pageOffset
                            translationX = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction) * -28f
                        }
                    },
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Live 3D motion graphic centerpiece (drag to orbit!)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SlakHero3DScene(
                        modifier = Modifier.fillMaxSize(),
                        mode = slide.sceneMode,
                    )
                    if (page == 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(SlakColors.Surface1.copy(alpha = 0.85f))
                                .border(1.dp, SlakColors.Border, RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                "Tap to spin · Swipe for tour",
                                color = SlakColors.TextDim,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }

                // Choreographed Typography & Live Stat Pills
                AnimatedContent(
                    targetState = slide,
                    transitionSpec = {
                        if (reduced) {
                            fadeIn(tween(SlakMotionTokens.REDUCED_FADE_MS)) togetherWith
                                fadeOut(tween(SlakMotionTokens.REDUCED_FADE_MS))
                        } else {
                            (fadeIn(tween(260, easing = SlakMotionTokens.EaseOutCubic)) +
                                slideInVertically(tween(300, easing = SlakMotionTokens.EaseOutQuint)) { 24 }) togetherWith
                                fadeOut(tween(150))
                        }
                    },
                    label = "slideCopy",
                ) { s ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = s.eyebrow,
                            color = SlakColors.AccentLime,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = s.title,
                            color = SlakColors.TextPrimary,
                            fontSize = 31.sp,
                            lineHeight = 35.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.9).sp,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = s.body,
                            color = SlakColors.TextMuted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StatPill(s.metricLeftLabel, s.metricLeftValue, SlakColors.AccentLime, Modifier.weight(1f))
                            StatPill(s.metricRightLabel, s.metricRightValue, SlakColors.PositiveEmerald, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Compositor-only pagination indicator (scales via graphicsLayer, never animates layout width!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(welcomeSlides.size) { index ->
                val active = index == pagerState.currentPage
                val pillScale by animateFloatAsState(
                    targetValue = if (active) 1f else 0.30f,
                    animationSpec = if (reduced) {
                        tween(SlakMotionTokens.REDUCED_FADE_MS)
                    } else {
                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
                    },
                    label = "pillScale",
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(8.dp)
                        .width(26.dp)
                        .graphicsLayer { scaleX = pillScale }
                        .clip(CircleShape)
                        .background(if (active) SlakColors.AccentLime else SlakColors.Border),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Primary Tactile CTA with Haptic Feedback
        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (isLast) {
                    onGetStarted()
                } else {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                }
            },
            interactionSource = ctaInteraction,
            colors = ButtonDefaults.buttonColors(
                containerColor = SlakColors.AccentLime,
                contentColor = SlakColors.OnAccent,
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .slakPressScale(ctaInteraction, 0.96f),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (isLast) "Set up my ledger" else "Continue",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                SlakIcons.ArrowRight(color = SlakColors.OnAccent, size = 18.dp)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SlakColors.Surface1)
            .border(1.dp, SlakColors.Border, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, color = SlakColors.TextDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        Text(value, color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

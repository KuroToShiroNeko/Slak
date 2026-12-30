package `in`.slak.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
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

@Composable
fun slakTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SlakColors.AccentLime,
    unfocusedBorderColor = SlakColors.Border,
    focusedTextColor = SlakColors.TextPrimary,
    unfocusedTextColor = SlakColors.TextPrimary,
    focusedLabelColor = SlakColors.AccentLime,
    unfocusedLabelColor = SlakColors.TextMuted,
    cursorColor = SlakColors.AccentLime,
)

@Composable
fun SlakCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, SlakColors.Border, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = SlakColors.Surface1,
    ) {
        Box(modifier = Modifier.padding(16.dp)) { content() }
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
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        if (trailing != null) {
            Text(
                text = trailing,
                color = SlakColors.TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
            )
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
 * Shared-element sliding pill indicator (Motion `layoutId` equivalent in Jetpack Compose).
 * Uses GPU-smooth offset + spring physics, snapping cleanly under reduced motion.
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
                    Text(confirmedLabel, fontWeight = FontWeight.Bold)
                }
            } else {
                Text(label, fontWeight = FontWeight.Bold)
            }
        }
    }
}

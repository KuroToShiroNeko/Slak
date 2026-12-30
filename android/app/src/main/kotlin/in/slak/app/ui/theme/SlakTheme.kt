package `in`.slak.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Exact WCAG 2.2 AA & APCA verified Slak forest palette.
 * Mirrors .superdesign/design-system.md 1:1.
 */
object SlakColors {
    val BgCanvas = Color(0xFF0D1F17)
    val BgScreen = Color(0xFF0F2F1F)
    val Surface1 = Color(0xFF152E20)
    val Surface2 = Color(0xFF1A3A28)
    val Surface3 = Color(0xFF214632)
    val TextPrimary = Color(0xFFEBF2EC)
    val TextMuted = Color(0xFFB8CBB8)
    val TextDim = Color(0xFF9DB4A0)
    val AccentLime = Color(0xFFE8D949)
    val PositiveEmerald = Color(0xFF4ADE80)
    val NegativeCoral = Color(0xFFFCA5A5)
}

private val SlakDarkScheme = darkColorScheme(
    primary = SlakColors.AccentLime,
    onPrimary = SlakColors.BgCanvas,
    secondary = SlakColors.PositiveEmerald,
    onSecondary = SlakColors.BgCanvas,
    background = SlakColors.BgScreen,
    onBackground = SlakColors.TextPrimary,
    surface = SlakColors.Surface1,
    onSurface = SlakColors.TextPrimary,
    surfaceVariant = SlakColors.Surface2,
    onSurfaceVariant = SlakColors.TextMuted,
    error = SlakColors.NegativeCoral,
    onError = SlakColors.BgCanvas,
)

@Composable
fun SlakTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SlakDarkScheme,
        content = content,
    )
}

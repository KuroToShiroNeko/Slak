package `in`.slak.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic WCAG 2.2 AA & APCA verified color palette supporting both
 * Slak Dark Forest and Slak Light Botanical themes cleanly.
 */
@Immutable
data class SlakPalette(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgScreen: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val textDim: Color,
    val accent: Color,
    val onAccent: Color,
    val positive: Color,
    val negative: Color,
    val dangerSurface: Color,
)

private val DarkPalette = SlakPalette(
    isDark = true,
    bgCanvas = Color(0xFF0D1F17),
    bgScreen = Color(0xFF0F2F1F),
    surface1 = Color(0xFF152E20),
    surface2 = Color(0xFF1A3A28),
    surface3 = Color(0xFF214632),
    border = Color(0x24B8CBB8),
    textPrimary = Color(0xFFEBF2EC),
    textMuted = Color(0xFFB8CBB8),
    textDim = Color(0xFF9DB4A0),
    accent = Color(0xFFE8D949),
    onAccent = Color(0xFF0D1F17),
    positive = Color(0xFF4ADE80),
    negative = Color(0xFFFCA5A5),
    dangerSurface = Color(0x28FF7A7A),
)

private val LightPalette = SlakPalette(
    isDark = false,
    bgCanvas = Color(0xFFECF3EE),
    bgScreen = Color(0xFFF5F9F6),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFE8F1EB),
    surface3 = Color(0xFFDCEAE0),
    border = Color(0x24133524),
    textPrimary = Color(0xFF0E261A),
    textMuted = Color(0xFF315240),
    textDim = Color(0xFF4B6B59),
    accent = Color(0xFF1B5E3A),
    onAccent = Color(0xFFF5F9F6),
    positive = Color(0xFF157A3D),
    negative = Color(0xFFB3261E),
    dangerSurface = Color(0x1AB3261E),
)

val LocalSlakPalette = staticCompositionLocalOf { DarkPalette }

/** Back-compat accessor mapping to the active theme's primary dark palette tokens. */
object SlakColors {
    val palette: SlakPalette
        @Composable get() = LocalSlakPalette.current

    val BgCanvas: Color @Composable get() = LocalSlakPalette.current.bgCanvas
    val BgScreen: Color @Composable get() = LocalSlakPalette.current.bgScreen
    val Surface1: Color @Composable get() = LocalSlakPalette.current.surface1
    val Surface2: Color @Composable get() = LocalSlakPalette.current.surface2
    val Surface3: Color @Composable get() = LocalSlakPalette.current.surface3
    val Border: Color @Composable get() = LocalSlakPalette.current.border
    val TextPrimary: Color @Composable get() = LocalSlakPalette.current.textPrimary
    val TextMuted: Color @Composable get() = LocalSlakPalette.current.textMuted
    val TextDim: Color @Composable get() = LocalSlakPalette.current.textDim
    val AccentLime: Color @Composable get() = LocalSlakPalette.current.accent
    val OnAccent: Color @Composable get() = LocalSlakPalette.current.onAccent
    val PositiveEmerald: Color @Composable get() = LocalSlakPalette.current.positive
    val NegativeCoral: Color @Composable get() = LocalSlakPalette.current.negative
    val DangerSurface: Color @Composable get() = LocalSlakPalette.current.dangerSurface
}

private val SlakDarkScheme = darkColorScheme(
    primary = DarkPalette.accent,
    onPrimary = DarkPalette.onAccent,
    secondary = DarkPalette.positive,
    onSecondary = DarkPalette.bgCanvas,
    background = DarkPalette.bgScreen,
    onBackground = DarkPalette.textPrimary,
    surface = DarkPalette.surface1,
    onSurface = DarkPalette.textPrimary,
    surfaceVariant = DarkPalette.surface2,
    onSurfaceVariant = DarkPalette.textMuted,
    error = DarkPalette.negative,
    onError = DarkPalette.bgCanvas,
)

private val SlakLightScheme = lightColorScheme(
    primary = LightPalette.accent,
    onPrimary = LightPalette.onAccent,
    secondary = LightPalette.positive,
    onSecondary = LightPalette.surface1,
    background = LightPalette.bgScreen,
    onBackground = LightPalette.textPrimary,
    surface = LightPalette.surface1,
    onSurface = LightPalette.textPrimary,
    surfaceVariant = LightPalette.surface2,
    onSurfaceVariant = LightPalette.textMuted,
    error = LightPalette.negative,
    onError = LightPalette.surface1,
)

@Composable
fun SlakTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    val activePalette = if (darkTheme) DarkPalette else LightPalette
    val scheme = if (darkTheme) SlakDarkScheme else SlakLightScheme
    CompositionLocalProvider(LocalSlakPalette provides activePalette) {
        MaterialTheme(
            colorScheme = scheme,
            content = content,
        )
    }
}

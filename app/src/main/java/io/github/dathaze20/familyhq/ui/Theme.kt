package io.github.dathaze20.familyhq.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Deep night background, neon accents: a control center, not a toy. */
object HQ {
    val Ground = Color(0xFF0F1428)
    val Surface = Color(0xFF1B2140)
    val SurfaceRaised = Color(0xFF262E55)
    val Outline = Color(0xFF39436F)

    val Violet = Color(0xFF8B5CF6)
    val Cyan = Color(0xFF22D3EE)
    val Green = Color(0xFF34D399)
    val Gold = Color(0xFFFACC15)
    val Pink = Color(0xFFF472B6)
    val Orange = Color(0xFFFB923C)
    val Red = Color(0xFFF2555A)

    val TextPrimary = Color(0xFFF2F4F8)
    val TextSecondary = Color(0xFFB7C0D8)

    /** Each profile picks one; its circle ring and its screens glow in that color. */
    val ProfileColors = listOf(Violet, Cyan, Pink, Gold, Green, Orange)

    fun profileColor(index: Int): Color = ProfileColors[index.mod(ProfileColors.size)]

    val Sweep = Brush.linearGradient(listOf(Violet, Cyan))
    fun sweep(c: Color): Brush = Brush.linearGradient(listOf(c, c.copy(alpha = 0.55f)))
}

private val Scheme = darkColorScheme(
    primary = HQ.Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2350),
    onPrimaryContainer = Color(0xFFD9CCFF),
    secondary = HQ.Cyan,
    onSecondary = Color(0xFF00242B),
    tertiary = HQ.Green,
    background = HQ.Ground,
    onBackground = HQ.TextPrimary,
    surface = HQ.Surface,
    onSurface = HQ.TextPrimary,
    surfaceVariant = HQ.SurfaceRaised,
    onSurfaceVariant = HQ.TextSecondary,
    surfaceContainer = HQ.Surface,
    surfaceContainerHigh = HQ.SurfaceRaised,
    outline = HQ.Outline,
    error = HQ.Red,
)

// Sized a step smaller than Material's defaults so screens fit without scrolling, even with the
// phone's font size turned up.
private val Type = Typography().let { b ->
    b.copy(
        displaySmall = b.displaySmall.copy(fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 36.sp),
        headlineMedium = b.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
        headlineSmall = b.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp),
        titleLarge = b.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp),
        titleMedium = b.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = b.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
        labelSmall = b.labelSmall.copy(letterSpacing = 1.2.sp),
    )
}

@Composable
fun FamilyHqTheme(content: @Composable () -> Unit) {
    // Honors the phone's bigger-text setting, up to a point where layouts still fit one screen.
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides capped) {
        MaterialTheme(colorScheme = Scheme, typography = Type) {
            // Surface sets the default text and icon color to light, so nothing renders black.
            Surface(color = HQ.Ground, contentColor = HQ.TextPrimary, content = content)
        }
    }
}

private const val MAX_FONT_SCALE = 1.2f

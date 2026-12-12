package io.github.dathaze20.familyhq.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Deep night background, neon accents: a control center, not a toy. */
object HQ {
    val Ground = Color(0xFF0B0E1A)
    val Surface = Color(0xFF141829)
    val SurfaceRaised = Color(0xFF1C2238)
    val Outline = Color(0xFF2A3150)

    val Violet = Color(0xFF8B5CF6)
    val Cyan = Color(0xFF22D3EE)
    val Green = Color(0xFF34D399)
    val Gold = Color(0xFFFACC15)
    val Pink = Color(0xFFF472B6)
    val Orange = Color(0xFFFB923C)
    val Red = Color(0xFFF2555A)

    val TextPrimary = Color(0xFFF2F4F8)
    val TextSecondary = Color(0xFF9BA3B7)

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

private val Type = Typography().let { b ->
    b.copy(
        displaySmall = b.displaySmall.copy(fontWeight = FontWeight.Black),
        headlineMedium = b.headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = b.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp),
        titleLarge = b.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = b.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = b.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
        labelSmall = b.labelSmall.copy(letterSpacing = 1.2.sp),
    )
}

@Composable
fun FamilyHqTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
}

@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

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
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import io.github.dathaze20.familyhq.R
import androidx.compose.ui.unit.sp

/** Deep night background, neon accents: a control center, not a toy. */
object HQ {
    val Ground = Color(0xFF0A0E26)
    val Surface = Color(0xFF171D4A)
    val SurfaceRaised = Color(0xFF232B62)
    val Outline = Color(0xFF3A4485)

    val Violet = Color(0xFF8B5CF6)
    val Cyan = Color(0xFF22E3FF)
    val Green = Color(0xFFB6FF3B)
    val Gold = Color(0xFFFFD23F)
    val Pink = Color(0xFFFF3DCB)
    val Orange = Color(0xFFFF8A3D)
    val Red = Color(0xFFF2555A)

    val TextPrimary = Color(0xFFF2F4F8)
    val TextSecondary = Color(0xFFC3CEEC)

    /** Space lettering: only for big titles and money. Kids read everything else in Body. */
    val Space = FontFamily(
        Font(R.font.orbitron, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
        Font(R.font.orbitron, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
    )
    val Body = FontFamily(
        Font(R.font.exo2, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(R.font.exo2, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.exo2, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
        Font(R.font.exo2, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
        Font(R.font.exo2, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
        Font(R.font.exo2, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
    )

    /** The deep-space background behind every screen: violet up top fading to night. */
    val Sky = Brush.verticalGradient(listOf(Color(0xFF1C2366), Color(0xFF0F1440), Color(0xFF080B1F)))

    /** Frosted glass for cards: a little light at the top edge, clearer below. */
    val Glass = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.04f)))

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
private val Type = Typography().let { b0 ->
    val f = HQ.Body
    val b = b0.copy(
        displayLarge = b0.displayLarge.copy(fontFamily = HQ.Space), displayMedium = b0.displayMedium.copy(fontFamily = HQ.Space),
        displaySmall = b0.displaySmall.copy(fontFamily = HQ.Space),
        headlineLarge = b0.headlineLarge.copy(fontFamily = f), headlineMedium = b0.headlineMedium.copy(fontFamily = f),
        headlineSmall = b0.headlineSmall.copy(fontFamily = f), titleLarge = b0.titleLarge.copy(fontFamily = f),
        titleMedium = b0.titleMedium.copy(fontFamily = f), titleSmall = b0.titleSmall.copy(fontFamily = f),
        bodyLarge = b0.bodyLarge.copy(fontFamily = f), bodyMedium = b0.bodyMedium.copy(fontFamily = f),
        bodySmall = b0.bodySmall.copy(fontFamily = f), labelLarge = b0.labelLarge.copy(fontFamily = f),
        labelMedium = b0.labelMedium.copy(fontFamily = f), labelSmall = b0.labelSmall.copy(fontFamily = f),
    )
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
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(HQ.Sky)) {
                Surface(color = Color.Transparent, contentColor = HQ.TextPrimary, content = content)
            }
        }
    }
}

private const val MAX_FONT_SCALE = 1.2f

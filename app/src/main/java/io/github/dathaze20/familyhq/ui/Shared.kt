package io.github.dathaze20.familyhq.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Seasons
import io.github.dathaze20.familyhq.data.Weather
import java.time.LocalDate
import kotlin.random.Random

/** Back arrow, title, and an optional thing on the right. Same on every room. */
@Composable
fun RoomHeader(title: String, haptics: Haptics, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
        IconButton(onClick = { haptics.tick(); onBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        FitText(title, MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = 4.dp))
        trailing()
    }
}

/**
 * A launcher tile: big emoji, a label, and an optional status line. Sizes itself to whatever space
 * it gets, so a 3x3 grid fits a small phone with big fonts as well as a large one.
 */
@Composable
fun Tile(
    emoji: String,
    label: String,
    status: String?,
    accent: Color,
    haptics: Haptics,
    modifier: Modifier = Modifier,
    glow: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.4f, stiffness = 600f), label = "tile")
    val pulse by rememberInfiniteTransition(label = "glow").animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "glowA",
    )
    BoxWithConstraints(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(HQ.Glass)
            .background(if (glow) accent.copy(alpha = 0.14f) else Color.Transparent)
            .border(if (glow) 2.dp else 1.dp, accent.copy(alpha = if (glow) pulse else 0.4f), RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = null) { haptics.tap(); onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val h = maxHeight.value
        val emojiSp = (h * if (status != null) 0.36f else 0.44f).coerceIn(16f, 44f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            // Glass pictures read a touch bigger than emoji at the same size.
            GlassOrEmoji(emoji, (emojiSp * if (GlassArt.of(emoji) != null) 1.3f else 1.15f).dp)
            FitText(label, MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            if (status != null) FitText(status, MaterialTheme.typography.labelSmall, color = accent, textAlign = TextAlign.Center)
        }
    }
}

/** "🎄 Christmas is tomorrow". Shows by itself in the days before a holiday. */
@Composable
fun HolidayBanner(today: LocalDate, modifier: Modifier = Modifier, events: List<io.github.dathaze20.familyhq.data.FamilyEvent> = emptyList()) {
    val banner = remember(today, events) { Seasons.look(today, events).banner } ?: return
    FitText(
        banner,
        MaterialTheme.typography.labelLarge,
        color = HQ.Gold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(HQ.Gold.copy(alpha = 0.12f))
            .border(1.dp, HQ.Gold.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

/** The top-right weather: a picture and a word, no numbers. [compact] shows just the picture. */
@Composable
fun WeatherChip(weather: Weather?, haptics: Haptics, compact: Boolean = false, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(HQ.SurfaceRaised)
            .clickable { haptics.tap(); onClick() }
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = 6.dp),
    ) {
        WeatherBall(weather, if (compact) 40.dp else 54.dp)
        if (!compact) {
            Spacer(Modifier.width(6.dp))
            Column {
                Text(weather?.feel ?: "Set weather", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                if (weather != null) Text(weather.outfit.joinToString("") { it.first }, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

/**
 * Seasonal background: gentle snow in winter, drifting leaves in fall, petals in spring,
 * fireflies in summer. Drawn behind everything; cheap and quiet.
 */
@Composable
fun SeasonBackdrop(today: LocalDate) {
    val season = remember(today) { Seasons.season(today) }
    val flakes = remember(season) {
        val r = Random(7)
        List(28) { Triple(r.nextFloat(), r.nextFloat(), 0.4f + r.nextFloat() * 0.6f) }
    }
    val t by rememberInfiniteTransition(label = "season").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift",
    )
    val (color, radius) = when (season) {
        Seasons.Season.WINTER -> Color.White.copy(alpha = 0.35f) to 3.2f
        Seasons.Season.FALL -> HQ.Orange.copy(alpha = 0.28f) to 4.5f
        Seasons.Season.SPRING -> HQ.Pink.copy(alpha = 0.28f) to 3.6f
        Seasons.Season.SUMMER -> HQ.Gold.copy(alpha = 0.35f) to 2.4f
    }
    Canvas(Modifier.fillMaxSize()) {
        flakes.forEach { (x, y, speed) ->
            val fy = ((y + t * speed) % 1f) * size.height
            val sway = kotlin.math.sin((t * 6.28f * 3f + x * 10f).toDouble()).toFloat() * 14f
            drawCircle(color, radius * density * speed, Offset(x * size.width + sway, fy))
        }
    }
}

/** A thin bar for progress toward a goal. */
@Composable
fun ProgressBar(progress: Float, color: Color, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "bar")
    Box(modifier.clip(RoundedCornerShape(50)).background(HQ.Outline)) {
        Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(RoundedCornerShape(50)).background(color))
    }
}

/** Every routine has its own color, used on its chip, tiles and progress. */
fun routineColor(r: String): Color = when (r) {
    io.github.dathaze20.familyhq.data.Routines.MORNING -> HQ.Gold
    io.github.dathaze20.familyhq.data.Routines.AFTERNOON -> HQ.Cyan
    io.github.dathaze20.familyhq.data.Routines.JOBS -> HQ.Green
    io.github.dathaze20.familyhq.data.Routines.READY -> HQ.Violet
    else -> HQ.Pink
}

/**
 * The routine picker: big emoji on top, a short name under it, each in its own color. Five fit
 * across any phone without names getting cut to "Afterno…".
 */
@Composable
fun RoutineChips(selected: String, haptics: Haptics, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.fillMaxWidth()) {
        io.github.dathaze20.familyhq.data.Routines.all.forEach { r ->
            val on = r == selected
            val c = routineColor(r)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (on) c.copy(alpha = 0.9f) else c.copy(alpha = 0.12f))
                    .border(1.dp, c.copy(alpha = if (on) 1f else 0.45f), RoundedCornerShape(16.dp))
                    .clickable { haptics.tick(); onPick(r) }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
            ) {
                GlassOrEmoji(io.github.dathaze20.familyhq.data.Routines.emoji(r), 26.dp)
                FitText(
                    when (r) {
                        io.github.dathaze20.familyhq.data.Routines.READY -> "Ready"
                        else -> io.github.dathaze20.familyhq.data.Routines.shortLabel(r)
                    },
                    MaterialTheme.typography.labelMedium,
                    color = if (on) HQ.Ground else HQ.TextPrimary,
                    minScale = 0.5f,
                )
            }
        }
    }
}


/** A grid of characters to be. Tap one and it's your circle. */
@Composable
fun EmojiAvatarPicker(color: Color, current: String?, haptics: Haptics, onPick: (String) -> Unit) {
    val rows = AvatarEmojis.chunked(6)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { e ->
                    val on = current == EMOJI_PREFIX + e
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(if (on) color.copy(alpha = 0.45f) else HQ.SurfaceRaised)
                            .border(if (on) 2.dp else 0.dp, color, CircleShape)
                            .clickable { haptics.tap(); onPick(EMOJI_PREFIX + e) },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 24.sp) }
                }
            }
        }
    }
}


/**
 * A glass ball with the weather happening inside: rain falls, snow drifts, the sun glows and
 * turns, clouds float by, lightning flashes in a storm. Day is blue, night is deep violet.
 */
@Composable
fun WeatherBall(weather: Weather?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val sky = weather?.sky ?: io.github.dathaze20.familyhq.data.WeatherRules.Sky.PARTLY
    val day = weather?.isDay ?: true
    val t by rememberInfiniteTransition(label = "ball").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "ballT",
    )
    val drops = remember { val r = Random(3); List(14) { r.nextFloat() to r.nextFloat() } }
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        val rad = this.size.minDimension / 2
        val c = center
        val clip = androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, rad)) }
        // The sky inside the glass.
        drawCircle(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                if (!day) listOf(Color(0xFF1B1550), Color(0xFF3B2A86))
                else when (sky) {
                    io.github.dathaze20.familyhq.data.WeatherRules.Sky.SUN -> listOf(Color(0xFF3FB6FF), Color(0xFF9BE3FF))
                    io.github.dathaze20.familyhq.data.WeatherRules.Sky.STORM -> listOf(Color(0xFF2A2F55), Color(0xFF5A5F88))
                    io.github.dathaze20.familyhq.data.WeatherRules.Sky.SNOW -> listOf(Color(0xFF8FB4E8), Color(0xFFE2F0FF))
                    else -> listOf(Color(0xFF5B86C9), Color(0xFFB8D3F0))
                },
            ),
            rad, c,
        )
        clipPath(clip) {
            val showSun = sky == io.github.dathaze20.familyhq.data.WeatherRules.Sky.SUN || sky == io.github.dathaze20.familyhq.data.WeatherRules.Sky.PARTLY
            if (showSun) {
                val sc = Offset(c.x - rad * 0.25f, c.y - rad * 0.2f)
                if (day) {
                    drawCircle(Brush.radialGradient(listOf(HQ.Gold.copy(alpha = 0.6f), Color.Transparent), sc, rad * (0.75f + 0.08f * kotlin.math.sin(t * 6.283f))), rad, sc)
                    drawCircle(Color(0xFFFFE066), rad * 0.32f, sc)
                } else {
                    drawCircle(Color(0xFFF4F1D0), rad * 0.28f, sc)
                    drawCircle(Color(0xFF2B2070), rad * 0.24f, Offset(sc.x + rad * 0.12f, sc.y - rad * 0.06f))
                }
            }
            val cloudy = sky != io.github.dathaze20.familyhq.data.WeatherRules.Sky.SUN
            if (cloudy) {
                val drift = (t * 2f - 1f) * rad * 0.15f
                val cy = c.y + rad * 0.05f
                val cloud = if (sky == io.github.dathaze20.familyhq.data.WeatherRules.Sky.STORM) Color(0xFF8C90AE) else Color.White.copy(alpha = 0.95f)
                drawCircle(cloud, rad * 0.30f, Offset(c.x - rad * 0.22f + drift, cy))
                drawCircle(cloud, rad * 0.38f, Offset(c.x + rad * 0.08f + drift, cy - rad * 0.12f))
                drawCircle(cloud, rad * 0.28f, Offset(c.x + rad * 0.38f + drift, cy + rad * 0.02f))
                drawRect(cloud, Offset(c.x - rad * 0.22f + drift, cy), androidx.compose.ui.geometry.Size(rad * 0.62f, rad * 0.30f))
            }
            when (sky) {
                io.github.dathaze20.familyhq.data.WeatherRules.Sky.RAIN, io.github.dathaze20.familyhq.data.WeatherRules.Sky.STORM -> drops.forEach { (x, y) ->
                    val yy = ((y + t) % 1f)
                    val p = Offset(c.x - rad + x * rad * 2, c.y + rad * 0.2f + yy * rad * 0.9f)
                    drawLine(Color(0xFF7FD8FF), p, Offset(p.x - rad * 0.04f, p.y + rad * 0.14f), strokeWidth = rad * 0.06f)
                }
                io.github.dathaze20.familyhq.data.WeatherRules.Sky.SNOW -> drops.forEach { (x, y) ->
                    val yy = ((y + t * 0.5f) % 1f)
                    val sway = kotlin.math.sin((t + x) * 6.283f) * rad * 0.06f
                    drawCircle(Color.White, rad * 0.06f, Offset(c.x - rad + x * rad * 2 + sway, c.y - rad + yy * rad * 2))
                }
                io.github.dathaze20.familyhq.data.WeatherRules.Sky.FOG -> repeat(3) { i ->
                    drawRect(Color.White.copy(alpha = 0.35f), Offset(c.x - rad + ((t + i * 0.3f) % 1f) * rad * 0.4f - rad * 0.2f, c.y - rad * 0.2f + i * rad * 0.3f), androidx.compose.ui.geometry.Size(rad * 1.8f, rad * 0.12f))
                }
                else -> {}
            }
            if (sky == io.github.dathaze20.familyhq.data.WeatherRules.Sky.STORM && t in 0.05f..0.12f) drawCircle(Color.White.copy(alpha = 0.6f), rad, c)
        }
        // The glass: a rim and a shiny highlight.
        drawCircle(Color.White.copy(alpha = 0.55f), rad - 1f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = rad * 0.07f))
        drawOval(Color.White.copy(alpha = 0.45f), Offset(c.x - rad * 0.55f, c.y - rad * 0.78f), androidx.compose.ui.geometry.Size(rad * 0.7f, rad * 0.32f))
    }
}

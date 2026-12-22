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
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = 4.dp))
        trailing()
    }
}

/** A square-ish launcher tile: big emoji, a label, and an optional status line. */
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
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.5f), label = "tile")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .background(if (glow) accent.copy(alpha = 0.18f) else HQ.Surface)
            .border(1.dp, accent.copy(alpha = if (glow) 0.9f else 0.35f), RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = null) { haptics.tap(); onClick() }
            .padding(6.dp),
    ) {
        Text(emoji, fontSize = 30.sp)
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (status != null) {
            Text(status, color = accent, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

/** "🎄 Christmas is tomorrow". Shows by itself in the days before a holiday. */
@Composable
fun HolidayBanner(today: LocalDate, modifier: Modifier = Modifier) {
    val banner = remember(today) { Seasons.look(today).banner } ?: return
    Text(
        banner,
        style = MaterialTheme.typography.labelLarge,
        color = HQ.Gold,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(HQ.Gold.copy(alpha = 0.12f))
            .border(1.dp, HQ.Gold.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

/** The top-right weather: a picture and a word, no numbers. */
@Composable
fun WeatherChip(weather: Weather?, haptics: Haptics, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(HQ.SurfaceRaised)
            .clickable { haptics.tap(); onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(weather?.emoji ?: "🌤️", fontSize = 22.sp)
        Spacer(Modifier.width(6.dp))
        Column {
            Text(weather?.feel ?: "Weather", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            if (weather != null) {
                Text(weather.outfit.joinToString("") { it.first }, fontSize = 13.sp)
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

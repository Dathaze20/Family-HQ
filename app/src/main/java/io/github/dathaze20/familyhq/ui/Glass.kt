package io.github.dathaze20.familyhq.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.R
import java.time.LocalTime

/**
 * The 3D glass pictures that replace emoji. Anything without a glass picture yet keeps its emoji,
 * so new art can be dropped in one line at a time.
 */
object GlassArt {
    private val byEmoji = mapOf(
        "🗓" to R.drawable.glass_calendar,
        "📅" to R.drawable.glass_calendar,
        "📆" to R.drawable.glass_calendar,
        "🧊" to R.drawable.glass_fridge,
        "❄" to R.drawable.glass_freezer,
        "🥫" to R.drawable.glass_pantry,
        "🛒" to R.drawable.glass_list,
        "📝" to R.drawable.glass_list,
        "📋" to R.drawable.glass_list,
        "🪥" to R.drawable.glass_toothbrush,
        "🦷" to R.drawable.glass_toothbrush,
        "🛏" to R.drawable.glass_bed,
        "🧼" to R.drawable.glass_soap,
        "🫧" to R.drawable.glass_soap,
        "🥣" to R.drawable.glass_breakfast,
        "👕" to R.drawable.glass_shirt,
        "👖" to R.drawable.glass_pants,
        "👟" to R.drawable.glass_shoes,
        "🌅" to R.drawable.glass_morning,
        "🌄" to R.drawable.glass_morning,
        "🎒" to R.drawable.glass_backpack,
        "🧹" to R.drawable.glass_jobs,
        "🎮" to R.drawable.glass_fun,
        "🕹" to R.drawable.glass_fun,
        "🚀" to R.drawable.glass_rocket,
        "🍲" to R.drawable.glass_kitchen,
        "🎨" to R.drawable.glass_draw,
        "✏" to R.drawable.glass_draw,
        "🖍" to R.drawable.glass_draw,
        "🎯" to R.drawable.glass_goal,
        "🏆" to R.drawable.glass_goal,
        "🎁" to R.drawable.glass_rewards,
        "🌤" to R.drawable.glass_weather,
        "⛅" to R.drawable.glass_weather,
        "✅" to R.drawable.glass_missions,
        "☑" to R.drawable.glass_missions,
        "🕐" to R.drawable.glass_history,
        "⏰" to R.drawable.glass_history,
        "📜" to R.drawable.glass_history,
    )

    /** The glass picture for an emoji, or null. Ignores the invisible "show as color" marker. */
    fun of(emoji: String): Int? = byEmoji[emoji.trim().replace("\uFE0F", "")]
}

/** Shows the glass picture when there is one, otherwise the emoji, at the same size. */
@Composable
fun GlassOrEmoji(emoji: String, size: Dp, modifier: Modifier = Modifier) {
    val id = GlassArt.of(emoji)
    if (id != null) {
        Image(painterResource(id), contentDescription = null, modifier = modifier.size(size))
    } else {
        Text(emoji, fontSize = (size.value * 0.8f).sp, lineHeight = (size.value * 0.9f).sp, modifier = modifier)
    }
}

enum class NovaMood { WAVE, CHEER, THINK, SLEEP }

/** Nova sleeps at night and waves hello the rest of the day. */
fun novaGreeting(hour: Int = LocalTime.now().hour): NovaMood = if (hour >= 20 || hour < 6) NovaMood.SLEEP else NovaMood.WAVE

/**
 * Nova, the family's glass robot buddy. Floats gently, changes pose with a soft fade, and does
 * whatever [onTap] says (usually reads something out loud). A friend, not a pet: no points, no feeding.
 */
@Composable
fun Nova(mood: NovaMood, size: Dp, modifier: Modifier = Modifier, onTap: (() -> Unit)? = null) {
    val bob by rememberInfiniteTransition(label = "nova").animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (mood == NovaMood.SLEEP) 2600 else 1500), RepeatMode.Reverse), label = "novaBob",
    )
    val lift = size.value * 0.06f
    Box(
        modifier
            .size(size)
            .graphicsLayer { translationY = -bob * lift * density }
            .then(
                if (onTap != null) {
                    Modifier.clickable(remember { MutableInteractionSource() }, indication = null) { onTap() }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(mood, label = "novaMood") { m ->
            Image(
                painterResource(
                    when (m) {
                        NovaMood.WAVE -> R.drawable.nova_wave
                        NovaMood.CHEER -> R.drawable.nova_cheer
                        NovaMood.THINK -> R.drawable.nova_think
                        NovaMood.SLEEP -> R.drawable.nova_sleep
                    },
                ),
                contentDescription = "Nova the robot",
                modifier = Modifier.size(size),
            )
        }
    }
}

/** Nova plus a white speech bubble. */
@Composable
fun NovaSays(mood: NovaMood, text: String, size: Dp, modifier: Modifier = Modifier, onTap: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Nova(mood, size, onTap = onTap)
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            FitText(text, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF1A1640), maxLines = 2)
        }
    }
}

/** The soft light pad a floating thing hovers over. */
@Composable
fun HoverPad(color: Color, width: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(width)
            .height(10.dp)
            .background(Brush.radialGradient(listOf(color.copy(alpha = 0.75f), Color.Transparent))),
    )
}


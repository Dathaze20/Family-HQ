package io.github.dathaze20.familyhq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Family
import io.github.dathaze20.familyhq.data.Weather
import io.github.dathaze20.familyhq.data.WeatherRules

/** The big weather picture and what to wear. Numbers stay small; clothes are the point. */
@Composable
fun WeatherScreen(vm: AppViewModel, weather: Weather?, family: Family?, back: Screen, haptics: Haptics, speaker: Speaker) {
    BackHandler { vm.go(back) }
    val pulse by rememberInfiniteTransition(label = "sky").animateFloat(
        0.94f, 1.06f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse",
    )
    // The color says how it feels: icy blue when cold, gold when warm, orange when hot.
    val skyColor = when (weather?.feel) {
        "Freezing" -> Color(0xFF7DD3FC)
        "Cold" -> HQ.Cyan
        "Cool" -> HQ.Violet
        "Warm" -> HQ.Gold
        "Hot" -> HQ.Orange
        else -> HQ.Violet
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
        RoomHeader("Weather", haptics, { vm.go(back) }) {
            if (weather != null) {
                IconButton(onClick = { haptics.tick(); speaker.say(weather.spoken()) }, modifier = Modifier.clip(CircleShape).background(HQ.SurfaceRaised)) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read it to me", tint = HQ.Cyan)
                }
            }
        }
        if (weather == null) {
            Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (family?.latitude == null) {
                    // Set it right here: no hunting through menus.
                    var place by remember { mutableStateOf("") }
                    Text("🌤️", fontSize = 64.sp)
                    FitText("Where do you live?", MaterialTheme.typography.headlineSmall)
                    FitText("Type your town or ZIP code once. Parents can change it later in Family.", MaterialTheme.typography.bodyMedium, color = HQ.TextSecondary, textAlign = TextAlign.Center, maxLines = 2)
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = place, onValueChange = { place = it.take(40) }, label = { Text("Town or ZIP code") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { if (place.isNotBlank()) { haptics.tap(); vm.setPlace(place) } }),
                    )
                    Spacer(Modifier.height(12.dp))
                    GlowButton("Set my weather", HQ.sweep(HQ.Cyan), haptics, enabled = place.isNotBlank()) { vm.setPlace(place) }
                } else {
                    Text("Getting the weather…", color = HQ.TextSecondary)
                }
            }
            return@Column
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(Brush.verticalGradient(listOf(skyColor.copy(alpha = 0.35f), skyColor.copy(alpha = 0.08f), HQ.Surface)))
                .border(1.dp, skyColor.copy(alpha = 0.5f), RoundedCornerShape(32.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Text(weather.emoji, fontSize = 96.sp, lineHeight = 104.sp, modifier = Modifier.scale(pulse))
            Text(weather.feel, style = MaterialTheme.typography.displaySmall, color = skyColor)
            weather.laterFeel?.let { FitText("Gets ${it.lowercase()} later 🥶", MaterialTheme.typography.titleMedium, color = HQ.TextPrimary) }
            Text(
                "${weather.nowF.toInt()}° now · high ${weather.highF.toInt()}° · low ${weather.lowF.toInt()}°" +
                    if (weather.rainChance > 0) " · ${weather.rainChance}% rain" else "",
                color = HQ.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
            family?.place?.let { Text(it, color = HQ.TextSecondary, style = MaterialTheme.typography.labelSmall) }
        }
        Spacer(Modifier.height(12.dp))
        Text("WEAR THIS", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            weather.outfit.forEach { (emoji, name) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(HQ.Surface)
                        .border(1.dp, skyColor.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                        .padding(vertical = 14.dp, horizontal = 6.dp),
                ) {
                    Text(emoji, fontSize = 36.sp)
                    FitText(name, MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

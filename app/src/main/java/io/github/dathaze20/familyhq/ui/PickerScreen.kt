package io.github.dathaze20.familyhq.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.Pin
import io.github.dathaze20.familyhq.data.Role
import java.time.LocalDate
import java.time.LocalTime
import io.github.dathaze20.familyhq.data.Weather
import io.github.dathaze20.familyhq.update.UpdateState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding

/** "Who's here?" Big circles like a TV profile screen. Kids tap straight in; parents need a PIN. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PickerScreen(
    vm: AppViewModel,
    members: List<Member>,
    familyName: String,
    today: String,
    weather: Weather?,
    update: UpdateState,
    haptics: Haptics,
) {
    var pinFor by remember { mutableStateOf<Member?>(null) }
    val ordered = members.sortedWith(compareBy({ it.role != Role.KID }, { it.order }, { it.name }))

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Weather on the left, the app's own update button on the right.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            WeatherChip(weather, haptics) { vm.go(Screen.Weather(Screen.Picker)) }
            Spacer(Modifier.weight(1f))
            UpdateButton(update, vm, haptics)
        }
        Spacer(Modifier.height(12.dp))
        HolidayBanner(LocalDate.parse(today))
        Spacer(Modifier.height(12.dp))
        Text(familyName.uppercase(), style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
        Spacer(Modifier.height(6.dp))
        Text(greeting() + ". Who's here?", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            ordered.forEach { m ->
                ProfileCircle(m, haptics) {
                    if (m.role == Role.KID) {
                        vm.go(Screen.KidHome(m.id))
                    } else if (m.pinHash == null) {
                        vm.go(Screen.Parent(m.id))
                    } else {
                        pinFor = m
                    }
                }
            }
        }
        if (members.none { it.role == Role.KID }) {
            Spacer(Modifier.height(36.dp))
            Text(
                "Tap your circle, then open Menu → Family to add the kids.",
                color = HQ.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.weight(1f))
        // Family rooms anyone can open without picking a profile.
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(92.dp)) {
            Tile("📅", "Calendar", null, HQ.Violet, haptics, Modifier.weight(1f).fillMaxHeight()) { vm.go(Screen.Calendar(Screen.Picker, parent = false)) }
            Tile("🧊", "Kitchen", null, HQ.Orange, haptics, Modifier.weight(1f).fillMaxHeight()) { vm.go(Screen.Kitchen(Screen.Picker, parent = false)) }
            Tile("🎨", "Draw", null, HQ.Pink, haptics, Modifier.weight(1f).fillMaxHeight()) { vm.go(Screen.Draw(Screen.Picker, parent = false)) }
        }
        Spacer(Modifier.height(8.dp))
    }

    pinFor?.let { m ->
        PinPadDialog(
            title = "${m.name}'s PIN",
            accent = HQ.profileColor(m.colorIndex),
            haptics = haptics,
            onDismiss = { pinFor = null },
        ) { pin ->
            val ok = Pin.matches(m.id, pin, m.pinHash)
            if (ok) {
                haptics.success()
                pinFor = null
                vm.go(Screen.Parent(m.id))
            }
            ok
        }
    }
}

@Composable
private fun ProfileCircle(m: Member, haptics: Haptics, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.45f), label = "circle")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(112.dp)
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) {
                haptics.tap()
                onClick()
            },
    ) {
        Avatar(m.name, m.avatar, HQ.profileColor(m.colorIndex), size = 104.dp)
        Spacer(Modifier.height(10.dp))
        Text(m.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (m.role == Role.PARENT) {
            Text("Parent", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
        }
    }
}

fun greeting(): String = when (LocalTime.now().hour) {
    in 4..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

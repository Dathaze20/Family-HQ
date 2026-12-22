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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp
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
    // A parent with no PIN must make one before the parent area opens, so kids can't wander in.
    var newPinFor by remember { mutableStateOf<Member?>(null) }
    var newPinFirst by remember { mutableStateOf<String?>(null) }
    val ordered = members.sortedWith(compareBy({ it.role != Role.KID }, { it.order }, { it.name }))

    val pick: (Member) -> Unit = { m ->
        if (m.role == Role.KID) {
            vm.go(Screen.KidHome(m.id))
        } else if (m.pinHash == null) {
            newPinFirst = null
            newPinFor = m
        } else if (vm.pinLockedFor() > 0) {
            haptics.error()
            vm.pinResult(false)
        } else {
            pinFor = m
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp)) {
        val wide = maxWidth > maxHeight
        val short = maxHeight < 600.dp
        val roomsWidth = minOf(150.dp, maxWidth * 0.2f)
        // Circles size themselves: up to 104dp, smaller on narrow or short screens.
        val perRow = if (wide) ordered.size.coerceAtLeast(1) else 2
        val circle = minOf(
            104.dp,
            (maxWidth - 24.dp * perRow) / perRow - 8.dp,
            if (wide) maxHeight * 0.32f else maxHeight * 0.16f,
        ).coerceAtLeast(56.dp)
        val rooms: @Composable (Modifier, Boolean) -> Unit = { m, vertical ->
            val items: List<@Composable (Modifier) -> Unit> = listOf(
                { mm -> Tile("🗓️", "Calendar", null, HQ.Violet, haptics, mm) { vm.go(Screen.Calendar(Screen.Picker, parent = false)) } },
                { mm -> Tile("🧊", "Kitchen", null, HQ.Orange, haptics, mm) { vm.go(Screen.Kitchen(Screen.Picker, parent = false)) } },
                { mm -> Tile("🎨", "Draw", null, HQ.Pink, haptics, mm) { vm.go(Screen.Draw(Screen.Picker, parent = false)) } },
            )
            if (vertical) {
                Column(m, verticalArrangement = Arrangement.spacedBy(10.dp)) { items.forEach { it(Modifier.weight(1f).fillMaxWidth()) } }
            } else {
                Row(m, horizontalArrangement = Arrangement.spacedBy(10.dp)) { items.forEach { it(Modifier.weight(1f).fillMaxHeight()) } }
            }
        }

        Row {
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                // Weather on the left, the app's own update button on the right.
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    WeatherChip(weather, haptics) { vm.go(Screen.Weather(Screen.Picker)) }
                    Spacer(Modifier.weight(1f))
                    UpdateButton(update, vm, haptics)
                }
                if (!short) {
                    Spacer(Modifier.height(10.dp))
                    HolidayBanner(LocalDate.parse(today))
                    Spacer(Modifier.height(10.dp))
                    FitText(familyName.uppercase(), MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                }
                Spacer(Modifier.height(4.dp))
                FitText(greeting() + ". Who's here?", MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, maxLines = 2)
                Spacer(Modifier.weight(0.4f))
                FlowRow(
                    // Big families: the circles scroll instead of pushing the rooms off screen.
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(if (short) 8.dp else 20.dp),
                ) {
                    ordered.forEach { m -> ProfileCircle(m, circle, haptics) { pick(m) } }
                }
                if (members.none { it.role == Role.KID }) {
                    Spacer(Modifier.height(16.dp))
                    FitText("Tap your circle, then Menu → Family to add the kids.", MaterialTheme.typography.bodyMedium, color = HQ.TextSecondary, textAlign = TextAlign.Center, maxLines = 2)
                }
                Spacer(Modifier.weight(0.6f))
                if (!wide) {
                    rooms(Modifier.fillMaxWidth().height(if (short) 70.dp else 92.dp), false)
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (wide) {
                Spacer(Modifier.width(14.dp))
                rooms(Modifier.width(roomsWidth).fillMaxHeight().padding(vertical = 4.dp), true)
            }
        }
    }

    pinFor?.let { m ->
        PinPadDialog(
            title = "${m.name}'s PIN",
            accent = HQ.profileColor(m.colorIndex),
            haptics = haptics,
            onDismiss = { pinFor = null },
        ) { pin ->
            if (vm.pinLockedFor() > 0) {
                pinFor = null
                return@PinPadDialog false
            }
            val ok = Pin.matches(m.id, pin, m.pinHash)
            vm.pinResult(ok)
            if (ok) {
                haptics.success()
                pinFor = null
                vm.go(Screen.Parent(m.id))
            } else if (vm.pinLockedFor() > 0) {
                pinFor = null
            }
            ok
        }
    }
    newPinFor?.let { m ->
        PinPadDialog(
            title = if (newPinFirst == null) "Make your 4-digit parent PIN" else "Type it again",
            accent = HQ.profileColor(m.colorIndex),
            haptics = haptics,
            onDismiss = { newPinFor = null },
        ) { pin ->
            val first = newPinFirst
            when {
                !Pin.isValid(pin) -> false
                first == null -> { newPinFirst = pin; true }
                first == pin -> {
                    vm.setPin(m.id, pin)
                    haptics.success()
                    newPinFor = null
                    vm.go(Screen.Parent(m.id))
                    true
                }
                else -> { newPinFirst = null; false }
            }
        }
    }
}

@Composable
private fun ProfileCircle(m: Member, size: Dp, haptics: Haptics, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.45f), label = "circle")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(size + 12.dp)
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) {
                haptics.tap()
                onClick()
            },
    ) {
        Avatar(m.name, m.avatar, HQ.profileColor(m.colorIndex), size = size, ring = if (size < 80.dp) 3.dp else 4.dp)
        Spacer(Modifier.height(6.dp))
        FitText(m.name, MaterialTheme.typography.titleMedium)
        if (m.role == Role.PARENT) {
            FitText("Parent", MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
        }
    }
}

fun greeting(): String = when (LocalTime.now().hour) {
    in 4..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

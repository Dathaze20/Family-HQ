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
import java.time.LocalTime

/** "Who's here?" Big circles like a TV profile screen. Kids tap straight in; parents need a PIN. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PickerScreen(vm: AppViewModel, members: List<Member>, familyName: String, haptics: Haptics) {
    var pinFor by remember { mutableStateOf<Member?>(null) }
    val ordered = members.sortedWith(compareBy({ it.role != Role.KID }, { it.order }, { it.name }))

    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        Text(familyName.uppercase(), style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
        Spacer(Modifier.height(6.dp))
        Text(greeting() + ". Who's here?", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(40.dp))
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
                "Tap your own circle, then add the kids from the Family tab.",
                color = HQ.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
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
            .width(128.dp)
            .scale(scale)
            .clickable(interactionSource = interaction, indication = null) {
                haptics.tap()
                onClick()
            },
    ) {
        Avatar(m.name, m.avatar, HQ.profileColor(m.colorIndex), size = 120.dp)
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

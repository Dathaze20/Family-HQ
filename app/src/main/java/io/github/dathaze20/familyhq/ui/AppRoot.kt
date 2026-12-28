package io.github.dathaze20.familyhq.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.dathaze20.familyhq.data.Money
import io.github.dathaze20.familyhq.data.Role
import io.github.dathaze20.familyhq.data.Routine
import io.github.dathaze20.familyhq.data.Routines
import kotlinx.coroutines.delay

/** Decides which room the app is in. */
@Composable
fun AppRoot(vm: AppViewModel) {
    val context = LocalContext.current
    val haptics = remember { Haptics(context) }
    val speaker = remember { Speaker(context) }
    val party = remember { Celebrate() }
    val voice = remember { VoiceNote(context) }
    DisposableEffect(Unit) { onDispose { voice.release() } }
    val schoolDay by vm.schoolDay.collectAsState()
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    val uid by vm.uid.collectAsState()
    val familyId by vm.familyId.collectAsState()
    val family by vm.family.collectAsState()
    val members by vm.members.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val pending by vm.pending.collectAsState()
    val ledger by vm.ledger.collectAsState()
    val rewards by vm.rewards.collectAsState()
    val todayCompletions by vm.todayCompletions.collectAsState()
    val today by vm.today.collectAsState()
    val screen by vm.screen.collectAsState()
    val busy by vm.busy.collectAsState()
    val message by vm.message.collectAsState()
    val update by vm.update.collectAsState()
    val weather by vm.weather.collectAsState()
    val events by vm.events.collectAsState()
    val kitchen by vm.kitchen.collectAsState()
    val grocery by vm.grocery.collectAsState()
    val strokes by vm.strokes.collectAsState()
    val drawings by vm.drawings.collectAsState()

    // Walkie messages from the other phone play by themselves (with the radio beep) while the
    // app is open, on any screen.
    val radio by vm.radio.collectAsState()
    val radioPrefs = remember { widgetContext0(vm) }
    androidx.compose.runtime.LaunchedEffect(radio) {
        val last = radioPrefs.getLong("played", -1L)
        val incoming = radio.filter { it.device != vm.deviceId }
        val newest = incoming.maxOfOrNull { it.at } ?: return@LaunchedEffect
        if (last < 0) { radioPrefs.edit().putLong("played", newest).apply(); return@LaunchedEffect }
        val fresh = incoming.filter { it.at > last }.sortedBy { it.at }
        if (fresh.isEmpty()) return@LaunchedEffect
        radioPrefs.edit().putLong("played", newest).apply()
        if (!io.github.dathaze20.familyhq.JobAlerts.appVisible || voice == null) return@LaunchedEffect
        val msg = fresh.last()
        radioBeep()
        kotlinx.coroutines.delay(350)
        party.small("🎙 " + msg.name)
        voice.play(msg.clip)
    }

    // Keep the home screen widget current: the next family event and the family goal.
    val widgetContext = androidx.compose.ui.platform.LocalContext.current
    val (widgetGoal, widgetProgress) = rememberTeamGoal(vm)
    androidx.compose.runtime.LaunchedEffect(events, today, widgetGoal, widgetProgress?.done) {
        val day = runCatching { java.time.LocalDate.parse(today) }.getOrNull() ?: return@LaunchedEffect
        val next = io.github.dathaze20.familyhq.data.Calendar.upcoming(
            io.github.dathaze20.familyhq.data.Calendar.withoutDuplicates(io.github.dathaze20.familyhq.data.Calendar.merged(events, day)), day, 1,
        ).firstOrNull()
        val line1 = next?.let { it.emoji + " " + it.title + " · " + io.github.dathaze20.familyhq.data.Calendar.whenLabel(it.date, day) } ?: "Nothing coming up. Have a great day!"
        val line2 = if (widgetGoal != null && widgetProgress != null) {
            widgetGoal.emoji + " " + widgetGoal.title + ": " + widgetProgress.done.coerceAtMost(widgetProgress.target) + "/" + widgetProgress.target
        } else ""
        FamilyWidget.push(widgetContext, line1, line2)
    }

    CompositionLocalProvider(LocalCelebrate provides party, LocalVoice provides voice) {
    Box(
        Modifier
            .fillMaxSize()
            .background(HQ.Sky)
            .background(
                Brush.radialGradient(
                    listOf(HQ.Violet.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(0f, 0f),
                    radius = 1400f,
                ),
            )
            .background(
                Brush.radialGradient(
                    listOf(HQ.Cyan.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(1400f, 2200f),
                    radius = 1300f,
                ),
            ),
    ) {
        SeasonBackdrop(java.time.LocalDate.parse(today))
        when {
            !vm.firebaseReady -> FirebaseMissingScreen()
            uid == null -> SignInScreen(vm, haptics, busy)
            familyId == null -> LoadingScreen()
            familyId == "" -> FamilySetupScreen(vm, haptics, busy)
            else -> when (val s = screen) {
                Screen.Picker -> PickerScreen(vm, members, family?.name ?: "", today, weather, update, haptics)

                is Screen.KidHome -> members.firstOrNull { it.id == s.kidId && it.role == Role.KID }
                    ?.let { KidHomeScreen(vm, it, tasks, today, todayCompletions, pending, ledger, rewards, weather, events, schoolDay, haptics, speaker) }
                    ?: GoBack(vm)

                is Screen.Mission -> members.firstOrNull { it.id == s.kidId && it.role == Role.KID }
                    ?.let { MissionScreen(vm, it, s.routine, tasks, today, todayCompletions, weather, schoolDay, haptics, speaker) }
                    ?: GoBack(vm)

                is Screen.Goals -> members.firstOrNull { it.id == s.kidId && it.role == Role.KID }
                    ?.let { kid ->
                        val mine = Routine.tasksFor(kid.id, tasks, Routines.MORNING, schoolDay)
                        val done = Routine.doneTaskIds(kid.id, today, todayCompletions)
                        val remaining = Routine.paidRemaining(kid.id, tasks, done, schoolDay)
                        GoalBoardScreen(
                            vm = vm,
                            kid = kid,
                            rewards = rewards,
                            balanceCents = Money.balance(ledger, kid.id),
                            pendingCents = Routine.pendingCents(kid.id, pending),
                            remainingToday = remaining,
                            dailyCents = mine.sumOf { it.cents },
                            haptics = haptics,
                            speaker = speaker,
                        )
                    }
                    ?: GoBack(vm)

                is Screen.Parent -> members.firstOrNull { it.id == s.memberId && it.role == Role.PARENT }
                    ?.let { ParentScreen(vm, it, family, members, tasks, pending, ledger, rewards, update, haptics) }
                    ?: GoBack(vm)

                is Screen.Calendar -> CalendarScreen(vm, events, today, s.back, s.parent, haptics)
                is Screen.Weather -> WeatherScreen(vm, weather, family, s.back, haptics, speaker)
                is Screen.Walkie -> WalkieScreen(vm, members, s.back, haptics)
                is Screen.Kitchen -> KitchenScreen(vm, kitchen, grocery, s.back, s.parent, haptics)
                is Screen.Draw -> {
                    // Whoever opened the board is the artist: the kid or parent whose screen it came from.
                    val artistId = when (val b = s.back) {
                        is Screen.KidHome -> b.kidId
                        is Screen.Parent -> b.memberId
                        else -> null
                    }
                    DrawScreen(vm, strokes, drawings, members.firstOrNull { it.id == artistId }, s.back, s.parent, haptics)
                }
            }
        }

        CelebrationLayer(party)

        // Kids' screens stay clean; the update banner shows on the profile picker and parent area.
        if (uid != null && (screen is Screen.Picker || screen is Screen.Parent)) {
            UpdateBanner(
                state = update,
                vm = vm,
                haptics = haptics,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp),
            )
        }

        message?.let { text ->
            LaunchedEffect(text) {
                delay(4000)
                vm.clearMessage()
            }
            Snackbar(
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
                action = { TextButton(onClick = { vm.clearMessage() }) { Text("OK") } },
            ) { Text(text) }
        }
    }
    }
}

/** A profile vanished (deleted on the other phone): fall back to the picker. */
@Composable
private fun GoBack(vm: AppViewModel) {
    LaunchedEffect(Unit) { vm.go(Screen.Picker) }
    LoadingScreen()
}


private fun widgetContext0(vm: AppViewModel) =
    vm.getApplication<android.app.Application>().getSharedPreferences("family_hq_radio", android.content.Context.MODE_PRIVATE)

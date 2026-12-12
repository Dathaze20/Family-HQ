package io.github.dathaze20.familyhq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Completion
import io.github.dathaze20.familyhq.data.LedgerEntry
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.Money
import io.github.dathaze20.familyhq.data.Reward
import io.github.dathaze20.familyhq.data.Routine
import io.github.dathaze20.familyhq.data.Routines
import io.github.dathaze20.familyhq.data.Task

@Composable
fun KidHomeScreen(
    vm: AppViewModel,
    kid: Member,
    tasks: List<Task>,
    today: String,
    todayCompletions: List<Completion>,
    pending: List<Completion>,
    ledger: List<LedgerEntry>,
    rewards: List<Reward>,
    haptics: Haptics,
) {
    BackHandler { vm.go(Screen.Picker) }
    val color = HQ.profileColor(kid.colorIndex)
    val mine = Routine.tasksFor(kid.id, tasks, Routines.MORNING)
    val done = Routine.doneTaskIds(kid.id, today, todayCompletions)
    val doneCount = mine.count { it.id in done }
    val progress by animateFloatAsState(
        if (mine.isEmpty()) 0f else doneCount.toFloat() / mine.size,
        tween(600),
        label = "progress",
    )
    val balance = Money.balance(ledger, kid.id)
    val waiting = Routine.pendingCents(kid.id, pending)

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { haptics.tick(); vm.go(Screen.Picker) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Switch profile")
            }
            Spacer(Modifier.width(6.dp))
            Avatar(kid.name, kid.avatar, color, size = 56.dp, ring = 3.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(greeting() + ",", color = HQ.TextSecondary)
                Text(kid.name, style = MaterialTheme.typography.headlineSmall)
            }
        }

        // The wallet: real dollars, plus what is waiting for a parent's OK.
        Panel(accent = HQ.Green) {
            Text("MY MONEY", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
            Text(Money.format(balance), style = MaterialTheme.typography.displaySmall, color = HQ.Green)
            if (waiting > 0) {
                Text(
                    "+ ${Money.format(waiting)} waiting for Mom or Dad to check",
                    color = HQ.Gold,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        GoalCard(
            goal = rewards.firstOrNull { it.id == kid.goalRewardId },
            balanceCents = balance,
            color = color,
            haptics = haptics,
        ) { vm.go(Screen.Goals(kid.id)) }

        // Morning mission card with a progress ring.
        Panel(accent = color) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                    CircularProgressIndicator(
                        progress = { 1f },
                        color = HQ.Outline,
                        strokeWidth = 9.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                    CircularProgressIndicator(
                        progress = { progress },
                        color = color,
                        strokeWidth = 9.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Text("$doneCount/${mine.size}", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text("Morning Mission", style = MaterialTheme.typography.titleLarge)
                    Text(
                        when {
                            mine.isEmpty() -> "No steps yet. Ask a parent to set them up."
                            doneCount == mine.size -> "All done. Great start to the day."
                            doneCount == 0 -> "${mine.size} steps to get ready."
                            else -> "${mine.size - doneCount} steps left."
                        },
                        color = HQ.TextSecondary,
                    )
                }
            }
            if (mine.isNotEmpty() && doneCount < mine.size) {
                Spacer(Modifier.height(16.dp))
                GlowButton(
                    text = if (doneCount == 0) "Start" else "Keep going",
                    brush = HQ.sweep(color),
                    haptics = haptics,
                ) { vm.go(Screen.Mission(kid.id)) }
            }
        }
    }
}

/** One step at a time. Big picture, real words, a read-aloud button and one huge Done. */
@Composable
fun MissionScreen(
    vm: AppViewModel,
    kid: Member,
    tasks: List<Task>,
    today: String,
    todayCompletions: List<Completion>,
    haptics: Haptics,
    speaker: Speaker,
) {
    BackHandler { vm.go(Screen.KidHome(kid.id)) }
    val color = HQ.profileColor(kid.colorIndex)
    val mine = Routine.tasksFor(kid.id, tasks, Routines.MORNING)
    val done = Routine.doneTaskIds(kid.id, today, todayCompletions)
    val current = Routine.nextTask(mine, done)
    val step = mine.indexOfFirst { it.id == current?.id }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { haptics.tick(); vm.go(Screen.KidHome(kid.id)) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(8.dp))
            Text("Morning Mission", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Avatar(kid.name, kid.avatar, color, size = 40.dp, ring = 2.dp)
        }
        Spacer(Modifier.height(14.dp))

        // Step dots: done ones glow, the current one is wide.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            mine.forEachIndexed { i, t ->
                val isDone = t.id in done
                Box(
                    Modifier
                        .height(8.dp)
                        .weight(if (i == step) 2f else 1f)
                        .clip(CircleShape)
                        .background(
                            when {
                                isDone -> color
                                i == step -> color.copy(alpha = 0.55f)
                                else -> HQ.Outline
                            },
                        ),
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it } + fadeOut())
                },
                label = "card",
            ) { task ->
                if (task == null) {
                    MissionComplete(color)
                } else {
                    TaskCard(task, color, step + 1, mine.size, speaker, haptics)
                }
            }
        }

        if (current != null) {
            GlowButton(
                text = "Done!",
                brush = HQ.sweep(color),
                haptics = haptics,
                height = 76.dp,
            ) {
                haptics.success()
                vm.markDone(kid.id, current)
            }
        } else {
            GlowButton("Back to my home", HQ.sweep(color), haptics) { vm.go(Screen.KidHome(kid.id)) }
        }
    }
}

@Composable
private fun TaskCard(task: Task, color: Color, number: Int, total: Int, speaker: Speaker, haptics: Haptics) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(HQ.Surface)
            .padding(28.dp),
    ) {
        Text("STEP $number OF $total", style = MaterialTheme.typography.labelSmall, color = color)
        Spacer(Modifier.height(16.dp))
        Text(task.emoji, fontSize = 96.sp)
        Spacer(Modifier.height(16.dp))
        Text(task.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        if (task.detail.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(task.detail, color = HQ.TextSecondary, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Earns ${Money.format(task.cents)}", color = HQ.Green, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(16.dp))
            IconButton(
                onClick = {
                    haptics.tick()
                    speaker.say(task.title + ". " + task.detail)
                },
                modifier = Modifier.clip(CircleShape).background(HQ.SurfaceRaised),
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read it to me", tint = color)
            }
        }
    }
}

@Composable
private fun MissionComplete(color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🏆", fontSize = 112.sp)
        Spacer(Modifier.height(12.dp))
        Text("Mission complete!", style = MaterialTheme.typography.headlineMedium, color = color)
        Spacer(Modifier.height(8.dp))
        Text(
            "Mom or Dad will check it and your money goes in your wallet.",
            color = HQ.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

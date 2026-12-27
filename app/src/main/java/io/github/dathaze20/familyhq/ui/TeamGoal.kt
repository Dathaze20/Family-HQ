package io.github.dathaze20.familyhq.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Cheer
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.TeamGoal
import io.github.dathaze20.familyhq.data.Teamwork

/**
 * The family goal bar: one shared target everyone fills, kids and parents alike. Tap it to see
 * who helped and send them a high-five. Glows gold once it's reached.
 */
@Composable
fun TeamGoalBar(
    goal: TeamGoal?,
    progress: Teamwork.Progress?,
    haptics: Haptics,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onOpen: () -> Unit,
) {
    if (goal == null || progress == null) return
    val glow by rememberInfiniteTransition(label = "goal").animateFloat(
        0.45f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "goalGlow",
    )
    val c = if (progress.reached) HQ.Gold else HQ.Pink
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.copy(alpha = 0.13f))
            .border(if (progress.reached) 2.dp else 1.dp, c.copy(alpha = if (progress.reached) glow else 0.55f), RoundedCornerShape(18.dp))
            .clickable { haptics.tap(); onOpen() }
            .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 10.dp),
    ) {
        Text(goal.emoji, fontSize = if (compact) 22.sp else 28.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            FitText(
                if (progress.reached) "Family goal reached: ${goal.title}! 🎉" else "Family goal: ${goal.title}",
                if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                color = if (progress.reached) HQ.Gold else HQ.TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            ProgressBar(progress.fraction, c, Modifier.fillMaxWidth().height(if (compact) 7.dp else 9.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text("${progress.done.coerceAtMost(progress.target)}/${progress.target}", fontWeight = FontWeight.Black, color = c)
    }
}

/**
 * Goal details: how close, who helped (parents too), and a high-five button for each person.
 * [me] is whoever is looking (a kid or a parent); parents can also log a house job or set a goal.
 */
@Composable
fun TeamGoalDialog(
    vm: AppViewModel,
    goal: TeamGoal?,
    progress: Teamwork.Progress?,
    members: List<Member>,
    me: Member?,
    haptics: Haptics,
    onDismiss: () -> Unit,
) {
    val party = LocalCelebrate.current
    var setting by remember { mutableStateOf(goal == null && me?.role == io.github.dathaze20.familyhq.data.Role.PARENT) }
    var logging by remember { mutableStateOf(false) }
    if (setting) {
        GoalSetupDialog(goal, haptics, onDismiss = { setting = false; if (goal == null) onDismiss() }) {
            vm.setGoal(it)
            haptics.success()
            setting = false
        }
        return
    }
    if (logging && me != null) {
        AlertDialog(
            onDismissRequest = { logging = false },
            title = { Text("What did you do?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Teamwork.parentJobs.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (emoji, title) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(HQ.SurfaceRaised)
                                        .clickable {
                                            vm.addTeamwork(me.id, title, emoji)
                                            haptics.success()
                                            party.small("+1 $emoji")
                                            logging = false
                                        }
                                        .padding(10.dp),
                                ) {
                                    Text(emoji, fontSize = 22.sp)
                                    Spacer(Modifier.width(6.dp))
                                    FitText(title, MaterialTheme.typography.labelLarge, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { logging = false }) { Text("Cancel") } },
        )
        return
    }
    if (goal == null || progress == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("No family goal yet") },
            text = { Text("Ask Mom or Dad to set one!") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        )
        return
    }
    val isParent = me?.role == io.github.dathaze20.familyhq.data.Role.PARENT
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(goal.emoji, fontSize = 52.sp)
                FitText(goal.title, MaterialTheme.typography.headlineSmall)
                FitText(
                    if (progress.reached) "You did it, together! 🎉" else "${progress.left} more jobs to go, all together",
                    MaterialTheme.typography.bodyMedium,
                    color = if (progress.reached) HQ.Gold else HQ.TextSecondary,
                )
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressBar(progress.fraction, if (progress.reached) HQ.Gold else HQ.Pink, Modifier.fillMaxWidth().height(12.dp))
                Text("WHO HELPED", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                members.sortedByDescending { progress.byMember[it.id] ?: 0 }.forEach { m ->
                    val n = progress.byMember[m.id] ?: 0
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HQ.SurfaceRaised).padding(8.dp),
                    ) {
                        Avatar(m.name, m.avatar, HQ.profileColor(m.colorIndex), size = 36.dp, ring = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            FitText(m.name, MaterialTheme.typography.titleMedium, color = HQ.profileColor(m.colorIndex))
                            Text(if (n == 1) "1 job" else "$n jobs", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        if (me != null && m.id != me.id) {
                            // A high-five lands on their screen the next time they open it.
                            Text(
                                "🙌",
                                fontSize = 22.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(HQ.Pink.copy(alpha = 0.2f))
                                    .clickable {
                                        vm.sendCheer(me.id, m.id, "🙌")
                                        haptics.success()
                                        party.small("🙌")
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isParent) TextButton(onClick = { haptics.tap(); logging = true }) { Text("+ I did a job") }
            else TextButton(onClick = onDismiss) { Text("Close") }
        },
        dismissButton = {
            if (isParent) TextButton(onClick = { haptics.tap(); setting = true }) { Text(if (progress.reached) "New goal" else "Change goal") }
        },
    )
}

@Composable
private fun GoalSetupDialog(current: TeamGoal?, haptics: Haptics, onDismiss: () -> Unit, onSave: (TeamGoal) -> Unit) {
    var emoji by remember { mutableStateOf(current?.emoji ?: "🍕") }
    var title by remember { mutableStateOf(current?.title ?: "Pizza night") }
    var target by remember { mutableStateOf((current?.target ?: 30).toString()) }
    val n = target.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Family goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Everyone's jobs count toward it, Mom's and Dad's too.", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Teamwork.goalIdeas.forEach { (e, t, k) ->
                        Text(
                            "$e $t",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (t == title) HQ.Pink.copy(alpha = 0.35f) else HQ.SurfaceRaised)
                                .clickable { haptics.tick(); emoji = e; title = t; target = k.toString() }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = emoji, onValueChange = { emoji = it.take(4) }, label = { Text("Picture") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = target, onValueChange = { target = it.filter(Char::isDigit).take(3) }, label = { Text("Jobs") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(30) }, label = { Text("What do we get?") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Text("Counting starts today.", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && n != null && n > 0, onClick = {
                onSave(TeamGoal(title.trim(), emoji.ifBlank { "🎯" }, n ?: 1, java.time.LocalDate.now().toString()))
            }) { Text("Start goal") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Shows high-fives sent to [me] with a celebration, then marks them seen. Put it on any screen
 * that belongs to one person (a kid's home, a parent's area).
 */
@Composable
fun CheerCatcher(vm: AppViewModel, me: Member, cheers: List<Cheer>, members: List<Member>, haptics: Haptics) {
    val party = LocalCelebrate.current
    val mine = cheers.filter { it.to == me.id }
    LaunchedEffect(mine.map { it.id }) {
        if (mine.isEmpty()) return@LaunchedEffect
        val from = mine.mapNotNull { c -> members.firstOrNull { it.id == c.from }?.name }.distinct()
        haptics.celebrate()
        party.huge(mine.first().emoji + " from " + from.joinToString(" & ").ifEmpty { "your family" } + "!")
        vm.markCheersSeen(mine.map { it.id })
    }
}

/** Celebrates once when the family goal is reached while someone's looking. */
@Composable
fun GoalReachedCheer(reached: Boolean, haptics: Haptics) {
    val party = LocalCelebrate.current
    var was by remember { mutableStateOf(reached) }
    LaunchedEffect(reached) {
        if (reached && !was) {
            haptics.celebrate()
            party.huge("🎉 Family goal!")
        }
        was = reached
    }
}

/** The family goal and how far along it is, live. */
@Composable
fun rememberTeamGoal(vm: AppViewModel): Pair<TeamGoal?, Teamwork.Progress?> {
    val family by vm.family.collectAsStateCompat()
    val done by vm.goalCompletions.collectAsStateCompat()
    val jobs by vm.teamwork.collectAsStateCompat()
    val goal = family?.goal
    val progress = remember(goal, done, jobs) { goal?.let { Teamwork.progress(it, done, jobs) } }
    return goal to progress
}

@Composable
private fun <T> kotlinx.coroutines.flow.StateFlow<T>.collectAsStateCompat() = this.collectAsState()

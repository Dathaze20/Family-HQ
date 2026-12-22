package io.github.dathaze20.familyhq.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Calendar
import io.github.dathaze20.familyhq.data.Completion
import io.github.dathaze20.familyhq.data.FamilyEvent
import io.github.dathaze20.familyhq.data.Goals
import io.github.dathaze20.familyhq.data.LedgerEntry
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.Money
import io.github.dathaze20.familyhq.data.Reward
import io.github.dathaze20.familyhq.data.Routine
import io.github.dathaze20.familyhq.data.Routines
import io.github.dathaze20.familyhq.data.Task
import io.github.dathaze20.familyhq.data.Voice
import io.github.dathaze20.familyhq.data.Weather
import java.time.LocalDate
import java.time.LocalTime

/** A kid's own home. Everything on one screen: money, goal, what to do now, and every room. */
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
    weather: Weather?,
    events: List<FamilyEvent>,
    haptics: Haptics,
    speaker: Speaker,
) {
    BackHandler { vm.go(Screen.Picker) }
    val here = Screen.KidHome(kid.id)
    val color = HQ.profileColor(kid.colorIndex)
    val day = LocalDate.parse(today)
    val done = Routine.doneTaskIds(kid.id, today, todayCompletions)
    fun list(r: String): List<Task> {
        val all = Routine.tasksFor(kid.id, tasks, r)
        return if (r == Routines.READY) Routine.readyFor(all, weather?.lowF) else all
    }
    fun count(r: String) = list(r).let { l -> l.count { it.id in done } to l.size }

    val balance = Money.balance(ledger, kid.id)
    val waiting = Routine.pendingCents(kid.id, pending)
    val goal = rewards.firstOrNull { it.id == kid.goalRewardId }
    val now = Routine.nowRoutine(LocalTime.now().hour, count(Routines.MORNING).let { it.second - it.first })
    val calendar = remember(events, today) { Calendar.merged(events, day) }
    val nextEvent = Calendar.upcoming(calendar, day, 1).firstOrNull()

    var answer by remember { mutableStateOf<Pair<String, String>?>(null) }
    val context = LocalContext.current
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val heard = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return@rememberLauncherForActivityResult
        val nowList = list(now)
        val facts = Voice.Facts(
            kidName = kid.name,
            today = day,
            balanceCents = balance,
            pendingCents = waiting,
            goal = goal,
            nextStep = Routine.nextTask(nowList, done),
            stepsLeft = nowList.count { it.id !in done },
            weather = weather,
            upcoming = Calendar.upcoming(calendar, day, 10),
        )
        val reply = Voice.answer(heard, facts)
        answer = heard to reply
        speaker.say(reply)
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { haptics.tick(); vm.go(Screen.Picker) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Switch profile")
            }
            Avatar(kid.name, kid.avatar, color, size = 46.dp, ring = 3.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(greeting() + ",", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Text(kid.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(
                onClick = {
                    haptics.tap()
                    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask me something")
                    try {
                        listen.launch(i)
                    } catch (_: ActivityNotFoundException) {
                        answer = "" to "This phone has no voice typing installed."
                    }
                },
                modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)),
            ) { Icon(Icons.Filled.Mic, contentDescription = "Ask a question", tint = color) }
            Spacer(Modifier.width(8.dp))
            WeatherChip(weather, haptics) { vm.go(Screen.Weather(here)) }
        }

        HolidayBanner(day, Modifier.align(Alignment.CenterHorizontally))

        // Money and the goal, side by side.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(HQ.Surface)
                .border(1.dp, HQ.Green.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .padding(16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("MY MONEY", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                Text(Money.format(balance), style = MaterialTheme.typography.displaySmall, color = HQ.Green)
                if (waiting > 0) Text("+${Money.format(waiting)} waiting", color = HQ.Gold, style = MaterialTheme.typography.labelLarge)
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { haptics.tap(); vm.go(Screen.Goals(kid.id)) }
                    .padding(6.dp),
            ) {
                if (goal == null) {
                    Text("🎯 Pick a goal", fontWeight = FontWeight.Bold)
                    Text("See what your money gets you", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("${goal.emoji} ${goal.title}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    ProgressBar(Goals.progress(balance, goal), HQ.Gold, Modifier.fillMaxWidth().height(10.dp))
                    Spacer(Modifier.height(4.dp))
                    val need = (goal.cents - balance).coerceAtLeast(0)
                    Text(
                        if (need == 0L) "You can get it!" else "${Money.format(need)} to go",
                        color = HQ.Gold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // What to do right now.
        val (nowDone, nowTotal) = count(now)
        val ringP by animateFloatAsState(if (nowTotal == 0) 0f else nowDone.toFloat() / nowTotal, tween(600), label = "ring")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(HQ.Surface)
                .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .clickable(enabled = nowTotal > 0) { haptics.tap(); vm.go(Screen.Mission(kid.id, now)) }
                .padding(14.dp),
        ) {
            Ring(ringP, color, "$nowDone/$nowTotal", 62.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Routines.label(now), style = MaterialTheme.typography.titleLarge)
                Text(
                    when {
                        nowTotal == 0 -> "Nothing here yet."
                        nowDone == nowTotal -> "All done. Nice work!"
                        else -> "${nowTotal - nowDone} left. Tap to go."
                    },
                    color = HQ.TextSecondary,
                )
            }
            Text(if (nowDone == nowTotal && nowTotal > 0) "🏆" else "▶", fontSize = 26.sp, color = color)
        }

        // Every room, as tiles that fill whatever screen is left.
        val (mD, mT) = count(Routines.MORNING)
        val (aD, aT) = count(Routines.AFTERNOON)
        val jobsLeft = list(Routines.JOBS).filter { it.id !in done }.sumOf { it.cents }
        val (rD, rT) = count(Routines.READY)
        val tiles: List<@Composable (Modifier) -> Unit> = listOf(
            { m -> Tile("🌅", "Morning", "$mD/$mT", color, haptics, m, glow = now == Routines.MORNING) { vm.go(Screen.Mission(kid.id, Routines.MORNING)) } },
            { m -> Tile("📚", "Afternoon", "$aD/$aT", color, haptics, m, glow = now == Routines.AFTERNOON) { vm.go(Screen.Mission(kid.id, Routines.AFTERNOON)) } },
            { m -> Tile("💪", "Jobs", if (jobsLeft > 0) "+${Money.format(jobsLeft)}" else "Done", HQ.Green, haptics, m) { vm.go(Screen.Mission(kid.id, Routines.JOBS)) } },
            { m -> Tile("🎒", "Ready", "$rD/$rT", HQ.Cyan, haptics, m, glow = now == Routines.READY) { vm.go(Screen.Mission(kid.id, Routines.READY)) } },
            { m -> Tile("📅", "Calendar", nextEvent?.let { Calendar.whenLabel(it.date, day) }, HQ.Violet, haptics, m) { vm.go(Screen.Calendar(here, parent = false)) } },
            { m -> Tile(weather?.emoji ?: "🌤️", "Weather", weather?.feel, HQ.Cyan, haptics, m) { vm.go(Screen.Weather(here)) } },
            { m -> Tile("🎯", "Goals", goal?.let { "${(Goals.progress(balance, it) * 100).toInt()}%" }, HQ.Gold, haptics, m) { vm.go(Screen.Goals(kid.id)) } },
            { m -> Tile("🧊", "Fridge", null, HQ.Orange, haptics, m) { vm.go(Screen.Kitchen(here, parent = false)) } },
            { m -> Tile("🎨", "Draw", null, HQ.Pink, haptics, m) { vm.go(Screen.Draw(here, parent = false)) } },
        )
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(3).forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                }
            }
        }
    }

    answer?.let { (heard, reply) ->
        AlertDialog(
            onDismissRequest = { answer = null },
            title = { if (heard.isNotEmpty()) Text("\u201C$heard\u201D", color = HQ.TextSecondary) },
            text = { Text(reply, style = MaterialTheme.typography.titleLarge) },
            confirmButton = { TextButton(onClick = { answer = null }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { speaker.say(reply) }) { Text("Say it again") } },
        )
    }
}

@Composable
private fun Ring(progress: Float, color: Color, label: String, size: Dp) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        CircularProgressIndicator(progress = { 1f }, color = HQ.Outline, strokeWidth = 7.dp, modifier = Modifier.fillMaxSize())
        CircularProgressIndicator(progress = { progress }, color = color, strokeWidth = 7.dp, modifier = Modifier.fillMaxSize())
        Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * A routine. Paid routines go one step at a time; Ready to Go is a checklist of big toggles.
 * Steps marked for photo proof open the camera instead of a plain Done.
 */
@Composable
fun MissionScreen(
    vm: AppViewModel,
    kid: Member,
    routine: String,
    tasks: List<Task>,
    today: String,
    todayCompletions: List<Completion>,
    weather: Weather?,
    haptics: Haptics,
    speaker: Speaker,
) {
    BackHandler { vm.go(Screen.KidHome(kid.id)) }
    val color = HQ.profileColor(kid.colorIndex)
    val all = Routine.tasksFor(kid.id, tasks, routine)
    val mine = if (routine == Routines.READY) Routine.readyFor(all, weather?.lowF) else all
    val done = Routine.doneTaskIds(kid.id, today, todayCompletions)

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        RoomHeader(Routines.label(routine), haptics, { vm.go(Screen.KidHome(kid.id)) }) {
            Avatar(kid.name, kid.avatar, color, size = 40.dp, ring = 2.dp)
        }
        if (mine.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No steps here yet. Ask Mom or Dad to set them up.", color = HQ.TextSecondary, textAlign = TextAlign.Center)
            }
        } else if (routine == Routines.READY) {
            ReadyChecklist(vm, kid, mine, done, color, weather, haptics, speaker, Modifier.weight(1f))
        } else {
            StepByStep(vm, kid, routine, mine, done, color, haptics, speaker, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StepByStep(
    vm: AppViewModel,
    kid: Member,
    routine: String,
    mine: List<Task>,
    done: Set<String>,
    color: Color,
    haptics: Haptics,
    speaker: Speaker,
    modifier: Modifier,
) {
    val context = LocalContext.current
    // Jobs can be done in any order, so the kid picks; routines go in order.
    var picked by remember { mutableStateOf<String?>(null) }
    val current = mine.firstOrNull { it.id == picked && it.id !in done } ?: Routine.nextTask(mine, done)
    val step = mine.indexOfFirst { it.id == current?.id }
    var shooting by remember { mutableStateOf<Task?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val t = shooting
        shooting = null
        if (ok && t != null) {
            val proof = ProofCamera.collect(context)
            if (proof != null) {
                haptics.success()
                vm.markDone(kid.id, t, proof)
            } else {
                haptics.error()
            }
        }
    }

    Column(modifier) {
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            mine.forEachIndexed { i, t ->
                Box(
                    Modifier
                        .height(8.dp)
                        .weight(if (i == step) 2f else 1f)
                        .clip(CircleShape)
                        .clickable(enabled = routine == Routines.JOBS && t.id !in done) { haptics.tick(); picked = t.id }
                        .background(
                            when {
                                t.id in done -> color
                                i == step -> color.copy(alpha = 0.55f)
                                else -> HQ.Outline
                            },
                        ),
                )
            }
        }
        if (routine == Routines.JOBS) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                mine.filter { it.id !in done }.take(5).forEach { t ->
                    Text(
                        t.emoji,
                        fontSize = 26.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (t.id == current?.id) color.copy(alpha = 0.3f) else HQ.Surface)
                            .clickable { haptics.tick(); picked = t.id }
                            .padding(8.dp),
                    )
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = current,
                transitionSpec = { (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it } + fadeOut()) },
                label = "card",
            ) { task ->
                if (task == null) MissionComplete(color, routine) else TaskCard(task, color, step + 1, mine.size, speaker, haptics)
            }
        }

        when {
            current == null -> GlowButton("Back to my home", HQ.sweep(color), haptics) { vm.go(Screen.KidHome(kid.id)) }
            current.needsPhoto -> GlowButton("📸 Take a photo to finish", HQ.sweep(color), haptics, height = 72.dp) {
                shooting = current
                try {
                    camera.launch(ProofCamera.newTarget(context))
                } catch (_: ActivityNotFoundException) {
                    shooting = null
                    haptics.error()
                }
            }
            else -> GlowButton("Done!", HQ.sweep(color), haptics, height = 72.dp) {
                haptics.success()
                vm.markDone(kid.id, current)
            }
        }
    }
}

@Composable
private fun TaskCard(task: Task, color: Color, number: Int, total: Int, speaker: Speaker, haptics: Haptics) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(HQ.Surface).padding(24.dp),
    ) {
        Text("STEP $number OF $total", style = MaterialTheme.typography.labelSmall, color = color)
        Spacer(Modifier.height(12.dp))
        Text(task.emoji, fontSize = 88.sp)
        Spacer(Modifier.height(12.dp))
        Text(task.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        if (task.detail.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(task.detail, color = HQ.TextSecondary, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (task.cents > 0) Text("Earns ${Money.format(task.cents)}", color = HQ.Green, fontWeight = FontWeight.Bold)
            if (task.needsPhoto) Text("  📸 Photo", color = HQ.Gold, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(14.dp))
            IconButton(
                onClick = { haptics.tick(); speaker.say(task.title + ". " + task.detail) },
                modifier = Modifier.clip(CircleShape).background(HQ.SurfaceRaised),
            ) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read it to me", tint = color) }
        }
    }
}

@Composable
private fun MissionComplete(color: Color, routine: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🏆", fontSize = 104.sp)
        Spacer(Modifier.height(12.dp))
        Text(if (routine == Routines.JOBS) "All jobs done!" else "Mission complete!", style = MaterialTheme.typography.headlineMedium, color = color)
        Spacer(Modifier.height(8.dp))
        Text("Mom or Dad will check it and your money goes in your wallet.", color = HQ.TextSecondary, textAlign = TextAlign.Center)
    }
}

/** Ready to Go: everything visible at once, tap to check, tap again to uncheck. */
@Composable
private fun ReadyChecklist(
    vm: AppViewModel,
    kid: Member,
    mine: List<Task>,
    done: Set<String>,
    color: Color,
    weather: Weather?,
    haptics: Haptics,
    speaker: Speaker,
    modifier: Modifier,
) {
    val left = mine.filter { it.id !in done }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (left.isEmpty()) "You have everything. Let's go! 🚀" else "${left.size} things left to grab",
                style = MaterialTheme.typography.titleMedium,
                color = if (left.isEmpty()) HQ.Green else HQ.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    haptics.tick()
                    speaker.say(if (left.isEmpty()) "You have everything." else "Still need: " + left.joinToString(", ") { it.title })
                },
                modifier = Modifier.clip(CircleShape).background(HQ.SurfaceRaised),
            ) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read what's left", tint = color) }
        }
        if (weather != null) {
            Text("${weather.emoji} ${weather.feel} today: ${weather.outfit.joinToString("  ") { it.first + " " + it.second }}", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        val rows = mine.chunked(2)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { row ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { t ->
                        val isDone = t.id in done
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isDone) color.copy(alpha = 0.22f) else HQ.Surface)
                                .border(1.dp, if (isDone) color else HQ.Outline, RoundedCornerShape(20.dp))
                                .clickable {
                                    if (isDone) {
                                        haptics.tick()
                                        vm.undo(kid.id, t)
                                    } else {
                                        haptics.success()
                                        vm.markDone(kid.id, t)
                                    }
                                }
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(t.emoji, fontSize = 28.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(t.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2)
                            Text(if (isDone) "✓" else "", color = color, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        GlowButton("Back to my home", HQ.sweep(color), haptics) { vm.go(Screen.KidHome(kid.id)) }
    }
}

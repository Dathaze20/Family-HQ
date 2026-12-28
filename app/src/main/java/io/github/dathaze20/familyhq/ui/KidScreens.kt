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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.runtime.collectAsState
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
import kotlinx.coroutines.launch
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
    schoolDay: Boolean,
    haptics: Haptics,
    speaker: Speaker,
) {
    BackHandler { vm.go(Screen.Picker) }
    val here = Screen.KidHome(kid.id)
    val color = HQ.profileColor(kid.colorIndex)
    val day = LocalDate.parse(today)
    val done = Routine.doneTaskIds(kid.id, today, todayCompletions)
    fun list(r: String): List<Task> {
        val all = Routine.tasksFor(kid.id, tasks, r, schoolDay)
        return if (r == Routines.READY) Routine.readyFor(all, weather?.lowF) else all
    }
    fun count(r: String) = list(r).let { l -> l.count { it.id in done } to l.size }

    val balance = Money.balance(ledger, kid.id)
    // Nova cheers for a few seconds whenever money lands in the vault (a job approved and paid).
    var cheering by remember(kid.id) { mutableStateOf(false) }
    var payday by remember(kid.id) { mutableStateOf(0) }
    val speakingNow by speaker.speaking.collectAsState()
    // The last balance this kid saw, kept on the phone, so money approved while they were away
    // still rains in the next time they open their screen.
    val seenPrefs = LocalContext.current.getSharedPreferences("family_hq_seen", android.content.Context.MODE_PRIVATE)
    var lastBalance by remember(kid.id) { mutableStateOf(seenPrefs.getLong("bal_" + kid.id, balance)) }
    androidx.compose.runtime.LaunchedEffect(balance) {
        // The money list arrives a moment after the screen opens; wait for it before comparing.
        if (ledger.isEmpty()) return@LaunchedEffect
        if (balance > lastBalance) {
            lastBalance = balance
            seenPrefs.edit().putLong("bal_" + kid.id, balance).apply()
            payday++
            cheering = true
            haptics.success()
            kotlinx.coroutines.delay(5000)
            cheering = false
        } else {
            lastBalance = balance
            seenPrefs.edit().putLong("bal_" + kid.id, balance).apply()
            cheering = false
        }
    }
    val waiting = Routine.pendingCents(kid.id, pending)
    val goal = rewards.firstOrNull { it.id == kid.goalRewardId }
    val now = Routine.nowRoutine(LocalTime.now().hour, count(Routines.MORNING).let { it.second - it.first }, schoolDay)
    val offReason = if (schoolDay) null else io.github.dathaze20.familyhq.data.SchoolDays.reasonOff(day, events)
    val calendar = remember(events, today) { Calendar.merged(events, day) }
    val nextEvent = Calendar.upcoming(calendar, day, 1).firstOrNull()

    var answer by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var pickingLook by remember { mutableStateOf(false) }
    val homeParty = LocalCelebrate.current
    var showGoal by remember { mutableStateOf(false) }
    val (teamGoal, teamProgress) = rememberTeamGoal(vm)
    val allMembers by vm.members.collectAsState()
    val cheers by vm.cheers.collectAsState()
    CheerCatcher(vm, kid, cheers, allMembers, haptics)
    GoalReachedCheer(teamProgress?.reached == true, haptics)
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

    val askVoice: () -> Unit = {
        haptics.tap()
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask me something")
        try {
            listen.launch(i)
        } catch (_: ActivityNotFoundException) {
            answer = "" to "This phone has no voice typing installed."
        }
    }

    val header: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { haptics.tick(); vm.go(Screen.Picker) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Switch profile")
            }
            // Tap your own circle to pick a character.
            Box(Modifier.clip(CircleShape).clickable { haptics.tap(); pickingLook = true }) {
                Avatar(kid.name, kid.avatar, color, size = 44.dp, ring = 3.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                FitText(greeting() + ",", MaterialTheme.typography.bodySmall, color = HQ.TextSecondary)
                FitText(kid.name, MaterialTheme.typography.titleLarge)
            }
            // Nova: tap to hear what's next. The mic next to it is for asking questions.
            Nova(
                when {
                    cheering -> NovaMood.CHEER
                    novaGreeting() == NovaMood.SLEEP -> NovaMood.SLEEP
                    else -> NovaMood.WAVE
                },
                64.dp,
                talking = speakingNow,
                onTap = { part ->
                    haptics.tap()
                    // Belly (his power button) tells what's next; head, arms and feet just play.
                    if (part == NovaPart.BELLY) {
                        val next = Routine.nextTask(list(now), done)
                        speaker.say(
                            if (next != null) "Hi ${kid.name}! Next up: ${next.title}." else "Hi ${kid.name}! You're all done. Great job!",
                        )
                    } else {
                        speaker.say(novaLine(part))
                    }
                },
            )
            IconButton(
                onClick = askVoice,
                modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)),
            ) { Icon(Icons.Filled.Mic, contentDescription = "Ask a question", tint = color) }
            Spacer(Modifier.width(6.dp))
            WeatherChip(weather, haptics, compact = true) { vm.go(Screen.Weather(here)) }
        }
    }

    val wallet: @Composable (Modifier) -> Unit = { m ->
        Box(m.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(HQ.Glass)
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(HQ.Cyan.copy(alpha = 0.16f), HQ.Violet.copy(alpha = 0.16f))))
                .border(1.dp, HQ.Cyan.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { haptics.tap(); showHistory = true }) {
                FitText("MY VAULT ›", MaterialTheme.typography.labelSmall, color = HQ.Cyan)
                // Plain bold digits: the space font draws 0 like Ø, and kids are learning money.
                CountUpMoney(balance, MaterialTheme.typography.displaySmall.copy(fontFamily = HQ.Body, fontWeight = FontWeight.Black), HQ.TextPrimary)
                if (waiting > 0) FitText("+${Money.format(waiting)} waiting", MaterialTheme.typography.labelLarge, color = HQ.Gold)
            }
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(HQ.Gold.copy(alpha = 0.08f))
                    .clickable { haptics.tap(); vm.go(Screen.Goals(kid.id)) }
                    .padding(8.dp),
            ) {
                if (goal == null) {
                    FitText("🎯 Pick a goal", MaterialTheme.typography.titleMedium)
                    FitText("See what it gets you", MaterialTheme.typography.bodySmall, color = HQ.TextSecondary)
                } else {
                    FitText("${goal.emoji} ${goal.title}", MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    ProgressBar(Goals.progress(balance, goal), HQ.Gold, Modifier.fillMaxWidth().height(10.dp))
                    Spacer(Modifier.height(4.dp))
                    val need = (goal.cents - balance).coerceAtLeast(0)
                    FitText(if (need == 0L) "You can get it!" else "${Money.format(need)} to go", MaterialTheme.typography.labelLarge, color = HQ.Gold)
                }
            }
        }
        // Payday: coins rain into the vault while the money counts up.
        CoinRain(payday, Modifier.matchParentSize())
        }
    }

    val (nowDone, nowTotal) = count(now)
    val ringP by animateFloatAsState(if (nowTotal == 0) 0f else nowDone.toFloat() / nowTotal, tween(700), label = "ring")
    val breathe by rememberInfiniteTransition(label = "now").animateFloat(
        0.35f, 0.95f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "nowA",
    )
    val nowCard: @Composable () -> Unit = {
        val unfinished = nowTotal > 0 && nowDone < nowTotal
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(HQ.Glass)
                .border(if (unfinished) 2.dp else 1.dp, color.copy(alpha = if (unfinished) breathe else 0.5f), RoundedCornerShape(24.dp))
                .clickable { haptics.tap(); vm.go(Screen.Mission(kid.id, now)) }
                .padding(12.dp),
        ) {
            Ring(ringP, color, "$nowDone/$nowTotal", 58.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                FitText(Routines.label(now), MaterialTheme.typography.titleLarge)
                FitText(
                    when {
                        nowTotal == 0 -> "Nothing here yet."
                        nowDone == nowTotal -> "All done. Nice work!"
                        else -> "${nowTotal - nowDone} left. Tap to go!"
                    },
                    MaterialTheme.typography.bodyMedium,
                    color = HQ.TextSecondary,
                )
            }
            Text(if (nowDone == nowTotal && nowTotal > 0) "🏆" else "▶", fontSize = 26.sp, color = color)
        }
    }

    val (mD, mT) = count(Routines.MORNING)
    val (aD, aT) = count(Routines.AFTERNOON)
    val jobsLeft = list(Routines.JOBS).filter { it.id !in done }.sumOf { it.cents }
    val (rD, rT) = count(Routines.READY)
    val (fD, fT) = count(Routines.FUN)
    // No school: the afternoon slot becomes fun ideas instead of more chores.
    val secondTile: @Composable (Modifier) -> Unit = { m ->
        if (schoolDay) {
            Tile("🎒", "Afternoon", "$aD/$aT", color, haptics, m, glow = now == Routines.AFTERNOON && aD < aT) { vm.go(Screen.Mission(kid.id, Routines.AFTERNOON)) }
        } else {
            Tile("🎮", "Fun", if (fD > 0) "$fD done" else "$fT ideas", HQ.Pink, haptics, m, glow = now == Routines.FUN) { vm.go(Screen.Mission(kid.id, Routines.FUN)) }
        }
    }
    val tiles: List<@Composable (Modifier) -> Unit> = listOf(
        { m -> Tile("🌅", "Morning", "$mD/$mT", color, haptics, m, glow = now == Routines.MORNING && mD < mT) { vm.go(Screen.Mission(kid.id, Routines.MORNING)) } },
        secondTile,
        { m -> Tile("🧹", "Jobs", if (jobsLeft > 0) "+${Money.format(jobsLeft)}" else "Done", HQ.Green, haptics, m) { vm.go(Screen.Mission(kid.id, Routines.JOBS)) } },
        { m -> Tile("🚀", "Ready", "$rD/$rT", HQ.Cyan, haptics, m, glow = now == Routines.READY && rD < rT) { vm.go(Screen.Mission(kid.id, Routines.READY)) } },
        { m -> Tile("🗓️", "Calendar", nextEvent?.let { Calendar.whenLabel(it.date, day) }, HQ.Violet, haptics, m) { vm.go(Screen.Calendar(here, parent = false)) } },
        { m -> Tile("🎯", "Goals", goal?.let { "${(Goals.progress(balance, it) * 100).toInt()}%" }, HQ.Gold, haptics, m) { vm.go(Screen.Goals(kid.id)) } },
        { m -> Tile("🎁", "Family goal", null, HQ.Pink, haptics, m) { showGoal = true } },
        { m -> Tile("🎨", "Draw", null, HQ.Pink, haptics, m) { vm.go(Screen.Draw(here, parent = false)) } },
        { m -> Tile("📻", "Walkie", null, HQ.Orange, haptics, m) { vm.go(Screen.Walkie(here)) } },
    )
    val grid: @Composable (Modifier, Int) -> Unit = { m, cols ->
        BoxWithConstraints(m.fillMaxWidth()) {
            val rows = tiles.chunked(cols)
            // Tiles fill the space; only if they'd get too small to tap do they scroll instead.
            val fits = (maxHeight - 10.dp * (rows.size - 1)) / rows.size >= 76.dp
            Column(
                Modifier.fillMaxSize().then(if (fits) Modifier else Modifier.verticalScroll(rememberScrollState())),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEach { row ->
                    Row(
                        (if (fits) Modifier.weight(1f) else Modifier.height(84.dp)).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp)) {
        val tall = maxHeight > 560.dp
        if (maxWidth > maxHeight) {
            // Landscape or a tablet: info on the left, rooms on the right.
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    header()
                    DayBanner(day, offReason, Modifier.align(Alignment.CenterHorizontally), events)
                    wallet(Modifier)
                    nowCard()
                    TeamGoalBar(teamGoal, teamProgress, haptics, compact = true) { showGoal = true }
                }
                grid(Modifier.weight(1.1f).fillMaxHeight(), 3)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                header()
                if (tall || offReason != null) DayBanner(day, offReason, Modifier.align(Alignment.CenterHorizontally), events)
                wallet(Modifier)
                nowCard()
                TeamGoalBar(teamGoal, teamProgress, haptics, compact = true) { showGoal = true }
                grid(Modifier.weight(1f), 3)
            }
        }
    }

    if (showGoal) TeamGoalDialog(vm, teamGoal, teamProgress, allMembers, kid, haptics) { showGoal = false }
    if (pickingLook) {
        AlertDialog(
            onDismissRequest = { pickingLook = false },
            title = { FitText("Pick your character", MaterialTheme.typography.titleLarge) },
            text = {
                EmojiAvatarPicker(color, kid.avatar, haptics) { look ->
                    vm.setAvatar(kid.id, look)
                    haptics.success()
                    homeParty.small()
                    pickingLook = false
                }
            },
            confirmButton = { TextButton(onClick = { pickingLook = false }) { Text("Close") } },
        )
    }
    if (showHistory) {
        KidHistory(kid, Money.history(ledger, kid.id), color, speaker, haptics) { showHistory = false }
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
    schoolDay: Boolean,
    haptics: Haptics,
    speaker: Speaker,
) {
    BackHandler { vm.go(Screen.KidHome(kid.id)) }
    val color = HQ.profileColor(kid.colorIndex)
    val all = Routine.tasksFor(kid.id, tasks, routine, schoolDay)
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
        } else if (Routines.isFree(routine)) {
            ReadyChecklist(vm, kid, routine, mine, done, color, weather, haptics, speaker, Modifier.weight(1f))
        } else {
            // Each step's state today: waiting for a parent, approved, or not done yet (absent).
            val status = todayCompletions
                .filter { it.kidId == kid.id && it.status != io.github.dathaze20.familyhq.data.CompletionStatus.REJECTED }
                .associate { it.taskId to it.status }
            StepByStep(vm, kid, routine, mine, status, color, haptics, speaker, Modifier.weight(1f))
        }
    }
}

/**
 * Every step as a swipeable card: swipe left and right (or tap a dash at the top) to see what's
 * next and pick any step, in any order. Done steps stay in the deck with a big check, so a kid
 * can always see what's finished and what's left. Done jumps to the next unfinished step.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun StepByStep(
    vm: AppViewModel,
    kid: Member,
    routine: String,
    mine: List<Task>,
    status: Map<String, io.github.dathaze20.familyhq.data.CompletionStatus>,
    color: Color,
    haptics: Haptics,
    speaker: Speaker,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val done = status.keys
    val left = mine.count { it.id !in done }
    val pager = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = mine.indexOfFirst { it.id !in done }.coerceAtLeast(0),
    ) { mine.size }
    val page = pager.currentPage.coerceIn(0, (mine.size - 1).coerceAtLeast(0))
    val current = mine.getOrNull(page)
    var confirmUndo by remember { mutableStateOf<Task?>(null) }
    // Survives Android closing the app while the camera is open, so the photo isn't lost.
    var shootingId by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraTrouble by remember { mutableStateOf(false) }
    val party = LocalCelebrate.current

    // A little tick as each card settles under the finger.
    androidx.compose.runtime.LaunchedEffect(pager.settledPage) { haptics.tick() }

    fun nextUndone(after: Task) {
        val i = mine.indexOf(after)
        val next = (mine.drop(i + 1) + mine.take(i)).firstOrNull { it.id !in done && it.id != after.id }
        if (next != null) scope.launch { pager.animateScrollToPage(mine.indexOf(next)) }
    }

    // Done: a burst and the money floating up. The last step: the big one.
    fun cheer(t: Task) {
        if (left <= 1) {
            haptics.celebrate()
            party.huge(if (t.cents > 0) "+${Money.format(t.cents)} ⏳" else "🏆")
        } else {
            haptics.success()
            // The hourglass: earned, waiting for Mom or Dad's OK.
            party.small(if (t.cents > 0) "+${Money.format(t.cents)} ⏳" else null)
            nextUndone(t)
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val t = mine.firstOrNull { it.id == shootingId }
        shootingId = null
        if (ok && t != null) {
            val proof = ProofCamera.collect(context)
            if (proof != null) {
                cheer(t)
                vm.markDone(kid.id, t, proof)
            } else {
                haptics.error()
                cameraTrouble = true
            }
        }
    }

    if (left == 0) {
        Column(modifier) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                MissionComplete(color, routine, (maxHeight.value * 0.22f).coerceIn(36f, 88f))
            }
            GlowButton("Back to my home", HQ.sweep(color), haptics) { vm.go(Screen.KidHome(kid.id)) }
        }
        return
    }

    Column(modifier) {
        Spacer(Modifier.height(6.dp))
        // The map of the mission: a dash per step. Filled = done, wide = the one on screen.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            mine.forEachIndexed { i, t ->
                val isDone = t.id in done
                Box(
                    Modifier
                        .height(if (i == page) 12.dp else 10.dp)
                        .weight(if (i == page) 2f else 1f)
                        .clip(CircleShape)
                        .background(
                            when {
                                isDone -> HQ.Green
                                i == page -> color
                                else -> HQ.Outline
                            },
                        )
                        .border(if (i == page && isDone) 2.dp else 0.dp, color, CircleShape)
                        .clickable { haptics.tick(); scope.launch { pager.animateScrollToPage(i) } },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        FitText(
            "${mine.size - left} done · $left to go · swipe to see them all",
            MaterialTheme.typography.labelLarge,
            color = HQ.TextSecondary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val emojiSp = (maxHeight.value * 0.2f).coerceIn(36f, 84f)
            androidx.compose.foundation.pager.HorizontalPager(
                state = pager,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp),
                pageSpacing = 10.dp,
                modifier = Modifier.fillMaxSize(),
            ) { i ->
                val t = mine[i]
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    TaskCard(t, color, i + 1, mine.size, speaker, haptics, emojiSp, status[t.id])
                }
            }
        }

        confirmUndo?.let { t ->
            AlertDialog(
                onDismissRequest = { confirmUndo = null },
                title = { Text("Take back \"${t.title}\"?") },
                text = { Text("It goes back on your list so you can do it for real.") },
                confirmButton = { TextButton(onClick = { haptics.tap(); vm.undo(kid.id, t); confirmUndo = null }) { Text("Yes, undo") } },
                dismissButton = { TextButton(onClick = { confirmUndo = null }) { Text("Keep it") } },
            )
        }
        if (cameraTrouble) {
            AlertDialog(
                onDismissRequest = { cameraTrouble = false },
                title = { Text("📸 The photo didn't work") },
                text = { Text("No problem. Hold the phone steady and try again. If it keeps happening, ask Mom or Dad.") },
                confirmButton = { TextButton(onClick = { cameraTrouble = false }) { Text("Try again") } },
            )
        }

        val st = current?.let { status[it.id] }
        when {
            current == null -> Unit
            st == io.github.dathaze20.familyhq.data.CompletionStatus.PENDING -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Already done and waiting: move on, or take it back if it was an accident.
                androidx.compose.material3.OutlinedButton(
                    onClick = { haptics.tick(); confirmUndo = current },
                    modifier = Modifier.weight(1f).height(72.dp),
                    shape = RoundedCornerShape(20.dp),
                ) { Text("↩ Undo", color = HQ.Gold, fontWeight = FontWeight.Bold) }
                GlowButton("Next step ›", HQ.sweep(color), haptics, Modifier.weight(1.6f), height = 72.dp) { nextUndone(current) }
            }
            st == io.github.dathaze20.familyhq.data.CompletionStatus.APPROVED ->
                GlowButton("Next step ›", HQ.sweep(color), haptics, height = 72.dp) { nextUndone(current) }
            current.needsPhoto -> GlowButton("📸 Take a photo to finish", HQ.sweep(color), haptics, height = 72.dp) {
                shootingId = current.id
                try {
                    camera.launch(ProofCamera.newTarget(context))
                } catch (_: ActivityNotFoundException) {
                    shootingId = null
                    haptics.error()
                    cameraTrouble = true
                }
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Skip ahead without swiping, or finish this one.
                if (left > 1) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { haptics.tick(); nextUndone(current) },
                        modifier = Modifier.weight(1f).height(72.dp),
                        shape = RoundedCornerShape(20.dp),
                    ) { Text("Next ›", color = HQ.TextPrimary, fontWeight = FontWeight.Bold) }
                }
                GlowButton("I'm done!", HQ.sweep(color), haptics, Modifier.weight(1.8f), height = 72.dp) {
                    cheer(current)
                    vm.markDone(kid.id, current)
                }
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: Task,
    color: Color,
    number: Int,
    total: Int,
    speaker: Speaker,
    haptics: Haptics,
    emojiSp: Float,
    status: io.github.dathaze20.familyhq.data.CompletionStatus? = null,
) {
    val isDone = status != null
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(if (isDone) HQ.Green.copy(alpha = 0.12f) else HQ.Surface)
            .border(if (isDone) 2.dp else 1.dp, if (isDone) HQ.Green else color.copy(alpha = 0.35f), RoundedCornerShape(32.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        if (isDone) {
            // Finished steps say so loud and clear, and whether Mom or Dad has OK'd it yet.
            FitText(
                if (status == io.github.dathaze20.familyhq.data.CompletionStatus.APPROVED) "✅ DONE · APPROVED" else "✅ DONE · WAITING FOR OK ⏳",
                MaterialTheme.typography.labelLarge,
                color = HQ.Green,
            )
        } else {
            Text("STEP $number OF $total", style = MaterialTheme.typography.labelSmall, color = color)
        }
        Spacer(Modifier.height(12.dp))
        // A parent's photo of "done right" beats any emoji: the kid sees exactly what to aim for.
        val example = remember(task.example) { task.example?.let { ProofCamera.decode(it) } }
        if (example != null) {
            var big by remember { mutableStateOf(false) }
            Image(
                example,
                contentDescription = "What it looks like done",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size((emojiSp * 2.1f).dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(2.dp, color, RoundedCornerShape(22.dp))
                    .clickable { haptics.tap(); big = true },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                FitText("Make it look like this", MaterialTheme.typography.labelSmall, color = color)
                if (task.voice != null) {
                    Spacer(Modifier.width(6.dp))
                    ListenButton(task, color, speaker, haptics, small = true)
                }
            }
            if (big) {
                AlertDialog(
                    onDismissRequest = { big = false },
                    text = { Image(example, contentDescription = null, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))) },
                    confirmButton = { TextButton(onClick = { big = false }) { Text("Got it") } },
                )
            }
        } else {
            GlassOrEmoji(task.emoji, (emojiSp * 1.4f).dp)
        }
        Spacer(Modifier.height(10.dp))
        // As Nova reads the step, each word lights up when it's said.
        val reading by speaker.reading.collectAsState()
        val whole = task.title + ". " + task.detail
        KaraokeText(task.title, MaterialTheme.typography.headlineMedium, reading, whole, 0, color, textAlign = TextAlign.Center, maxLines = 2)
        if (task.detail.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            KaraokeText(task.detail, MaterialTheme.typography.bodyLarge, reading, whole, task.title.length + 2, color, color = if (reading?.text == whole) HQ.TextPrimary else HQ.TextSecondary, textAlign = TextAlign.Center, maxLines = 5)
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (task.cents > 0) Text("Earns ${Money.format(task.cents)}", color = HQ.Green, fontWeight = FontWeight.Bold)
            if (task.needsPhoto) Text("  📸 Photo", color = HQ.Gold, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(10.dp))
            // Nova reads the step out loud; the speaker button plays Mom or Dad's voice note.
            Nova(NovaMood.THINK, 64.dp, talking = speaker.speaking.collectAsState().value, onTap = { haptics.tap(); speaker.say(task.title + ". " + task.detail) })
            ListenButton(task, color, speaker, haptics)
        }
    }
}

@Composable
private fun MissionComplete(color: Color, routine: String, emojiSp: Float) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Nova(NovaMood.CHEER, (emojiSp * 2.6f).dp)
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
    routine: String,
    mine: List<Task>,
    done: Set<String>,
    color: Color,
    weather: Weather?,
    haptics: Haptics,
    speaker: Speaker,
    modifier: Modifier,
) {
    val left = mine.filter { it.id !in done }
    val party = LocalCelebrate.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    routine == Routines.FUN && left.size == mine.size -> "Pick something fun to do!"
                    routine == Routines.FUN -> "${mine.size - left.size} fun things done today 🎉"
                    left.isEmpty() -> "You have everything. Let's go! 🚀"
                    else -> "${left.size} things left to grab"
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (left.isEmpty()) HQ.Green else HQ.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    haptics.tick()
                    speaker.say(
                        if (routine == Routines.FUN) "Ideas for today: " + mine.joinToString(", ") { it.title }
                        else if (left.isEmpty()) "You have everything." else "Still need: " + left.joinToString(", ") { it.title },
                    )
                },
                modifier = Modifier.clip(CircleShape).background(HQ.SurfaceRaised),
            ) { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read what's left", tint = color) }
        }
        if (weather != null && routine == Routines.READY) {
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
                                        if (left.size <= 1) { haptics.celebrate(); party.huge("🚀") } else { haptics.success(); party.small() }
                                        vm.markDone(kid.id, t)
                                    }
                                }
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(t.emoji, fontSize = 28.sp)
                            Spacer(Modifier.width(8.dp))
                            FitText(t.title, MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2)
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


/** A kid's own money story: what they earned and spent, with pictures, newest first. */
@Composable
private fun KidHistory(kid: Member, history: List<LedgerEntry>, color: Color, speaker: Speaker, haptics: Haptics, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { FitText("${kid.name}'s money story", MaterialTheme.typography.titleLarge) },
        text = {
            if (history.isEmpty()) {
                Text("Nothing yet. Finish a mission and your first money shows up here!")
            } else {
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(history.size) { i ->
                        val e = history[i]
                        val earned = e.cents >= 0
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (earned) HQ.Green.copy(alpha = 0.12f) else HQ.Pink.copy(alpha = 0.12f))
                                .clickable {
                                    haptics.tick()
                                    speaker.say((if (earned) "You earned " else "You spent ") + Money.spoken(kotlin.math.abs(e.cents)) + " for " + e.reason)
                                }
                                .padding(10.dp),
                        ) {
                            Text(if (earned) "💰" else "🛍️", fontSize = 24.sp)
                            Spacer(Modifier.width(10.dp))
                            FitText(e.reason, MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                (if (earned) "+" else "") + Money.format(e.cents),
                                color = if (earned) HQ.Green else HQ.Pink,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = color) } },
    )
}


/**
 * The speaker button. If Mom or Dad recorded their own voice for this step, it plays that (with a
 * little heart so the kid knows whose voice it is); otherwise the phone reads the step aloud.
 */
@Composable
fun ListenButton(task: Task, color: Color, speaker: Speaker, haptics: Haptics, small: Boolean = false) {
    val voice = LocalVoice.current
    var playing by remember(task.id) { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(task.id) { onDispose { if (playing) voice?.stopPlaying() } }
    Box(contentAlignment = Alignment.TopEnd) {
        IconButton(
            onClick = {
                haptics.tick()
                val clip = task.voice
                if (clip != null && voice != null) {
                    if (playing) { voice.stopPlaying(); playing = false }
                    else { playing = true; voice.play(clip) { playing = false } }
                } else {
                    speaker.say(task.title + ". " + task.detail)
                }
            },
            modifier = Modifier
                .size(if (small) 36.dp else 48.dp)
                .clip(CircleShape)
                .background(if (playing) color.copy(alpha = 0.35f) else HQ.SurfaceRaised),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (task.voice != null) "Hear Mom or Dad explain it" else "Read it to me",
                tint = color,
                modifier = Modifier.size(if (small) 18.dp else 24.dp),
            )
        }
        if (task.voice != null) Text("❤️", fontSize = if (small) 9.sp else 12.sp)
    }
}

/** Today's banner: "No school: Winter break 🎉" on days off, otherwise the next holiday countdown. */
@Composable
private fun DayBanner(day: LocalDate, offReason: String?, modifier: Modifier, events: List<FamilyEvent> = emptyList()) {
    if (offReason == null) {
        HolidayBanner(day, modifier, events)
        return
    }
    FitText(
        if (offReason == "Weekend") "🎉 No school today. It's the weekend!" else "🎉 No school today: $offReason",
        MaterialTheme.typography.labelLarge,
        color = HQ.Pink,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(HQ.Pink.copy(alpha = 0.12f))
            .border(1.dp, HQ.Pink.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

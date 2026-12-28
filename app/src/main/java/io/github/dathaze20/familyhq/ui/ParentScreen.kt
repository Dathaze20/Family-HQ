package io.github.dathaze20.familyhq.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import io.github.dathaze20.familyhq.data.CompletionStatus
import io.github.dathaze20.familyhq.data.Days
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Switch
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.dathaze20.familyhq.data.Proofs
import io.github.dathaze20.familyhq.update.UpdateState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Completion
import io.github.dathaze20.familyhq.data.Family
import io.github.dathaze20.familyhq.data.LedgerEntry
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.Money
import io.github.dathaze20.familyhq.data.Pin
import io.github.dathaze20.familyhq.data.Reward
import io.github.dathaze20.familyhq.data.Role
import io.github.dathaze20.familyhq.data.Routine
import io.github.dathaze20.familyhq.data.Routines
import io.github.dathaze20.familyhq.data.Task
import kotlinx.coroutines.launch

private data class Section(val label: String, val icon: ImageVector, val color: androidx.compose.ui.graphics.Color)

private val sections = listOf(
    Section("Today", Icons.Filled.Dashboard, HQ.Cyan),
    Section("Approve", Icons.Filled.TaskAlt, HQ.Green),
    Section("Wallets", Icons.Filled.AccountBalanceWallet, HQ.Gold),
    Section("Routine", Icons.Filled.WbSunny, HQ.Orange),
    Section("Rewards", Icons.Filled.CardGiftcard, HQ.Pink),
    Section("Family", Icons.Filled.Groups, HQ.Violet),
)

/** Parent controls: a menu at the top left, like the other apps, and one section on screen. */
@Composable
fun ParentScreen(
    vm: AppViewModel,
    me: Member,
    family: Family?,
    members: List<Member>,
    tasks: List<Task>,
    pending: List<Completion>,
    ledger: List<LedgerEntry>,
    rewards: List<Reward>,
    update: UpdateState,
    haptics: Haptics,
) {
    var section by rememberSaveable { mutableIntStateOf(if (pending.isNotEmpty()) 1 else 0) }
    val cheers by vm.cheers.collectAsState()
    CheerCatcher(vm, me, cheers, members, haptics)
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler {
        if (drawer.isOpen) scope.launch { drawer.close() } else vm.go(Screen.Picker)
    }
    val kids = members.filter { it.role == Role.KID }.sortedBy { it.order }

    // Ask once for permission to ping this phone when a kid finishes a job (Android 13 and up).
    val askAlerts = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    val alertContext = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(alertContext, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            askAlerts.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = HQ.Surface, drawerContentColor = HQ.TextPrimary) {
              // Everything fits without scrolling: rows share the height there is, and the rooms
              // sit in one row of tiles.
              BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                val roomsH = minOf(96.dp, maxHeight * 0.14f)
                val headerH = minOf(76.dp, maxHeight * 0.11f)
                val bottomH = minOf(60.dp, maxHeight * 0.09f)
                val rowH = ((maxHeight - roomsH - headerH - bottomH - 40.dp) / sections.size).coerceIn(36.dp, 56.dp)
                Column(Modifier.fillMaxSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(headerH).padding(horizontal = 20.dp)) {
                    Avatar(me.title.ifBlank { me.name }, me.avatar, HQ.profileColor(me.colorIndex), size = minOf(48.dp, headerH - 16.dp), ring = 3.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        FitText(me.title.ifBlank { me.name }, MaterialTheme.typography.titleLarge)
                        FitText(family?.name ?: "", MaterialTheme.typography.bodySmall, color = HQ.TextSecondary)
                    }
                }
                sections.forEachIndexed { i, sec ->
                    val on = section == i
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowH)
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (on) sec.color.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { haptics.tick(); section = i; scope.launch { drawer.close() } }
                            .padding(horizontal = 14.dp),
                    ) {
                        Icon(sec.icon, contentDescription = null, tint = sec.color)
                        Spacer(Modifier.width(14.dp))
                        FitText(sec.label, MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (i == 1 && pending.isNotEmpty()) PendingBadge(pending.size)
                    }
                }
                Spacer(Modifier.weight(1f))
                FitText("FAMILY ROOMS", MaterialTheme.typography.labelSmall, color = HQ.TextSecondary, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
                val here = Screen.Parent(me.id)
                Row(Modifier.fillMaxWidth().height(roomsH).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("🗓️", "Calendar", Screen.Calendar(here, parent = true)),
                        Triple("🧊", "Kitchen", Screen.Kitchen(here, parent = true)),
                        Triple("🎨", "Draw", Screen.Draw(here, parent = true)),
                        Triple("📻", "Walkie", Screen.Walkie(here)),
                    ).forEach { (emoji, label, target) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(HQ.Glass)
                                .clickable { haptics.tick(); vm.go(target) }
                                .padding(4.dp),
                        ) {
                            GlassOrEmoji(emoji, minOf(40.dp, roomsH * 0.45f))
                            FitText(label, MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().height(bottomH).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val hasUpdate = update is UpdateState.Available
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(HQ.Glass).background(if (hasUpdate) HQ.Cyan.copy(alpha = 0.2f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { haptics.tap(); if (hasUpdate) vm.installUpdate() else vm.checkForUpdate(force = true); scope.launch { drawer.close() } },
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = if (hasUpdate) HQ.Cyan else HQ.TextSecondary)
                        Spacer(Modifier.width(6.dp))
                        FitText(if (hasUpdate) "Install update" else "v" + vm.versionName, MaterialTheme.typography.labelLarge)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(HQ.Glass)
                            .clickable { haptics.tick(); vm.go(Screen.Picker) },
                    ) {
                        Icon(Icons.Filled.SwitchAccount, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        FitText("Switch", MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.height(8.dp))
                }
              }
            }
        },
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                IconButton(onClick = { haptics.tick(); scope.launch { drawer.open() } }) {
                    BadgedBox(badge = { if (pending.isNotEmpty()) Badge(containerColor = HQ.Gold, contentColor = HQ.Ground) { Text("${pending.size}") } }) {
                        Icon(Icons.Filled.Menu, contentDescription = "Menu")
                    }
                }
                FitText(
                    sections[section].label,
                    MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                if (pending.isNotEmpty() && section != 1) {
                    // Glows until someone looks, so a waiting kid never gets missed.
                    val glow by androidx.compose.animation.core.rememberInfiniteTransition(label = "approve").animateFloat(
                        0.35f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(800), androidx.compose.animation.core.RepeatMode.Reverse), label = "approveGlow",
                    )
                    Text(
                        "${pending.size} to approve",
                        color = HQ.Ground,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(HQ.Gold.copy(alpha = 0.55f + glow * 0.45f))
                            .border(2.dp, HQ.Gold.copy(alpha = glow), RoundedCornerShape(50))
                            .clickable { haptics.tick(); section = 1 }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Box(Modifier.clickable { haptics.tick(); vm.go(Screen.Picker) }.padding(6.dp)) {
                    Avatar(me.name, me.avatar, HQ.profileColor(me.colorIndex), size = 38.dp, ring = 2.dp)
                }
            }
            when (section) {
                0 -> TodayTab(vm, me, members, kids, tasks, ledger, haptics)
                1 -> ApproveTab(vm, me, family, kids, rewards, pending, haptics) { section = it }
                2 -> WalletsTab(vm, kids, pending, ledger, rewards, haptics)
                3 -> RoutineTab(vm, kids, tasks, haptics)
                4 -> RewardsTab(vm, kids, rewards, ledger, haptics)
                else -> FamilyTab(vm, me, family, haptics)
            }
        }
    }
}

// ---------------- Today ----------------

/**
 * Every kid side by side: how far along each routine is right now, with every step listed.
 * The quick look a parent wants before school.
 */
@Composable
private fun TodayTab(vm: AppViewModel, me: Member, members: List<Member>, kids: List<Member>, tasks: List<Task>, ledger: List<LedgerEntry>, haptics: Haptics) {
    var showGoal by remember { mutableStateOf(false) }
    val (teamGoal, teamProgress) = rememberTeamGoal(vm)
    if (showGoal) TeamGoalDialog(vm, teamGoal, teamProgress, members, me, haptics) { showGoal = false }
    val today by vm.today.collectAsState()
    val completions by vm.todayCompletions.collectAsState()
    val online by vm.online.collectAsState()
    val schoolDay by vm.schoolDay.collectAsState()
    val events by vm.events.collectAsState()
    var routine by rememberSaveable { mutableStateOf(Routine.nowRoutine(java.time.LocalTime.now().hour, 1, schoolDay)) }
    Column(Modifier.fillMaxSize()) {
        // The family goal first: parents log their own jobs here so it isn't only the kids' work.
        if (teamGoal != null) {
            TeamGoalBar(teamGoal, teamProgress, haptics, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), compact = true) { showGoal = true }
        } else {
            TextButton(onClick = { haptics.tap(); showGoal = true }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("🎯 Set a family goal (pizza night, movie night…)") }
        }
        RoutineChips(routine, haptics, Modifier.padding(horizontal = 12.dp)) { routine = it }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
            Column(Modifier.weight(1f)) {
                val reason = if (schoolDay) null else io.github.dathaze20.familyhq.data.SchoolDays.reasonOff(java.time.LocalDate.parse(today), events)
                FitText(if (reason == null) "🏫 School day" else "🎉 No school: $reason", MaterialTheme.typography.labelLarge, color = if (reason == null) HQ.TextPrimary else HQ.Pink)
                FitText(
                    if (online) "✓ Synced live" else "Offline · changes will sync when you're back online",
                    MaterialTheme.typography.labelSmall,
                    color = if (online) HQ.Green else HQ.Gold,
                )
            }
            TextButton(onClick = { haptics.tap(); vm.go(Screen.Calendar(Screen.Parent(vm.currentParentId()), parent = true)) }) { Text("Add a break") }
        }
        if (kids.isEmpty()) {
            EmptyNote("Add the kids from Menu → Family first.")
            return@Column
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            kids.forEach { kid ->
                val color = HQ.profileColor(kid.colorIndex)
                val mine = Routine.tasksFor(kid.id, tasks, routine, schoolDay)
                val done = Routine.doneTaskIds(kid.id, today, completions)
                val waiting = completions.filter { it.kidId == kid.id && it.status == CompletionStatus.PENDING }.map { it.taskId }.toSet()
                val count = mine.count { it.id in done }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp))
                        .background(HQ.Glass)
                        .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .padding(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(kid.name, kid.avatar, color, size = 36.dp, ring = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            FitText(kid.name, MaterialTheme.typography.titleMedium)
                            FitText("$count / ${mine.size} · ${Money.format(Money.balance(ledger, kid.id))}", MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    ProgressBar(if (mine.isEmpty()) 0f else count.toFloat() / mine.size, routineColor(routine), Modifier.fillMaxWidth().height(8.dp))
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(mine, key = { it.id }) { t ->
                            val isDone = t.id in done
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isDone) color.copy(alpha = 0.15f) else HQ.SurfaceRaised)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(t.emoji, fontSize = 18.sp)
                                Spacer(Modifier.width(6.dp))
                                FitText(t.title, MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    when {
                                        t.id in waiting -> "⏳"
                                        isDone -> "✅"
                                        else -> ""
                                    },
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Approve ----------------

@Composable
private fun ApproveTab(
    vm: AppViewModel,
    me: Member,
    family: Family?,
    kids: List<Member>,
    rewards: List<Reward>,
    pending: List<Completion>,
    haptics: Haptics,
    goTo: (Int) -> Unit,
) {
    val party = LocalCelebrate.current
    var bigPhoto by remember { mutableStateOf<ImageBitmap?>(null) }
    bigPhoto?.let { img ->
        AlertDialog(
            onDismissRequest = { bigPhoto = null },
            text = { Image(bitmap = img, contentDescription = "Proof photo", modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))) },
            confirmButton = { TextButton(onClick = { bigPhoto = null }) { Text("Close") } },
        )
    }
    // The getting-started list, like Page Wallpaper's first-run steps. Disappears once all are done.
    val setup = listOf(
        Triple("Add the kids", kids.isNotEmpty(), 5),
        Triple("Set your parent PIN", me.pinHash != null, 5),
        Triple("Set your town for the weather", family?.latitude != null, 5),
        Triple("Pick rewards to save for", rewards.isNotEmpty(), 4),
    )
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (setup.any { !it.second }) {
            item {
                Panel(accent = HQ.Violet) {
                    FitText("GET SET UP · ${setup.count { it.second }} of ${setup.size}", MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    setup.forEach { (label, ok, target) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !ok) { haptics.tap(); goTo(target) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                        ) {
                            Text(if (ok) "✅" else "⬜", fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            FitText(label, MaterialTheme.typography.titleMedium, color = if (ok) HQ.TextSecondary else HQ.TextPrimary, modifier = Modifier.weight(1f))
                            if (!ok) Text("›", color = HQ.Violet, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
        if (pending.isEmpty()) {
            item { EmptyNote("Nothing waiting. When the kids check off a step, it shows up here for you to approve.") }
        } else {
            item {
                GlowButton("Approve all ${pending.size}", HQ.sweep(HQ.Green), haptics) {
                    val total = pending.sumOf { it.cents }
                    vm.approve(pending) {
                        haptics.celebrate()
                        party.huge("+${Money.format(total)}")
                    }
                }
            }
            items(pending.sortedWith(compareBy({ it.date }, { it.kidId })), key = { it.id }) { c ->
                val kid = kids.firstOrNull { it.id == c.kidId }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(HQ.Glass)
                        .padding(12.dp),
                ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.emoji, fontSize = 30.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${kid?.name ?: "Removed profile"} · ${Money.format(c.cents)} · ${c.date}",
                            color = HQ.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = { haptics.error(); vm.reject(c) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Not done", tint = HQ.Red)
                    }
                    IconButton(onClick = {
                        haptics.tap()
                        vm.approve(listOf(c)) { haptics.success(); party.small(if (c.cents > 0) "+${Money.format(c.cents)}" else null) }
                    }) {
                        Icon(Icons.Filled.Check, contentDescription = "Approve", tint = HQ.Green)
                    }
                }
                c.photo?.let { photo ->
                    val img = remember(c.id) { ProofCamera.decode(photo) }
                    if (img != null) {
                        Spacer(Modifier.height(8.dp))
                        Image(
                            bitmap = img,
                            contentDescription = "Proof photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { haptics.tick(); bigPhoto = img },
                        )
                    }
                    val verdict = Proofs.check(c.photoTakenAt ?: 0L, c.photoExifTime)
                    Text(
                        Proofs.label(verdict),
                        color = if (verdict == Proofs.Verdict.TIME_MISMATCH) HQ.Gold else HQ.Green,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                }
            }
        }
    }
}

// ---------------- Wallets ----------------

@Composable
private fun WalletsTab(
    vm: AppViewModel,
    kids: List<Member>,
    pending: List<Completion>,
    ledger: List<LedgerEntry>,
    rewards: List<Reward>,
    haptics: Haptics,
) {
    var entryFor by remember { mutableStateOf<Pair<Member, Boolean>?>(null) } // kid, isSpending
    var historyFor by remember { mutableStateOf<Member?>(null) }
    val context = LocalContext.current
    val allMembers by vm.allMembers.collectAsState()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (kids.isEmpty()) item { EmptyNote("Add the kids from Menu → Family first.") }
        if (ledger.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = { haptics.tap(); shareHistory(context, ledger, allMembers.associate { it.id to it.name }) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Export money history (spreadsheet)") }
            }
        }
        items(kids, key = { it.id }) { kid ->
            val color = HQ.profileColor(kid.colorIndex)
            Panel(accent = color) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(kid.name, kid.avatar, color, size = 52.dp, ring = 3.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(kid.name, style = MaterialTheme.typography.titleLarge)
                        val waiting = Routine.pendingCents(kid.id, pending)
                        if (waiting > 0) Text("${Money.format(waiting)} waiting", color = HQ.Gold, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(Money.format(Money.balance(ledger, kid.id)), style = MaterialTheme.typography.headlineSmall, color = HQ.Green)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { haptics.tap(); entryFor = kid to true }, modifier = Modifier.weight(1f)) { Text("Spent") }
                    OutlinedButton(onClick = { haptics.tap(); entryFor = kid to false }, modifier = Modifier.weight(1f)) { Text("Bonus") }
                }
                val history = Money.history(ledger, kid.id)
                if (history.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    history.take(3).forEach { e ->
                        Row {
                            Text(e.reason, color = HQ.TextSecondary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Money.format(e.cents), color = if (e.cents < 0) HQ.Red else HQ.TextSecondary)
                        }
                    }
                    if (history.size > 3) {
                        TextButton(onClick = { haptics.tick(); historyFor = kid }) { Text("See all ${history.size}") }
                    }
                }
            }
        }
    }

    entryFor?.let { (kid, spending) ->
        val balance = Money.balance(ledger, kid.id)
        LedgerDialog(
            title = if (spending) "${kid.name} spent money" else "Bonus for ${kid.name}",
            reasonHint = if (spending) "What for? (Five Below, park snack…)" else "What for?",
            quickPicks = if (spending) rewards.filter { it.cents <= balance }.sortedBy { it.cents } else emptyList(),
            // Spending can't take a wallet below zero.
            limitCents = if (spending) balance else null,
            onDismiss = { entryFor = null },
        ) { cents, reason ->
            vm.addLedgerEntry(kid.id, if (spending) -cents else cents, reason)
            haptics.success()
            entryFor = null
        }
    }
    historyFor?.let { kid -> HistoryDialog(kid, Money.history(ledger, kid.id)) { historyFor = null } }
}

@Composable
fun HistoryDialog(kid: Member, history: List<LedgerEntry>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${kid.name}'s money") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(history, key = { it.id }) { e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (e.cents < 0) "🛍️" else "⭐", fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.reason, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (e.at > 0) {
                                Text(
                                    java.time.Instant.ofEpochMilli(e.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                                        .format(java.time.format.DateTimeFormatter.ofPattern("EEE MMM d")),
                                    color = HQ.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        Text(Money.format(e.cents), color = if (e.cents < 0) HQ.Red else HQ.Green, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Writes the money history to a spreadsheet file and opens Android's share sheet (Drive, email…). */
private fun shareHistory(context: android.content.Context, ledger: List<LedgerEntry>, names: Map<String, String>) {
    val dir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
    val file = java.io.File(dir, "family-hq-money-${java.time.LocalDate.now()}.csv")
    file.writeText(io.github.dathaze20.familyhq.data.LedgerCsv.build(ledger, names))
    val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(android.content.Intent.EXTRA_STREAM, uri)
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(android.content.Intent.createChooser(send, "Save or send the money history"))
}

@Composable
private fun LedgerDialog(
    title: String,
    reasonHint: String,
    quickPicks: List<Reward>,
    limitCents: Long? = null,
    onDismiss: () -> Unit,
    onSave: (Long, String) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val cents = Money.parse(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (quickPicks.isNotEmpty()) {
                    // One tap fills in a reward they cashed in; the amount can still be changed.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        quickPicks.forEach { r ->
                            Text(
                                "${r.emoji} ${r.title}",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(HQ.SurfaceRaised)
                                    .clickable {
                                        amount = Money.format(r.cents).removePrefix("$")
                                        reason = r.title
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amount, onValueChange = { amount = it.take(9) },
                    label = { Text("Amount, like 5 or 2.50") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(value = reason, onValueChange = { reason = it.take(60) }, label = { Text(reasonHint) }, singleLine = true)
            }
        },
        confirmButton = {
            val tooMuch = limitCents != null && cents != null && cents > limitCents
            TextButton(enabled = cents != null && cents > 0 && !tooMuch && reason.isNotBlank(), onClick = { onSave(cents ?: 0, reason) }) {
                Text(if (tooMuch) "Only ${Money.format(limitCents ?: 0)} left" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------- Routine ----------------

@Composable
private fun RoutineTab(vm: AppViewModel, kids: List<Member>, tasks: List<Task>, haptics: Haptics) {
    var editing by remember { mutableStateOf<Task?>(null) }
    var routine by rememberSaveable { mutableStateOf(Routines.MORNING) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Task?>(null) }
    val list = tasks.filter { it.routine == routine }.sortedBy { it.order }
    val context = LocalContext.current
    var exampleFor by remember { mutableStateOf<Task?>(null) }
    var showExample by remember { mutableStateOf<Task?>(null) }
    var voiceFor by remember { mutableStateOf<Task?>(null) }
    voiceFor?.let { t -> VoiceNoteDialog(vm, t, haptics) { voiceFor = null } }
    val examplePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val t = exampleFor
        exampleFor = null
        if (uri != null && t != null) {
            encodeAvatar(context, uri, side = 560)?.let { vm.setTaskExample(t.id, it); haptics.success() }
        }
    }
    Column(Modifier.fillMaxSize()) {
        RoutineChips(routine, haptics, Modifier.padding(horizontal = 12.dp)) { routine = it }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(
                    when (routine) {
                        Routines.READY -> "A free checklist before leaving. Coat and hat hide by themselves on warm days."
                        Routines.FUN -> "Fun ideas for no-school days, like winter break. Free: no money, nothing to approve."
                        Routines.JOBS -> "Extra paid jobs, any order. Jobs pay up to ${Money.format(list.sumOf { it.cents })} a day."
                        else -> "Pays up to ${Money.format(list.sumOf { it.cents })} a day per kid. Tap 📷 to need a photo."
                    },
                    color = HQ.TextSecondary,
                )
            }
            items(list, key = { it.id }) { t ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(HQ.Glass).padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    // The example picture, or the emoji with a + to add one.
                    val thumb = remember(t.example) { t.example?.let { ProofCamera.decode(it) } }
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HQ.SurfaceRaised)
                            .clickable {
                                haptics.tap()
                                if (t.example != null) showExample = t
                                else { exampleFor = t; examplePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (thumb != null) Image(thumb, contentDescription = "Example", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        else Text(t.emoji, fontSize = 22.sp)
                        if (thumb == null) Text("+", color = HQ.Cyan, fontWeight = FontWeight.Black, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).clickable { haptics.tick(); editing = t }) {
                        FitText(t.title, MaterialTheme.typography.titleMedium)
                        val who = if (t.kidIds.isNotEmpty()) "Only " + kids.filter { it.id in t.kidIds }.joinToString { it.name } else null
                        val whenText = if (t.days != Days.ALL) Days.label(t.days) else null
                        listOfNotNull(who, whenText).takeIf { it.isNotEmpty() }?.let {
                            FitText(it.joinToString(" · "), MaterialTheme.typography.labelSmall, color = HQ.Violet)
                        }
                        FitText(
                            listOfNotNull(
                                if (t.cents > 0) Money.format(t.cents) else null,
                                if (t.example == null && routine != Routines.READY) "tap picture to add an example" else null,
                            ).joinToString(" · "),
                            MaterialTheme.typography.bodySmall,
                            color = if (t.cents > 0) HQ.Green else HQ.TextSecondary,
                        )
                    }
                    IconButton(onClick = { haptics.tick(); voiceFor = t }) {
                        Icon(Icons.Filled.Mic, contentDescription = if (t.voice != null) "Your voice note" else "Record a voice note", tint = if (t.voice != null) HQ.Pink else HQ.Cyan)
                    }
                    if (!Routines.isFree(routine)) {
                        IconButton(onClick = { haptics.tick(); vm.setTaskPhoto(t.id, !t.needsPhoto) }) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = if (t.needsPhoto) "Photo required" else "No photo", tint = if (t.needsPhoto) HQ.Gold else HQ.Outline)
                        }
                    }
                    IconButton(onClick = { haptics.tick(); deleting = t }) { Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = HQ.TextSecondary) }
                }
            }
            item {
                OutlinedButton(onClick = { haptics.tap(); adding = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (routine == Routines.JOBS) "Add a job" else "Add a step")
                }
            }
            if (list.isEmpty()) {
                item {
                    TextButton(onClick = { haptics.tap(); vm.addRoutineStarters(routine) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Add starter steps for ${Routines.shortLabel(routine)}")
                    }
                }
            }
        }
    }

    editing?.let { t ->
        TaskDialog(free = Routines.isFree(routine), kids = kids, initial = t, onDismiss = { editing = null }) { emoji, title, detail, cents, photo, forKids, days ->
            vm.updateTask(t.id, emoji, title, detail, cents, photo, forKids, days)
            haptics.success()
            editing = null
        }
    }
    showExample?.let { t ->
        val img = remember(t.example) { t.example?.let { ProofCamera.decode(it) } }
        AlertDialog(
            onDismissRequest = { showExample = null },
            title = { Text("Example: ${t.title}") },
            text = { if (img != null) Image(img, contentDescription = "Example", modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))) },
            confirmButton = {
                TextButton(onClick = {
                    exampleFor = t
                    showExample = null
                    examplePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("Change") }
            },
            dismissButton = { TextButton(onClick = { vm.setTaskExample(t.id, null); showExample = null }) { Text("Remove", color = HQ.Red) } },
        )
    }
    if (adding) {
        TaskDialog(
            free = Routines.isFree(routine), kids = kids, onDismiss = { adding = false },
            defaultDays = if (routine == Routines.FUN) Days.HOME else Days.ALL,
        ) { emoji, title, detail, cents, photo, forKids, days ->
            vm.addTask(routine, emoji, title, detail, cents, photo, forKids, days)
            haptics.success()
            adding = false
        }
    }
    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Remove \"${t.title}\"?") },
            text = { Text("It disappears for every kid. Money already earned stays.") },
            confirmButton = { TextButton(onClick = { vm.deleteTask(t.id); deleting = null }) { Text("Remove", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun TaskDialog(
    free: Boolean,
    kids: List<Member>,
    initial: Task? = null,
    onDismiss: () -> Unit,
    defaultDays: String = Days.ALL,
    onSave: (String, String, String, Long, Boolean, List<String>, String) -> Unit,
) {
    var days by remember { mutableStateOf(initial?.days ?: defaultDays) }
    var emoji by remember { mutableStateOf(initial?.emoji ?: "⭐") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var detail by remember { mutableStateOf(initial?.detail ?: "") }
    var amount by remember { mutableStateOf(initial?.let { Money.format(it.cents).removePrefix("$") } ?: if (free) "0" else "0.25") }
    var photo by remember { mutableStateOf(initial?.needsPhoto ?: false) }
    // Empty means every kid. Tapping names picks just those kids.
    var forKids by remember { mutableStateOf(initial?.kidIds?.toSet() ?: emptySet()) }
    val cents = Money.parse(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial != null) "Edit" else if (free) "New checklist item" else "New step") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassOrEmoji(emoji, 52.dp, Modifier.align(Alignment.CenterVertically))
                    OutlinedTextField(value = emoji, onValueChange = { emoji = it.take(4) }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.weight(1f))
                    if (!free) {
                        OutlinedTextField(
                            value = amount, onValueChange = { amount = it.take(7) }, label = { Text("Earns") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1.3f),
                        )
                    }
                }
                // Pick the card's picture: any of the glass pictures (or type an emoji above).
                Text("Pick a picture", style = MaterialTheme.typography.labelMedium, color = HQ.TextSecondary)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassArt.choices.forEach { e ->
                        val on = GlassArt.of(emoji) == GlassArt.of(e)
                        Box(
                            Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (on) HQ.Cyan.copy(alpha = 0.3f) else HQ.SurfaceRaised)
                                .border(if (on) 2.dp else 0.dp, if (on) HQ.Cyan else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { GlassOrEmoji(e, 40.dp) }
                    }
                }
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(40) }, label = { Text(if (free) "Item, like Library book" else "Step, like Feed the cat") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                if (!free) {
                    OutlinedTextField(value = detail, onValueChange = { detail = it.take(140) }, label = { Text("How to do it (read aloud)") })
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { photo = !photo }) {
                        Switch(checked = photo, onCheckedChange = { photo = it })
                        Spacer(Modifier.width(10.dp))
                        Text("Needs a photo to finish")
                    }
                }
                Text("WHICH DAYS", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(Days.ALL, Days.SCHOOL, Days.HOME).forEach { d ->
                        val on = d == days
                        Text(
                            Days.label(d),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (on) HQ.Ground else HQ.TextPrimary,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) HQ.Cyan else HQ.SurfaceRaised)
                                .clickable { days = d }.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                if (kids.size > 1) {
                    Text("WHO DOES IT", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        val everyone = forKids.isEmpty()
                        Text(
                            "Everyone",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (everyone) HQ.Ground else HQ.TextPrimary,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (everyone) HQ.Violet else HQ.SurfaceRaised)
                                .clickable { forKids = emptySet() }.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                        kids.forEach { k ->
                            val on = k.id in forKids
                            Text(
                                k.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (on) HQ.Ground else HQ.TextPrimary,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) HQ.profileColor(k.colorIndex) else HQ.SurfaceRaised)
                                    .clickable { forKids = if (on) forKids - k.id else forKids + k.id }.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && cents != null, onClick = {
                onSave(emoji, title, detail, if (free) 0 else cents ?: 0, photo && !free, forKids.toList(), days)
            }) { Text(if (initial != null) "Save" else "Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------- Rewards ----------------

@Composable
private fun RewardsTab(vm: AppViewModel, kids: List<Member>, rewards: List<Reward>, ledger: List<LedgerEntry>, haptics: Haptics) {
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Reward?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(
                "Real things the kids can save for. They see these on their Goal Board with the jobs that get them there.",
                color = HQ.TextSecondary,
            )
        }
        items(rewards.sortedBy { it.cents }, key = { it.id }) { r ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(HQ.Glass).padding(10.dp),
            ) {
                RewardPicture(r, 52.dp, 12.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Money.format(r.cents), color = HQ.Gold, fontWeight = FontWeight.Bold)
                    val savers = kids.filter { it.goalRewardId == r.id }
                    val ready = kids.filter { Money.balance(ledger, it.id) >= r.cents }
                    val note = listOfNotNull(
                        savers.takeIf { it.isNotEmpty() }?.joinToString { it.name }?.let { "Goal for $it" },
                        ready.takeIf { it.isNotEmpty() }?.joinToString { it.name }?.let { "$it can afford it" },
                    ).joinToString(" · ")
                    if (note.isNotEmpty()) Text(note, color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { haptics.tick(); deleting = r }) { Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = HQ.TextSecondary) }
            }
        }
        item {
            OutlinedButton(onClick = { haptics.tap(); adding = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add a reward")
            }
        }
        if (rewards.isEmpty()) {
            item {
                TextButton(onClick = { haptics.tap(); vm.addStarterRewards() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Add starters: park, favorite food, Five Below")
                }
            }
        }
    }

    if (adding) {
        NewRewardDialog(haptics = haptics, onDismiss = { adding = false }) { emoji, title, cents, photo ->
            vm.addReward(emoji, title, cents, photo)
            haptics.success()
            adding = false
        }
    }
    deleting?.let { r ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Remove \"${r.title}\"?") },
            text = { Text("Kids saving for it go back to picking a goal. Their money stays.") },
            confirmButton = { TextButton(onClick = { vm.deleteReward(r.id); deleting = null }) { Text("Remove", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun NewRewardDialog(haptics: Haptics, onDismiss: () -> Unit, onSave: (String, String, Long, String?) -> Unit) {
    val context = LocalContext.current
    var emoji by remember { mutableStateOf("🎁") }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    val cents = Money.parse(amount)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) encodeAvatar(context, uri, side = 480)?.let { photo = it }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New reward") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.clickable {
                    haptics.tap()
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    RewardPicture(Reward("new", title, emoji.ifBlank { "🎁" }, 0, photo, 0), 96.dp, 20.dp)
                }
                Text("Tap to add a real photo of it", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(30) }, label = { Text("What is it? (Park trip)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = emoji, onValueChange = { emoji = it.take(4) }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = amount, onValueChange = { amount = it.take(7) }, label = { Text("Costs") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1.4f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && cents != null && cents > 0, onClick = { onSave(emoji, title, cents ?: 0, photo) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------- Family ----------------

@Composable
private fun FamilyTab(vm: AppViewModel, me: Member, family: Family?, haptics: Haptics) {
    val activity = LocalContext.current as Activity
    val everyone by vm.allMembers.collectAsState()
    val members = everyone.filter { !it.archived }
    val archived = everyone.filter { it.archived }
    var removingParent by remember { mutableStateOf<Member?>(null) }
    var archiving by remember { mutableStateOf<Member?>(null) }
    var newCode by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Member?>(null) }
    var addingKid by remember { mutableStateOf(false) }
    var addingParent by remember { mutableStateOf(false) }
    var settingPin by remember { mutableStateOf(false) }
    var pinFirst by remember { mutableStateOf<String?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel(accent = HQ.Cyan) {
                Text("FAMILY CODE", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                Text(family?.joinCode ?: "------", style = MaterialTheme.typography.displaySmall, color = HQ.Cyan, letterSpacing = 6.sp)
                Text("The other parent signs in on their phone and enters this code to join.", color = HQ.TextSecondary)
                TextButton(onClick = { haptics.tap(); newCode = true }) { Text("Make a new code") }
            }
        }
        item {
            var place by remember(family?.place) { mutableStateOf("") }
            Panel(accent = HQ.Cyan) {
                Text("WEATHER PLACE", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                Text(family?.place ?: "Not set yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = place, onValueChange = { place = it.take(40) }, label = { Text("Town or ZIP code") }, singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(enabled = place.isNotBlank(), onClick = { haptics.tap(); vm.setPlace(place); place = "" }) { Text("Set") }
                }
            }
        }
        item { Text("Profiles", style = MaterialTheme.typography.titleLarge) }
        items(members.sortedWith(compareBy({ it.role != Role.KID }, { it.order })), key = { it.id }) { m ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(HQ.Glass).padding(12.dp),
            ) {
                Avatar(m.name, m.avatar, HQ.profileColor(m.colorIndex), size = 48.dp, ring = 3.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (m.role == Role.KID) "Kid" else if (m.pinHash != null) "Parent · PIN set" else "Parent · no PIN yet",
                        color = HQ.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (m.role == Role.PARENT && m.id != me.id) {
                    TextButton(onClick = { haptics.tick(); removingParent = m }) { Text("Remove", color = HQ.Red) }
                }
                IconButton(onClick = { haptics.tick(); editing = m }) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
            }
        }
        if (archived.isNotEmpty()) {
            item { Text("Removed profiles", style = MaterialTheme.typography.titleMedium, color = HQ.TextSecondary) }
            items(archived, key = { "a" + it.id }) { m ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(HQ.Glass).padding(12.dp),
                ) {
                    Avatar(m.name, m.avatar, HQ.Outline, size = 40.dp, ring = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    FitText("${m.name} · money kept", MaterialTheme.typography.titleMedium, color = HQ.TextSecondary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { haptics.success(); vm.archiveMember(m.id, false) }) { Text("Restore") }
                }
            }
        }
        item {
            OutlinedButton(onClick = { haptics.tap(); addingKid = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add a kid")
            }
        }
        item {
            OutlinedButton(onClick = { haptics.tap(); addingParent = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add a parent who shares this phone")
            }
        }
        item {
            OutlinedButton(onClick = { haptics.tap(); pinFirst = null; settingPin = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (me.pinHash == null) "Set my parent PIN" else "Change my parent PIN")
            }
        }
        item {
            OutlinedButton(onClick = { haptics.tap(); vm.checkForUpdate(force = true) }, modifier = Modifier.fillMaxWidth()) {
                Text("Check for updates · v${vm.versionName}")
            }
        }
        item {
            TextButton(onClick = { vm.signOut(activity) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = HQ.TextSecondary)
                Spacer(Modifier.width(8.dp))
                Text("Sign out of this phone", color = HQ.TextSecondary)
            }
        }
    }

    if (addingParent) {
        var newTitle = ""
        MemberDialog(
            title = "Add a parent on this phone",
            initial = null,
            nextColor = members.size,
            haptics = haptics,
            onDismiss = { addingParent = false },
            onDelete = null,
            asParent = true,
            onTitle = { newTitle = it },
        ) { name, color, avatar ->
            vm.addParent(name, color, avatar, newTitle)
            addingParent = false
        }
    }
    if (addingKid) {
        MemberDialog(title = "Add a kid", initial = null, nextColor = members.size, haptics = haptics, onDismiss = { addingKid = false }, onDelete = null) { name, color, avatar ->
            vm.addKid(name, color, avatar)
            addingKid = false
        }
    }
    editing?.let { m ->
        MemberDialog(
            title = "Edit ${m.name}",
            initial = m,
            nextColor = m.colorIndex,
            haptics = haptics,
            onDismiss = { editing = null },
            onDelete = if (m.role == Role.KID) ({ archiving = m; editing = null }) else null,
            onTitle = { vm.setTitle(m.id, it) },
        ) { name, color, avatar ->
            vm.updateMember(m.id, name, color, avatar)
            editing = null
        }
    }
    archiving?.let { m ->
        AlertDialog(
            onDismissRequest = { archiving = null },
            title = { Text("Remove ${m.name}?") },
            text = { Text("Their circle disappears, but their money and history are kept. You can restore them any time from Family.") },
            confirmButton = { TextButton(onClick = { vm.archiveMember(m.id); archiving = null }) { Text("Remove", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { archiving = null }) { Text("Keep") } },
        )
    }
    removingParent?.let { m ->
        AlertDialog(
            onDismissRequest = { removingParent = null },
            title = { Text("Remove ${m.name}'s access?") },
            text = { Text("They won't see the family anymore on their phone, and the family code changes so it can't be reused.") },
            confirmButton = { TextButton(onClick = { vm.removeParent(m.id); removingParent = null }) { Text("Remove", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { removingParent = null }) { Text("Cancel") } },
        )
    }
    if (newCode) {
        AlertDialog(
            onDismissRequest = { newCode = false },
            title = { Text("Make a new family code?") },
            text = { Text("The old code stops working right away. Parents already in the family stay in.") },
            confirmButton = { TextButton(onClick = { vm.newJoinCode(); newCode = false }) { Text("New code") } },
            dismissButton = { TextButton(onClick = { newCode = false }) { Text("Cancel") } },
        )
    }
    if (settingPin) {
        PinPadDialog(
            title = if (pinFirst == null) "New 4-digit PIN" else "Type it again",
            accent = HQ.profileColor(me.colorIndex),
            haptics = haptics,
            onDismiss = { settingPin = false },
        ) { pin ->
            val first = pinFirst
            when {
                !Pin.isValid(pin) -> false
                first == null -> { pinFirst = pin; true }
                first == pin -> { vm.setPin(me.id, pin); haptics.success(); settingPin = false; true }
                else -> { pinFirst = null; false }
            }
        }
    }
}

@Composable
private fun MemberDialog(
    title: String,
    initial: Member?,
    nextColor: Int,
    haptics: Haptics,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
    asParent: Boolean = initial?.role == Role.PARENT,
    onTitle: ((String) -> Unit)? = null,
    onSave: (String, Int, String?) -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var parentTitle by remember { mutableStateOf(initial?.title ?: "") }
    var color by remember { mutableIntStateOf(nextColor.mod(HQ.ProfileColors.size)) }
    var avatar by remember { mutableStateOf(initial?.avatar) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) encodeAvatar(context, uri)?.let { avatar = it }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.clickable {
                    haptics.tap()
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Avatar(name.ifBlank { "?" }, avatar, HQ.profileColor(color), size = 96.dp)
                }
                if (asParent) {
                    // What shows under the circle: Mom, Dad, or anything else.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Mom", "Dad", "Parent").forEach { t ->
                            val on = parentTitle.ifBlank { "Parent" } == t
                            Text(
                                t,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (on) HQ.Ground else HQ.TextPrimary,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) HQ.Violet else HQ.SurfaceRaised)
                                    .clickable { haptics.tick(); parentTitle = if (t == "Parent") "" else t }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
                Text("Tap the circle for a photo, or pick a character:", color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall)
                EmojiAvatarPicker(HQ.profileColor(color), avatar, haptics) { avatar = it }
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(20) }, label = { Text("Name") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HQ.ProfileColors.forEachIndexed { i, c ->
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (i == color) 3.dp else 0.dp, HQ.TextPrimary, CircleShape)
                                .clickable { haptics.tick(); color = i },
                        )
                    }
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Remove this profile (money is kept)", color = HQ.Red) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                haptics.success()
                if (asParent && parentTitle != (initial?.title ?: "")) onTitle?.invoke(parentTitle)
                onSave(name, color, avatar)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, color = HQ.TextSecondary, modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp))
}


/** Record, replay or remove a parent's own voice explaining a step. */
@Composable
private fun VoiceNoteDialog(vm: AppViewModel, task: Task, haptics: Haptics, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val voice = LocalVoice.current ?: return
    var recording by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var clip by remember { mutableStateOf(task.voice) }
    var note by remember { mutableStateOf<String?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { if (voice.start()) { recording = true; seconds = 0 } else note = "The microphone didn't start. Try again." }
        else note = "Family HQ needs the microphone to record your voice."
    }
    androidx.compose.runtime.LaunchedEffect(recording) {
        while (recording) {
            kotlinx.coroutines.delay(1000)
            seconds++
            if (seconds * 1000 >= VoiceNote.MAX_MS) {
                recording = false
                clip = voice.stop() ?: clip
            }
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (voice.recording) voice.stop(); voice.stopPlaying() } }
    AlertDialog(
        onDismissRequest = { if (!recording) onDismiss() },
        title = { FitText("${task.emoji} Your voice for \"${task.title}\"", MaterialTheme.typography.titleLarge, maxLines = 2) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Up to 15 seconds. The kids hear it when they tap the speaker on this step. It stays private to your family's phones.",
                    color = HQ.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Box(
                    Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(if (recording) HQ.Red else HQ.Pink.copy(alpha = 0.2f))
                        .border(2.dp, HQ.Pink, CircleShape)
                        .clickable {
                            haptics.tap()
                            if (recording) {
                                recording = false
                                val got = voice.stop()
                                if (got != null) { clip = got; haptics.success() } else note = "Too short. Hold on a little longer next time."
                            } else {
                                note = null
                                if (androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
                                    android.content.pm.PackageManager.PERMISSION_GRANTED
                                ) {
                                    if (voice.start()) { recording = true; seconds = 0 } else note = "The microphone didn't start. Try again."
                                } else {
                                    permission.launch(android.Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (recording) "■" else "🎙️", fontSize = 40.sp, color = HQ.TextPrimary)
                }
                Text(
                    if (recording) "Recording… ${seconds}s · tap to stop" else if (clip != null) "Tap to record again" else "Tap to record",
                    fontWeight = FontWeight.Bold,
                )
                note?.let { Text(it, color = HQ.Gold, style = MaterialTheme.typography.bodySmall) }
                if (clip != null && !recording) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { haptics.tick(); clip?.let { voice.play(it) } }) { Text("▶ Play") }
                        OutlinedButton(onClick = { haptics.tick(); voice.stopPlaying(); clip = null }) { Text("Remove") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !recording, onClick = {
                if (clip != task.voice) vm.setTaskVoice(task.id, clip)
                haptics.success()
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(enabled = !recording, onClick = onDismiss) { Text("Cancel") } },
    )
}


/** A bright gold count of jobs waiting for approval. */
@Composable
private fun PendingBadge(n: Int) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(HQ.Gold).padding(horizontal = 9.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) { Text("$n", color = HQ.Ground, fontWeight = FontWeight.Black) }
}

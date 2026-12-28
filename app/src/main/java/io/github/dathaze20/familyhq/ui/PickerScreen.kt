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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.dathaze20.familyhq.data.Member
import io.github.dathaze20.familyhq.data.Pin
import io.github.dathaze20.familyhq.data.Role
import java.time.LocalDate
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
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
    val familyEvents by vm.events.collectAsState()
    var showGoal by remember { mutableStateOf(false) }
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
                // Weather lives in the glass ball up top; the kitchen is parents-only. The family goal goes here.
                { mm -> Tile("🎁", "Family goal", null, HQ.Pink, haptics, mm) { showGoal = true } },
                { mm -> Tile("🎨", "Draw", null, HQ.Pink, haptics, mm) { vm.go(Screen.Draw(Screen.Picker, parent = false)) } },
                { mm -> Tile("📻", "Walkie", null, HQ.Orange, haptics, mm) { vm.go(Screen.Walkie(Screen.Picker)) } },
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
                    HolidayBanner(LocalDate.parse(today), events = familyEvents)
                    Spacer(Modifier.height(10.dp))
                    FitText(familyName.uppercase(), MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                }
                val (teamGoal, teamProgress) = rememberTeamGoal(vm)
                GoalReachedCheer(teamProgress?.reached == true, haptics)
                if (teamGoal != null) {
                    Spacer(Modifier.height(8.dp))
                    TeamGoalBar(teamGoal, teamProgress, haptics, compact = short) { showGoal = true }
                }
                Spacer(Modifier.height(4.dp))
                // Nova stands head to feet above the circles and takes about a third of the room
                // that's left, so big text or a small phone shrinks Nova before anything scrolls.
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // Everyone must fit, so the circles are planned first and Nova gets what's left.
                // A circle's height is its glow, light pad, name and title line, and those last two
                // grow with the phone's text size, so they are measured with the real font scale.
                val n = ordered.size.coerceAtLeast(1)
                val cols = if (wide) n else minOf(n, if (n > 4) 3 else 2)
                val rows = (n + cols - 1) / cols
                // Measure the name line for real at this phone's text size instead of guessing:
                // glow ring (12) + light pad (12) + gap (2) + one line of name.
                val measurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val nameStyle = MaterialTheme.typography.titleMedium
                val nameH = remember(nameStyle, density) { with(density) { measurer.measure("Ag", nameStyle).size.height.toDp() } }
                val labelRoom = 26.dp + nameH
                val gap = if (short) 10.dp else 18.dp
                val wanted = if (n <= 2) 150.dp else if (n <= 4) 112.dp else 96.dp
                val byWidth = (maxWidth - gap * (cols - 1)) / cols - 16.dp
                val circlesFor = { size: androidx.compose.ui.unit.Dp -> (size + labelRoom) * rows + gap * (rows - 1) }
                // Nova takes up to 40% of the space, but never so much that circles drop below 72dp.
                val minCircle = minOf(72.dp, byWidth)
                val novaRoom = minOf(maxHeight * 0.40f, 240.dp, maxHeight - circlesFor(minCircle) - 8.dp)
                val showNova = !short && novaRoom >= 90.dp
                val novaH = if (showNova) novaRoom else 0.dp
                val greetRoom = if (showNova) novaH else nameH * 1.6f + 8.dp
                val fit = minOf(wanted, byWidth, (maxHeight - greetRoom - gap * (rows - 1) - 8.dp) / rows - labelRoom).coerceAtLeast(40.dp)
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!showNova) {
                    FitText(greeting() + ". Who's here?", MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, maxLines = 1)
                } else {
                    // Poke Nova: his bubble answers for a moment, then goes back to the greeting.
                    var said by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(said) { if (said != null) { kotlinx.coroutines.delay(2500); said = null } }
                    NovaSays(novaGreeting(), said ?: (greeting() + "! Who's here?"), novaH, talking = said != null, onTap = { part -> haptics.tap(); said = novaLine(part) })
                }
                // Rows built by hand: unlike a flow layout, nothing is ever left out for lack of room.
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ordered.chunked(cols).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { m -> ProfileCircle(m, fit, haptics) { pick(m) } }
                        }
                    }
                }
                }
                }
                // Signed in as a parent of this family but no circle of their own: offer to put it back,
                // or nobody could get into the parent area at all.
                val myUid by vm.uid.collectAsState()
                val everyone by vm.allMembers.collectAsState()
                val fam by vm.family.collectAsState()
                val myCircle = everyone.firstOrNull { it.id == myUid }
                val missing = myCircle == null || myCircle.archived || myCircle.role != Role.PARENT
                val isParentHere = myUid != null && fam?.parentUids?.contains(myUid) == true
                if (myUid != null && everyone.isNotEmpty() && (missing || members.none { it.role == Role.PARENT })) {
                    Spacer(Modifier.height(6.dp))
                    // Say plainly which account this phone uses, so a wrong sign-in is easy to spot.
                    FitText(
                        "No parent circle for " + vm.myEmail().ifEmpty { "this account" },
                        MaterialTheme.typography.bodySmall, color = HQ.TextSecondary, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    when {
                        isParentHere -> GlowButton("👋 I'm a parent: bring back my circle", HQ.sweep(HQ.Pink), haptics, height = 56.dp) {
                            vm.restoreMyCircle()
                        }
                        !fam?.joinCode.isNullOrEmpty() -> GlowButton("👋 I'm a parent: rejoin " + familyName.ifBlank { "the family" }, HQ.sweep(HQ.Pink), haptics, height = 56.dp) {
                            vm.joinFamily(fam?.joinCode ?: "")
                        }
                        else -> FitText(
                            "This account isn't a parent here. Sign in with the parent Google account.",
                            MaterialTheme.typography.bodySmall, color = HQ.Gold, textAlign = TextAlign.Center, maxLines = 2,
                        )
                    }
                }
                if (members.none { it.role == Role.KID }) {
                    Spacer(Modifier.height(16.dp))
                    FitText("Tap your circle, then Menu → Family to add the kids.", MaterialTheme.typography.bodyMedium, color = HQ.TextSecondary, textAlign = TextAlign.Center, maxLines = 2)
                }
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

    if (showGoal) {
        val (g, p) = rememberTeamGoal(vm)
        TeamGoalDialog(vm, g, p, members, null, haptics) { showGoal = false }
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
    // Everyone floats a little, each on their own beat, over a pad of light in their color.
    val float by androidx.compose.animation.core.rememberInfiniteTransition(label = "float").animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1700 + (m.colorIndex.mod(4)) * 230),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "floatY",
    )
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
        val c = HQ.profileColor(m.colorIndex)
        // A soft glow in each person's own color behind their circle.
        Box(
            Modifier
                .size(size + 12.dp)
                .graphicsLayer { translationY = -float * 6.dp.toPx() }
                .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(c.copy(alpha = 0.45f), androidx.compose.ui.graphics.Color.Transparent))),
            contentAlignment = Alignment.Center,
        ) {
            Avatar(if (m.role == Role.PARENT) m.title.ifBlank { "Parent" } else m.name, m.avatar, c, size = size, ring = if (size < 80.dp) 3.dp else 4.dp, holo = true)
            if (m.role == Role.PARENT) {
                Text("🔒", fontSize = (size.value * 0.18f).coerceAtLeast(12f).sp, modifier = Modifier.align(Alignment.BottomEnd))
            }
        }
        HoverPad(c, size * 0.8f)
        Spacer(Modifier.height(2.dp))
        // Parents go by Mom or Dad here (kids shouldn't see first names on the parent circles);
        // until a title is picked, the circle just says Parent.
        FitText(if (m.role == Role.PARENT) m.title.ifBlank { "Parent" } else m.name, MaterialTheme.typography.titleMedium, color = c)
    }
}

fun greeting(): String = when (LocalTime.now().hour) {
    in 4..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

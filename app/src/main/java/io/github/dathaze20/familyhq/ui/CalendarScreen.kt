package io.github.dathaze20.familyhq.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dathaze20.familyhq.data.Calendar
import io.github.dathaze20.familyhq.data.EventKind
import io.github.dathaze20.familyhq.data.FamilyEvent
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private fun kindColor(k: EventKind) = when (k) {
    EventKind.APPOINTMENT -> HQ.Cyan
    EventKind.SCHOOL -> HQ.Violet
    EventKind.DAY_OFF -> HQ.Green
    EventKind.FAMILY -> HQ.Pink
    EventKind.HOLIDAY -> HQ.Gold
    EventKind.BIRTHDAY -> HQ.Orange
    EventKind.PHONE -> Color(0xFF60A5FA)
}

private fun kindLabel(k: EventKind) = when (k) {
    EventKind.APPOINTMENT -> "Appointment"
    EventKind.SCHOOL -> "School"
    EventKind.DAY_OFF -> "Day off"
    EventKind.FAMILY -> "Family"
    EventKind.HOLIDAY -> "Holiday"
    EventKind.BIRTHDAY -> "Birthday"
    EventKind.PHONE -> "From the phone's calendar"
}

private fun kindEmoji(k: EventKind) = when (k) {
    EventKind.APPOINTMENT -> "🩺"
    EventKind.SCHOOL -> "🏫"
    EventKind.DAY_OFF -> "🎉"
    EventKind.BIRTHDAY -> "🎂"
    else -> "📅"
}

/**
 * The family calendar, as a calendar: the whole month fills the screen and each day shows its
 * pictures. Tap a day to see what's on it. Holidays fill in by themselves, birthdays come back
 * every year, and a parent can also show their own phone calendar (Samsung, Google) in it.
 * Swipe left or right to change months.
 */
@Composable
fun CalendarScreen(vm: AppViewModel, events: List<FamilyEvent>, today: String, back: Screen, parent: Boolean, haptics: Haptics) {
    BackHandler { vm.go(back) }
    val day = LocalDate.parse(today)
    val phone by vm.phoneEvents.collectAsState()
    var month by remember { mutableStateOf(day.withDayOfMonth(1)) }
    var openDay by remember { mutableStateOf<LocalDate?>(null) }
    var adding by remember { mutableStateOf<LocalDate?>(null) }
    var removing by remember { mutableStateOf<FamilyEvent?>(null) }
    var phoneSetup by remember { mutableStateOf(false) }
    val all = remember(events, phone, today) { Calendar.withoutDuplicates(Calendar.merged(events + phone, day)) }
    LaunchedEffect(month) { vm.loadPhoneEvents(month) }

    fun go(by: Long) {
        haptics.tick()
        month = month.plusMonths(by)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 10.dp)) {
        RoomHeader("Calendar", haptics, { vm.go(back) }) {
            if (parent) {
                IconButton(onClick = { haptics.tap(); phoneSetup = true }) {
                    Icon(Icons.Filled.PhoneAndroid, contentDescription = "Show my phone's calendar", tint = Color(0xFF60A5FA))
                }
                IconButton(onClick = { haptics.tap(); adding = day }) { Icon(Icons.Filled.Add, contentDescription = "Add to calendar", tint = HQ.Cyan) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { go(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Last month") }
            Text(
                month.month.getDisplayName(TextStyle.FULL, Locale.US) + " " + month.year,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clickable { haptics.tick(); month = day.withDayOfMonth(1) },
            )
            IconButton(onClick = { go(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month") }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEachIndexed { i, d ->
                Text(
                    d,
                    color = if (i == 0 || i == 6) HQ.Pink.copy(alpha = 0.8f) else HQ.TextSecondary,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // Kids get the two days that matter most as big readable cards. The month below is
        // pictures only for them, so nothing gets cut off; tap a day for its card.
        if (!parent) {
            Row(Modifier.fillMaxWidth().weight(0.36f).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayCard("TODAY", day, Calendar.on(all, day), HQ.Cyan, haptics, Modifier.weight(1f).fillMaxHeight()) { openDay = day }
                val tmr = day.plusDays(1)
                DayCard(
                    "TOMORROW · " + tmr.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US).uppercase(),
                    tmr, Calendar.on(all, tmr), HQ.Violet, haptics, Modifier.weight(1f).fillMaxHeight(),
                ) { openDay = tmr }
            }
        }
        // The month fills the rest of the screen. Each day shows its picture (and, for parents, its words).
        // Swipe to change months; tap a day for its card.
        AnimatedContent(
            targetState = month,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally { if (forward) it else -it } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it else it } + fadeOut())
            },
            label = "month",
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onHorizontalDrag = { _, amount -> dx += amount },
                        onDragEnd = { if (dx < -120) go(1) else if (dx > 120) go(-1) },
                    )
                },
        ) { m ->
            Column(Modifier.fillMaxSize().padding(bottom = 6.dp)) {
                Calendar.monthGrid(m).forEach { week ->
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        week.forEach { d ->
                            Box(Modifier.weight(1f).fillMaxHeight().padding(2.dp)) {
                                if (d != null) DayCell(d, Calendar.on(all, d), d == day, haptics, words = parent) { openDay = d }
                            }
                        }
                    }
                }
            }
        }
    }

    openDay?.let { d ->
        AlertDialog(
            onDismissRequest = { openDay = null },
            text = {
                DayPanel(
                    d = d,
                    today = day,
                    items = Calendar.on(all, d),
                    parent = parent,
                    haptics = haptics,
                    onAdd = { openDay = null; adding = d },
                    onRemove = { removing = it },
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                )
            },
            confirmButton = { TextButton(onClick = { openDay = null }) { Text("Close") } },
        )
    }
    adding?.let { start ->
        EventDialog(start, haptics, onDismiss = { adding = null }) { title, date, time, emoji, kind, until ->
            vm.addEvent(title, date, time, emoji, kind, until)
            haptics.success()
            adding = null
        }
    }
    removing?.let { e ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove \"${e.title}\"?") },
            text = { if (e.kind == EventKind.BIRTHDAY) Text("It comes off every year.") },
            confirmButton = { TextButton(onClick = { vm.deleteEvent(Calendar.baseId(e.id)); removing = null }) { Text("Remove", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Keep") } },
        )
    }
    if (phoneSetup) PhoneCalendarDialog(vm, haptics) { phoneSetup = false }
}

@Composable
private fun DayCell(d: LocalDate, items: List<FamilyEvent>, isToday: Boolean, haptics: Haptics, words: Boolean = true, onOpen: () -> Unit) {
    val main = items.firstOrNull()
    val tint = main?.let { kindColor(it.kind) }
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    isToday -> HQ.Cyan.copy(alpha = 0.22f)
                    tint != null -> tint.copy(alpha = 0.18f)
                    else -> HQ.Surface.copy(alpha = 0.55f)
                },
            )
            .border(
                if (isToday) 2.dp else if (tint != null) 1.dp else 0.dp,
                if (isToday) HQ.Cyan else tint?.copy(alpha = 0.7f) ?: Color.Transparent,
                RoundedCornerShape(10.dp),
            )
            .clickable { haptics.tick(); onOpen() }
            .padding(horizontal = 2.dp, vertical = 3.dp),
    ) {
        // Sized from the real cell: the picture from its width, how many names fit from its height.
        val w = maxWidth.value
        val h = maxHeight.value
        val emojiSp = (w * 0.5f).coerceIn(14f, 30f)
        val wordSp = (w * 0.17f).coerceIn(8.5f, 12f)
        val roomForWords = h - 18f - emojiSp * 1.2f
        val lines = (roomForWords / (wordSp * 1.25f)).toInt().coerceIn(0, 6)
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
            Text(
                "${d.dayOfMonth}",
                fontWeight = if (isToday) FontWeight.Black else FontWeight.Bold,
                color = if (isToday) HQ.Cyan else HQ.TextPrimary,
                fontSize = 14.sp,
                lineHeight = 16.sp,
            )
            if (main != null && !words) {
                // Pictures only: up to two, as big as the cell allows.
                val pics = items.take(if (h > w * 1.6f) 2 else 1)
                val pic = minOf(w * 0.72f, (h - 20f) / pics.size).coerceAtLeast(14f)
                pics.forEach { e -> GlassOrEmoji(e.emoji, pic.dp) }
            } else if (main != null) {
                Text(main.emoji, fontSize = emojiSp.sp, lineHeight = (emojiSp * 1.15f).sp)
                if (lines > 0) {
                    // The words: as many names as fit, each in its own color.
                    var used = 0
                    items.forEach { e ->
                        val left = lines - used
                        if (left <= 0) return@forEach
                        val n = if (e == main) minOf(2, left) else 1
                        Text(
                            e.title,
                            fontSize = wordSp.sp,
                            lineHeight = (wordSp * 1.2f).sp,
                            fontWeight = FontWeight.Bold,
                            color = if (e == main) HQ.TextPrimary else kindColor(e.kind),
                            textAlign = TextAlign.Center,
                            maxLines = n,
                            overflow = TextOverflow.Ellipsis,
                        )
                        used += n
                    }
                    val hidden = items.size - items.size.coerceAtMost(lines)
                    if (hidden > 0 && used >= lines) {
                        Text("+$hidden", fontSize = wordSp.sp, color = HQ.TextSecondary)
                    }
                }
            }
        }
    }
}

/** The day under the month: everything on it, big and clear, with Add for parents. */
@Composable
private fun DayPanel(
    d: LocalDate,
    today: LocalDate,
    items: List<FamilyEvent>,
    parent: Boolean,
    haptics: Haptics,
    onAdd: () -> Unit,
    onRemove: (FamilyEvent) -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Column(Modifier.weight(1f)) {
                val label = Calendar.whenLabel(d.toString(), today)
                FitText(
                    (if (label == "Today" || label == "Tomorrow") "$label · " else "") +
                        d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US) + ", " + d.month.getDisplayName(TextStyle.SHORT, Locale.US) + " " + d.dayOfMonth,
                    MaterialTheme.typography.titleMedium,
                    color = if (d == today) HQ.Cyan else HQ.TextPrimary,
                )
            }
            if (parent) TextButton(onClick = { haptics.tap(); onAdd() }) { Text("+ Add") }
        }
        if (items.isEmpty()) {
            Text("Nothing on this day.", color = HQ.TextSecondary, modifier = Modifier.padding(4.dp))
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { e ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(kindColor(e.kind).copy(alpha = 0.15f))
                            .border(1.dp, kindColor(e.kind).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(e.emoji, fontSize = 28.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            FitText(e.title, MaterialTheme.typography.titleMedium)
                            FitText(
                                listOf(
                                    e.time,
                                    if (e.until.isNotEmpty()) "until " + LocalDate.parse(e.until).let { it.month.getDisplayName(TextStyle.SHORT, Locale.US) + " " + it.dayOfMonth } else "",
                                    kindLabel(e.kind),
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                MaterialTheme.typography.bodySmall,
                                color = kindColor(e.kind),
                            )
                        }
                        if (parent && e.kind != EventKind.HOLIDAY && e.kind != EventKind.PHONE) {
                            IconButton(onClick = { haptics.tick(); onRemove(e) }) { Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = HQ.TextSecondary) }
                        }
                    }
                }
            }
        }
    }
}

/** Pick which of the phone's own calendars show in Family HQ. Only on this phone. */
@Composable
private fun PhoneCalendarDialog(vm: AppViewModel, haptics: Haptics, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(PhoneCalendar.allowed(context)) }
    val chosen by vm.phoneCalendarIds.collectAsState()
    var cals by remember { mutableStateOf(PhoneCalendar.calendars(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        allowed = ok
        if (ok) cals = PhoneCalendar.calendars(context)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📱 Your phone's calendar") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Show events from your Samsung or Google calendar here, like the school calendar you already keep. " +
                        "Nothing is copied or uploaded. It shows only on this phone.",
                    color = HQ.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (!allowed) {
                    TextButton(onClick = { haptics.tap(); ask.launch(android.Manifest.permission.READ_CALENDAR) }) { Text("Allow calendar access") }
                } else if (cals.isEmpty()) {
                    Text("No calendars found on this phone.", color = HQ.TextSecondary)
                } else {
                    cals.forEach { c ->
                        val on = c.id in chosen
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { haptics.tick(); vm.setPhoneCalendars(if (on) chosen - c.id else chosen + c.id) }
                                .padding(vertical = 2.dp),
                        ) {
                            Checkbox(checked = on, onCheckedChange = { vm.setPhoneCalendars(if (on) chosen - c.id else chosen + c.id) }, colors = CheckboxDefaults.colors(checkedColor = Color(c.color)))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (c.account.isNotBlank()) Text(c.account, color = HQ.TextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun EventDialog(start: LocalDate, haptics: Haptics, onDismiss: () -> Unit, onSave: (String, String, String, String, EventKind, String) -> Unit) {
    var until by remember { mutableStateOf<LocalDate?>(null) }
    var title by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📅") }
    var emojiTouched by remember { mutableStateOf(false) }
    var time by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(start) }
    var kind by remember { mutableStateOf(EventKind.FAMILY) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to calendar") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(EventKind.BIRTHDAY, EventKind.SCHOOL, EventKind.DAY_OFF, EventKind.APPOINTMENT, EventKind.FAMILY).forEach { k ->
                        Text(
                            kindEmoji(k) + " " + kindLabel(k),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (k == kind) HQ.Ground else kindColor(k),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (k == kind) kindColor(k) else HQ.SurfaceRaised)
                                .clickable {
                                    haptics.tick()
                                    kind = k
                                    if (!emojiTouched) emoji = kindEmoji(k)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(40)
                        if (!emojiTouched) emoji = io.github.dathaze20.familyhq.data.EventEmoji.guess(it).takeIf { e -> e != "📌" } ?: kindEmoji(kind)
                    },
                    label = { Text(if (kind == EventKind.BIRTHDAY) "Whose? (Robin's birthday)" else "What? (Pajama day, dentist)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { haptics.tick(); date = date.minusDays(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Earlier") }
                    Text(
                        date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US) + " " + date.month.getDisplayName(TextStyle.SHORT, Locale.US) + " " + date.dayOfMonth + ", " + date.year,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { haptics.tick(); date = date.plusDays(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Later") }
                }
                if (kind == EventKind.BIRTHDAY) {
                    Text("🎂 Shows every year on this day, with a banner the day before.", color = HQ.Orange, style = MaterialTheme.typography.bodySmall)
                }
                if (kind == EventKind.DAY_OFF) {
                    // A whole break, like winter break: every day in it is a no-school day.
                    Text("LAST DAY OFF", style = MaterialTheme.typography.labelSmall, color = HQ.TextSecondary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { haptics.tick(); until = (until ?: date).minusDays(1).let { if (it.isBefore(date)) null else it } }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Earlier")
                        }
                        Text(
                            until?.let { it.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US) + " " + it.month.getDisplayName(TextStyle.SHORT, Locale.US) + " " + it.dayOfMonth + ", " + it.year }
                                ?: "Just this one day",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { haptics.tick(); until = (until ?: date).plusDays(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Later")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7L to "+1 week", 14L to "+2 weeks").forEach { (n, label) ->
                            TextButton(onClick = { haptics.tick(); until = (until ?: date).plusDays(n) }) { Text(label) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = emoji, onValueChange = { emoji = it.take(4); emojiTouched = true }, label = { Text("Picture") }, singleLine = true, modifier = Modifier.weight(1f))
                    if (kind != EventKind.BIRTHDAY && kind != EventKind.DAY_OFF) {
                        OutlinedTextField(value = time, onValueChange = { time = it.take(12) }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1.4f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                val end = until?.takeIf { kind == EventKind.DAY_OFF && it.isAfter(date) }?.toString() ?: ""
                onSave(title, date.toString(), time, emoji, kind, end)
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}


/** A big Today or Tomorrow card for kids: up to three things, each with its picture and plain words. */
@Composable
private fun DayCard(label: String, d: LocalDate, items: List<FamilyEvent>, accent: Color, haptics: Haptics, modifier: Modifier, onOpen: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(HQ.Glass)
            .background(accent.copy(alpha = 0.10f))
            .border(1.5.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .clickable { haptics.tap(); onOpen() }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FitText(label, MaterialTheme.typography.labelSmall, color = accent)
        if (items.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                FitText(if (d.dayOfWeek.value >= 6) "Weekend!" else "Regular day", MaterialTheme.typography.titleMedium, color = HQ.TextSecondary)
            }
        } else {
            items.take(3).forEach { e ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    GlassOrEmoji(e.emoji, 30.dp)
                    Spacer(Modifier.width(6.dp))
                    FitText(e.title, MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 2, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

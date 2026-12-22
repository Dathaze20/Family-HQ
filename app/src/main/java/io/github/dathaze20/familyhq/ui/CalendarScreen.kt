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
    val all = remember(events, phone, today) { Calendar.merged(events + phone, day) }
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
        // The month: fills all the room there is. Swipe to change months.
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
            val weeks = Calendar.monthGrid(m)
            Column(Modifier.fillMaxSize().padding(bottom = 8.dp)) {
                weeks.forEach { week ->
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        week.forEach { d ->
                            Box(Modifier.weight(1f).fillMaxHeight().padding(2.dp)) {
                                if (d != null) DayCell(d, Calendar.on(all, d), d == day, haptics) { openDay = d }
                            }
                        }
                    }
                }
            }
        }
    }

    openDay?.let { d ->
        DayCard(
            d = d,
            today = day,
            items = Calendar.on(all, d),
            parent = parent,
            haptics = haptics,
            onAdd = { openDay = null; adding = d },
            onRemove = { removing = it },
        ) { openDay = null }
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
            confirmButton = { TextButton(onClick = { vm.deleteEvent(Calendar.baseId(e.id)); removing = null; openDay = null }) { Text("Remove", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Keep") } },
        )
    }
    if (phoneSetup) PhoneCalendarDialog(vm, haptics) { phoneSetup = false }
}

@Composable
private fun DayCell(d: LocalDate, items: List<FamilyEvent>, isToday: Boolean, haptics: Haptics, onOpen: () -> Unit) {
    val main = items.firstOrNull()
    val tint = main?.let { kindColor(it.kind) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isToday -> HQ.Cyan.copy(alpha = 0.22f)
                    tint != null -> tint.copy(alpha = 0.16f)
                    else -> HQ.Surface.copy(alpha = 0.5f)
                },
            )
            .border(if (isToday) 2.dp else if (tint != null) 1.dp else 0.dp, if (isToday) HQ.Cyan else tint?.copy(alpha = 0.6f) ?: Color.Transparent, RoundedCornerShape(12.dp))
            .clickable { haptics.tick(); onOpen() }
            .padding(top = 3.dp),
    ) {
        Text(
            "${d.dayOfMonth}",
            fontWeight = if (isToday) FontWeight.Black else FontWeight.Bold,
            color = if (isToday) HQ.Cyan else HQ.TextPrimary,
            style = MaterialTheme.typography.labelLarge,
        )
        // Each day's pictures, as big as the cell allows.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val size = (minOf(maxWidth.value, maxHeight.value) * 0.62f).coerceIn(12f, 30f)
            when (items.size) {
                0 -> Unit
                1 -> Text(items[0].emoji, fontSize = size.sp)
                else -> Row(horizontalArrangement = Arrangement.Center) {
                    items.take(2).forEach { Text(it.emoji, fontSize = (size * 0.7f).sp) }
                    if (items.size > 2) Text("+", fontSize = (size * 0.5f).sp, color = HQ.TextSecondary)
                }
            }
        }
    }
}

/** The pop-up card for a day: everything on it, big and clear. */
@Composable
private fun DayCard(
    d: LocalDate,
    today: LocalDate,
    items: List<FamilyEvent>,
    parent: Boolean,
    haptics: Haptics,
    onAdd: () -> Unit,
    onRemove: (FamilyEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                FitText(
                    d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US) + ", " + d.month.getDisplayName(TextStyle.FULL, Locale.US) + " " + d.dayOfMonth,
                    MaterialTheme.typography.titleLarge,
                )
                val label = Calendar.whenLabel(d.toString(), today)
                if (label != "Past") FitText(label, MaterialTheme.typography.labelLarge, color = HQ.Cyan)
            }
        },
        text = {
            if (items.isEmpty()) {
                Text("Nothing on this day.", color = HQ.TextSecondary)
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(items, key = { it.id }) { e ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(kindColor(e.kind).copy(alpha = 0.15f))
                                .border(1.dp, kindColor(e.kind).copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                                .padding(12.dp),
                        ) {
                            Text(e.emoji, fontSize = 34.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOf(
                                        e.time,
                                        if (e.until.isNotEmpty()) "until " + LocalDate.parse(e.until).let { it.month.getDisplayName(TextStyle.SHORT, Locale.US) + " " + it.dayOfMonth } else "",
                                        kindLabel(e.kind),
                                    ).filter { it.isNotBlank() }.joinToString(" · "),
                                    color = kindColor(e.kind),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (parent && e.kind != EventKind.HOLIDAY && e.kind != EventKind.PHONE) {
                                IconButton(onClick = { haptics.tick(); onRemove(e) }) { Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = HQ.TextSecondary) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { if (parent) TextButton(onClick = { haptics.tap(); onAdd() }) { Text("+ Add to this day") } },
    )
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
                        if (!emojiTouched) emoji = io.github.dathaze20.familyhq.data.EventEmoji.guess(it).takeIf { e -> e != "📅" } ?: kindEmoji(kind)
                    },
                    label = { Text(if (kind == EventKind.BIRTHDAY) "Whose? (Mason's birthday)" else "What? (Pajama day, dentist)") },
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

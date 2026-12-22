package io.github.dathaze20.familyhq.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
}

private fun kindLabel(k: EventKind) = when (k) {
    EventKind.APPOINTMENT -> "Appointment"
    EventKind.SCHOOL -> "School"
    EventKind.DAY_OFF -> "Day off"
    EventKind.FAMILY -> "Family"
    EventKind.HOLIDAY -> "Holiday"
}

/** One calendar for everyone. Kids read it; parents add and remove. Holidays fill in by themselves. */
@Composable
fun CalendarScreen(vm: AppViewModel, events: List<FamilyEvent>, today: String, back: Screen, parent: Boolean, haptics: Haptics) {
    BackHandler { vm.go(back) }
    val day = LocalDate.parse(today)
    var month by remember { mutableStateOf(day.withDayOfMonth(1)) }
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<FamilyEvent?>(null) }
    val all = remember(events, today) { Calendar.merged(events, day) }
    val shown = selected?.let { Calendar.on(all, it) } ?: Calendar.upcoming(all, day, 12)

    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
    // Day cells shrink so the month never pushes the list off a short or sideways screen.
    val cellH = minOf((maxWidth / 7) / 1.15f, (maxHeight * 0.5f) / 6)
    Column(Modifier.fillMaxSize()) {
        RoomHeader("Calendar", haptics, { vm.go(back) }) {
            if (parent) {
                IconButton(onClick = { haptics.tap(); adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Add to calendar", tint = HQ.Cyan) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { haptics.tick(); month = month.minusMonths(1); selected = null }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Last month")
            }
            Text(
                month.month.getDisplayName(TextStyle.FULL, Locale.US) + " " + month.year,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clickable { month = day.withDayOfMonth(1); selected = null },
            )
            IconButton(onClick = { haptics.tick(); month = month.plusMonths(1); selected = null }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
            }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                Text(it, color = HQ.TextSecondary, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            }
        }
        Calendar.monthGrid(month).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { d ->
                    Box(Modifier.weight(1f).height(cellH).padding(2.dp)) {
                        if (d != null) {
                            val onDay = Calendar.on(all, d)
                            val isToday = d == day
                            val isSel = d == selected
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isSel -> HQ.Violet.copy(alpha = 0.35f)
                                            onDay.isNotEmpty() -> HQ.Surface
                                            else -> HQ.Ground.copy(alpha = 0f)
                                        },
                                    )
                                    .border(if (isToday) 2.dp else 0.dp, if (isToday) HQ.Cyan else HQ.Ground.copy(alpha = 0f), RoundedCornerShape(12.dp))
                                    .clickable { haptics.tick(); selected = if (isSel) null else d },
                            ) {
                                Text(
                                    "${d.dayOfMonth}",
                                    fontWeight = if (isToday) FontWeight.Black else FontWeight.Normal,
                                    color = if (isToday) HQ.Cyan else HQ.TextPrimary,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                if (onDay.isNotEmpty()) Text(onDay.first().emoji, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.padding(4.dp))
        Text(
            selected?.let { it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US) + ", " + it.month.getDisplayName(TextStyle.SHORT, Locale.US) + " " + it.dayOfMonth } ?: "Coming up",
            style = MaterialTheme.typography.titleMedium,
            color = HQ.TextSecondary,
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (shown.isEmpty()) item { Text("Nothing on this day.", color = HQ.TextSecondary) }
            items(shown, key = { it.id }) { e ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(HQ.Surface)
                        .border(1.dp, kindColor(e.kind).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(e.emoji, fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOf(
                                Calendar.whenLabel(e.date, day).let { if (e.until.isNotEmpty() && e.date <= day.toString()) "Now" else it },
                                if (e.until.isNotEmpty()) "until " + LocalDate.parse(e.until).let { it.month.getDisplayName(TextStyle.SHORT, Locale.US) + " " + it.dayOfMonth } else "",
                                e.time,
                                kindLabel(e.kind),
                            ).filter { it.isNotBlank() }.joinToString(" · "),
                            color = kindColor(e.kind),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (parent && e.kind != EventKind.HOLIDAY) {
                        IconButton(onClick = { haptics.tick(); removing = e }) { Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = HQ.TextSecondary) }
                    }
                }
            }
        }
    }
    }

    if (adding) {
        EventDialog(selected ?: day, haptics, onDismiss = { adding = false }) { title, date, time, emoji, kind, until ->
            vm.addEvent(title, date, time, emoji, kind, until)
            haptics.success()
            adding = false
        }
    }
    removing?.let { e ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove \"${e.title}\"?") },
            confirmButton = { TextButton(onClick = { vm.deleteEvent(e.id); removing = null }) { Text("Remove", color = HQ.Red) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun EventDialog(start: LocalDate, haptics: Haptics, onDismiss: () -> Unit, onSave: (String, String, String, String, EventKind, String) -> Unit) {
    var until by remember { mutableStateOf<LocalDate?>(null) }
    var title by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📅") }
    var time by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(start) }
    var kind by remember { mutableStateOf(EventKind.FAMILY) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to calendar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title, onValueChange = { title = it.take(40) }, label = { Text("What? (Pajama day, dentist)") }, singleLine = true,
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = emoji, onValueChange = { emoji = it.take(4) }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = time, onValueChange = { time = it.take(12) }, label = { Text("Time") }, singleLine = true, modifier = Modifier.weight(1.4f))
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    EventKind.entries.filter { it != EventKind.HOLIDAY }.forEach { k ->
                        Text(
                            kindLabel(k),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (k == kind) HQ.Ground else kindColor(k),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (k == kind) kindColor(k) else HQ.SurfaceRaised)
                                .clickable { haptics.tick(); kind = k }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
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

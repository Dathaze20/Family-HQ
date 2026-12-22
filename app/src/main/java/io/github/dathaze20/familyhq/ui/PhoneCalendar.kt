package io.github.dathaze20.familyhq.ui

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import io.github.dathaze20.familyhq.data.EventEmoji
import io.github.dathaze20.familyhq.data.EventKind
import io.github.dathaze20.familyhq.data.FamilyEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Reads the phone's own calendar (Samsung Calendar, Google Calendar: whatever syncs to the phone),
 * so events a parent already keeps there, like the school calendar, show up in Family HQ.
 * Read-only and local to this phone: nothing is copied anywhere, and a parent chooses which of
 * the phone's calendars to show.
 */
object PhoneCalendar {

    data class Cal(val id: Long, val name: String, val account: String, val color: Int)

    fun allowed(context: Context) =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun calendars(context: Context): List<Cal> {
        if (!allowed(context)) return emptyList()
        val out = mutableListOf<Cal>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                    CalendarContract.Calendars.CALENDAR_COLOR,
                    CalendarContract.Calendars.VISIBLE,
                ),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(4) == 0) continue
                    out += Cal(c.getLong(0), c.getString(1) ?: "Calendar", c.getString(2) ?: "", c.getInt(3))
                }
            }
        }
        return out.sortedBy { it.name.lowercase() }
    }

    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")

    fun events(context: Context, calendarIds: Set<Long>, from: LocalDate, to: LocalDate): List<FamilyEvent> {
        if (calendarIds.isEmpty() || !allowed(context)) return emptyList()
        val zone = ZoneId.systemDefault()
        val begin = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, begin)
            ContentUris.appendId(it, end)
        }.build()
        val out = mutableListOf<FamilyEvent>()
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END,
                    CalendarContract.Instances.ALL_DAY,
                    CalendarContract.Instances.CALENDAR_ID,
                ),
                null, null, CalendarContract.Instances.BEGIN + " ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    if (c.getLong(5) !in calendarIds) continue
                    val title = c.getString(1)?.trim().orEmpty().ifEmpty { "Event" }
                    val allDay = c.getInt(4) == 1
                    // All-day events are stored in UTC midnights; timed ones in real time.
                    val z = if (allDay) ZoneOffset.UTC else zone
                    val startDay = Instant.ofEpochMilli(c.getLong(2)).atZone(z).toLocalDate()
                    val endDay = Instant.ofEpochMilli((c.getLong(3) - 1).coerceAtLeast(c.getLong(2))).atZone(z).toLocalDate()
                    val time = if (allDay) "" else Instant.ofEpochMilli(c.getLong(2)).atZone(zone).toLocalTime().format(timeFmt)
                    out += FamilyEvent(
                        id = "phone-${c.getLong(0)}-${c.getLong(2)}",
                        title = title,
                        date = startDay.toString(),
                        emoji = EventEmoji.guess(title),
                        kind = EventKind.PHONE,
                        time = time,
                        until = if (endDay.isAfter(startDay)) endDay.toString() else "",
                    )
                }
            }
        }
        return out
    }
}

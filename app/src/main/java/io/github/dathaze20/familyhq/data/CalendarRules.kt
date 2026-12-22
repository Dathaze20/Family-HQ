package io.github.dathaze20.familyhq.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** US holidays worked out for any year, so the calendar never needs updating by hand. */
object Holidays {

    fun forYear(year: Int): List<FamilyEvent> {
        fun nth(month: Int, dow: DayOfWeek, n: Int) =
            LocalDate.of(year, month, 1).with(TemporalAdjusters.dayOfWeekInMonth(n, dow))
        fun last(month: Int, dow: DayOfWeek) =
            LocalDate.of(year, month, 1).with(TemporalAdjusters.lastInMonth(dow))
        fun fixed(month: Int, day: Int) = LocalDate.of(year, month, day)

        val list = listOf(
            fixed(1, 1) to ("New Year's Day" to "🎆"),
            nth(1, DayOfWeek.MONDAY, 3) to ("Martin Luther King Jr. Day" to "✊🏾"),
            fixed(2, 14) to ("Valentine's Day" to "❤️"),
            nth(2, DayOfWeek.MONDAY, 3) to ("Presidents' Day" to "🇺🇸"),
            fixed(3, 17) to ("St. Patrick's Day" to "☘️"),
            easter(year) to ("Easter" to "🐣"),
            nth(5, DayOfWeek.SUNDAY, 2) to ("Mother's Day" to "💐"),
            last(5, DayOfWeek.MONDAY) to ("Memorial Day" to "🇺🇸"),
            nth(6, DayOfWeek.SUNDAY, 3) to ("Father's Day" to "👔"),
            fixed(6, 19) to ("Juneteenth" to "✊🏾"),
            fixed(7, 4) to ("Fourth of July" to "🎇"),
            nth(9, DayOfWeek.MONDAY, 1) to ("Labor Day" to "🛠️"),
            nth(10, DayOfWeek.MONDAY, 2) to ("Indigenous Peoples' Day" to "🪶"),
            fixed(10, 31) to ("Halloween" to "🎃"),
            fixed(11, 11) to ("Veterans Day" to "🎖️"),
            nth(11, DayOfWeek.THURSDAY, 4) to ("Thanksgiving" to "🦃"),
            fixed(12, 24) to ("Christmas Eve" to "🎁"),
            fixed(12, 25) to ("Christmas" to "🎄"),
            fixed(12, 31) to ("New Year's Eve" to "🥳"),
        )
        return list.map { (d, te) ->
            FamilyEvent("holiday-$d", te.first, d.toString(), te.second, EventKind.HOLIDAY)
        }
    }

    /** Easter Sunday (Gregorian), the anonymous computus. */
    fun easter(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }
}

object Calendar {

    /** Family events plus holidays for this year and next, sorted by date. */
    fun merged(events: List<FamilyEvent>, today: LocalDate): List<FamilyEvent> =
        (events + Holidays.forYear(today.year) + Holidays.forYear(today.year + 1))
            .sortedWith(compareBy({ it.date }, { it.kind != EventKind.HOLIDAY }, { it.time }))

    /** Still coming or still going on (a break that started last week counts until it ends). */
    fun upcoming(all: List<FamilyEvent>, today: LocalDate, count: Int): List<FamilyEvent> =
        all.filter { it.until.ifEmpty { it.date } >= today.toString() }.take(count)

    fun covers(e: FamilyEvent, day: LocalDate): Boolean {
        val d = day.toString()
        return d >= e.date && d <= e.until.ifEmpty { e.date }
    }

    fun on(all: List<FamilyEvent>, day: LocalDate): List<FamilyEvent> = all.filter { covers(it, day) }

    /** "Today", "Tomorrow", "In 5 days", "Saturday"... for kids reading a countdown. */
    fun whenLabel(date: String, today: LocalDate): String {
        val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: return date
        val days = ChronoUnit.DAYS.between(today, d)
        return when {
            days == 0L -> "Today"
            days == 1L -> "Tomorrow"
            days in 2..6 -> d.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
            days > 6 -> "In $days days"
            else -> "Past"
        }
    }

    /** Weeks of the month as rows of 7, Sunday first; nulls pad the edges. */
    fun monthGrid(month: LocalDate): List<List<LocalDate?>> {
        val first = month.withDayOfMonth(1)
        val lead = first.dayOfWeek.value % 7
        val days = (1..first.lengthOfMonth()).map { first.withDayOfMonth(it) }
        val cells: List<LocalDate?> = List(lead) { null } + days
        return cells.chunked(7).map { row -> row + List(7 - row.size) { null } }
    }
}

/**
 * Is there school today? Weekends, the usual school-closing holidays, and any "Day off" on the
 * family calendar (one day or a whole break, like winter break) mean no school.
 */
object SchoolDays {

    private val closedHolidays = setOf(
        "New Year's Day", "Martin Luther King Jr. Day", "Presidents' Day", "Memorial Day", "Juneteenth",
        "Fourth of July", "Labor Day", "Thanksgiving", "Christmas Eve", "Christmas", "New Year's Eve",
    )

    /** Why there's no school today, or null if there is school. */
    fun reasonOff(day: LocalDate, familyEvents: List<FamilyEvent>): String? {
        val all = familyEvents + Holidays.forYear(day.year)
        all.firstOrNull { it.kind == EventKind.DAY_OFF && Calendar.covers(it, day) }?.let { return it.title }
        all.firstOrNull { it.kind == EventKind.HOLIDAY && it.title in closedHolidays && Calendar.covers(it, day) }?.let { return it.title }
        if (day.dayOfWeek == java.time.DayOfWeek.SATURDAY || day.dayOfWeek == java.time.DayOfWeek.SUNDAY) return "Weekend"
        return null
    }

    fun isSchoolDay(day: LocalDate, familyEvents: List<FamilyEvent>): Boolean = reasonOff(day, familyEvents) == null
}

/** What the weather means for getting dressed. No numbers for the kids: pictures and clothes. */
object WeatherRules {

    enum class Sky { SUN, PARTLY, CLOUD, FOG, RAIN, SNOW, STORM }

    /** WMO weather codes as Open-Meteo reports them. */
    fun sky(code: Int): Sky = when (code) {
        0 -> Sky.SUN
        1, 2 -> Sky.PARTLY
        3 -> Sky.CLOUD
        45, 48 -> Sky.FOG
        in 51..67, in 80..82 -> Sky.RAIN
        in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.STORM
        else -> Sky.CLOUD
    }

    fun emoji(sky: Sky, isDay: Boolean = true): String = when (sky) {
        Sky.SUN -> if (isDay) "☀️" else "🌙"
        Sky.PARTLY -> "⛅"
        Sky.CLOUD -> "☁️"
        Sky.FOG -> "🌫️"
        Sky.RAIN -> "🌧️"
        Sky.SNOW -> "❄️"
        Sky.STORM -> "⛈️"
    }

    /** Words, not numbers: Freezing, Cold, Cool, Warm, Hot. */
    fun feel(tempF: Double): String = when {
        tempF < 33 -> "Freezing"
        tempF < 50 -> "Cold"
        tempF < 65 -> "Cool"
        tempF < 82 -> "Warm"
        else -> "Hot"
    }

    /** The clothes to show glowing. Based on the day's low, because mornings are what matter. */
    fun outfit(lowF: Double, sky: Sky, rainChance: Int): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        when {
            lowF < 33 -> {
                out += "🧥" to "Heavy coat"
                out += "🧢" to "Warm hat"
                out += "🧤" to "Gloves"
                out += "🧣" to "Scarf"
            }
            lowF < 50 -> {
                out += "🧥" to "Coat"
                out += "🧢" to "Warm hat"
            }
            lowF < 62 -> out += "🧥" to "Light jacket"
            else -> out += "👕" to "T-shirt weather"
        }
        if (sky == Sky.RAIN || sky == Sky.STORM || rainChance >= 50) out += "☔" to "Umbrella"
        if (sky == Sky.SNOW) out += "🥾" to "Boots"
        return out
    }

    /** Ready to Go items that only matter in the cold: shown when it is cold, hidden when not. */
    fun needsColdGear(lowF: Double?): Boolean = lowF == null || lowF < 50
}

/** Seasons and holidays that dress the app up by themselves. */
object Seasons {

    enum class Season { WINTER, SPRING, SUMMER, FALL }

    data class Look(val season: Season, val holiday: FamilyEvent?, val banner: String?)

    fun season(d: LocalDate): Season = when (d.monthValue) {
        12, 1, 2 -> Season.WINTER
        3, 4, 5 -> Season.SPRING
        6, 7, 8 -> Season.SUMMER
        else -> Season.FALL
    }

    /** A holiday within the next few days gets a banner; the day itself gets "Happy ...". */
    fun look(today: LocalDate): Look {
        val soon = (Holidays.forYear(today.year) + Holidays.forYear(today.year + 1))
            .firstOrNull {
                val d = LocalDate.parse(it.date)
                !d.isBefore(today) && ChronoUnit.DAYS.between(today, d) <= 3
            }
        val banner = soon?.let {
            val days = ChronoUnit.DAYS.between(today, LocalDate.parse(it.date))
            when (days) {
                0L -> "${it.emoji} It's ${it.title}!"
                1L -> "${it.emoji} ${it.title} is tomorrow"
                else -> "${it.emoji} ${it.title} in $days days"
            }
        }
        return Look(season(today), soon, banner)
    }
}

object Kitchen {
    val places = listOf("fridge", "freezer", "pantry")

    fun placeLabel(p: String) = when (p) {
        "fridge" -> "Fridge"
        "freezer" -> "Freezer"
        else -> "Pantry"
    }

    /** Tapping an item walks it Full → Low → Out → Full. */
    fun next(s: Stock): Stock = when (s) {
        Stock.FULL -> Stock.LOW
        Stock.LOW -> Stock.OUT
        Stock.OUT -> Stock.FULL
    }

    /** Low and empty kitchen items belong on the shopping list without anyone typing them. */
    fun needed(items: List<KitchenItem>): List<KitchenItem> =
        items.filter { it.stock != Stock.FULL }.sortedWith(compareBy({ it.stock != Stock.OUT }, { it.name }))

    val starters = listOf(
        Triple("🥛", "Milk", "fridge"),
        Triple("🥚", "Eggs", "fridge"),
        Triple("🧃", "Juice", "fridge"),
        Triple("🧀", "Cheese", "fridge"),
        Triple("🍗", "Chicken", "freezer"),
        Triple("🧇", "Waffles", "freezer"),
        Triple("🍞", "Bread", "pantry"),
        Triple("🥣", "Cereal", "pantry"),
        Triple("🍚", "Rice", "pantry"),
        Triple("🍪", "Snacks", "pantry"),
    )
}

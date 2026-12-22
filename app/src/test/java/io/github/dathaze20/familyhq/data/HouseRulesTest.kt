package io.github.dathaze20.familyhq.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HolidaysTest {
    @Test fun easterDates() {
        assertEquals(LocalDate.of(2026, 4, 5), Holidays.easter(2026))
        assertEquals(LocalDate.of(2027, 3, 28), Holidays.easter(2027))
        assertEquals(LocalDate.of(2024, 3, 31), Holidays.easter(2024))
    }

    @Test fun floatingHolidays2026() {
        val h = Holidays.forYear(2026).associate { it.title to it.date }
        assertEquals("2026-11-26", h["Thanksgiving"])
        assertEquals("2026-01-19", h["Martin Luther King Jr. Day"])
        assertEquals("2026-05-25", h["Memorial Day"])
        assertEquals("2026-09-07", h["Labor Day"])
    }

    @Test fun bannerBeforeChristmas() {
        assertEquals("🎁 Christmas Eve is tomorrow", Seasons.look(LocalDate.of(2026, 12, 23)).banner)
        assertEquals("🎄 It's Christmas!", Seasons.look(LocalDate.of(2026, 12, 25)).banner)
        assertEquals(null, Seasons.look(LocalDate.of(2026, 8, 10)).banner)
    }
}

class CalendarTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test fun whenLabels() {
        assertEquals("Today", Calendar.whenLabel("2026-12-22", today))
        assertEquals("Tomorrow", Calendar.whenLabel("2026-12-23", today))
        assertEquals("Friday", Calendar.whenLabel("2026-12-25", today))
        assertEquals("In 10 days", Calendar.whenLabel("2027-01-01", today))
    }

    @Test fun gridHasSevenColumnsAndAllDays() {
        val g = Calendar.monthGrid(today)
        assertTrue(g.all { it.size == 7 })
        assertEquals(31, g.flatten().count { it != null })
        assertEquals(LocalDate.of(2026, 12, 1), g[0][2]) // Dec 1 2026 is a Tuesday
    }

    @Test fun upcomingMergesFamilyAndHolidays() {
        val mine = FamilyEvent("x", "Pajama day", "2026-12-23", "🛌", EventKind.SCHOOL)
        val up = Calendar.upcoming(Calendar.merged(listOf(mine), today), today, 2)
        assertEquals(listOf("Pajama day", "Christmas Eve"), up.map { it.title })
    }
}

class WeatherRulesTest {
    @Test fun coldMeansCoatAndHat() {
        val out = WeatherRules.outfit(40.0, WeatherRules.Sky.CLOUD, 10).map { it.second }
        assertTrue("Coat" in out && "Warm hat" in out)
    }

    @Test fun rainAddsUmbrella() {
        assertTrue(WeatherRules.outfit(70.0, WeatherRules.Sky.RAIN, 80).any { it.second == "Umbrella" })
    }

    @Test fun codes() {
        assertEquals(WeatherRules.Sky.SNOW, WeatherRules.sky(73))
        assertEquals(WeatherRules.Sky.SUN, WeatherRules.sky(0))
    }

    @Test fun readyHidesColdGearOnWarmDays() {
        fun t(id: String, title: String) = Task(id, title, "", "", Routines.READY, 0, 0, emptyList())
        val list = listOf(t("a", "Backpack"), t("b", "Coat"), t("c", "Hat"))
        assertEquals(listOf("Backpack"), Routine.readyFor(list, 70.0).map { it.title })
        assertEquals(3, Routine.readyFor(list, 35.0).size)
        assertEquals(3, Routine.readyFor(list, null).size)
    }
}

class KitchenTest {
    @Test fun cycleAndList() {
        assertEquals(Stock.LOW, Kitchen.next(Stock.FULL))
        assertEquals(Stock.FULL, Kitchen.next(Stock.OUT))
        val items = listOf(
            KitchenItem("1", "Milk", "", "fridge", Stock.LOW),
            KitchenItem("2", "Eggs", "", "fridge", Stock.FULL),
            KitchenItem("3", "Bread", "", "pantry", Stock.OUT),
        )
        assertEquals(listOf("Bread", "Milk"), Kitchen.needed(items).map { it.name })
    }
}

class ProofsTest {
    private val zone = ZoneOffset.UTC
    private val at = LocalDate.of(2026, 12, 22).atTime(7, 30).toInstant(zone).toEpochMilli()

    @Test fun fresh() = assertEquals(Proofs.Verdict.FRESH, Proofs.check(at, "2026:12:22 07:29:10", zone))

    @Test fun oldPhoto() = assertEquals(Proofs.Verdict.TIME_MISMATCH, Proofs.check(at, "2026:12:20 07:29:10", zone))

    @Test fun noExif() = assertEquals(Proofs.Verdict.NO_CAMERA_TIME, Proofs.check(at, null, zone))
}

class VoiceAndMoneyTest {
    private val facts = Voice.Facts(
        kidName = "Kid",
        today = LocalDate.of(2026, 12, 22),
        balanceCents = 275,
        pendingCents = 50,
        goal = Reward("r", "Park trip", "🛝", 1000, null, 0),
        nextStep = null,
        stepsLeft = 0,
        weather = null,
        upcoming = emptyList(),
    )

    @Test fun spokenMoney() {
        assertEquals("2 dollars and 75 cents", Money.spoken(275))
        assertEquals("50 cents", Money.spoken(50))
        assertEquals("1 dollar", Money.spoken(100))
    }

    @Test fun moneyQuestion() {
        val a = Voice.answer("how much money do I have", facts)
        assertTrue(a.startsWith("You have 2 dollars and 75 cents."))
        assertTrue("7 dollars and 25 cents more for Park trip" in a)
    }

    @Test fun nextWhenDone() = assertTrue(Voice.answer("what's next", facts).startsWith("You finished everything"))

    @Test fun unknown() = assertTrue(Voice.answer("banana", facts).startsWith("You can ask me"))

    @Test fun nowRoutine() {
        assertEquals(Routines.MORNING, Routine.nowRoutine(7, 3))
        assertEquals(Routines.READY, Routine.nowRoutine(8, 0))
        assertEquals(Routines.AFTERNOON, Routine.nowRoutine(15, 3))
        assertFalse(Routine.nowRoutine(15, 0) == Routines.MORNING)
    }
}

class PaymentIdTest {
    @Test fun onePaymentPerCheckOff() {
        val c = Routine.completionId("2026-12-22", "kid", "bed")
        assertEquals("pay_2026-12-22_kid_bed", Routine.paymentId(c))
        assertEquals(Routine.paymentId(c), Routine.paymentId(Routine.completionId("2026-12-22", "kid", "bed")))
    }
}

class SchoolDaysTest {
    private val brk = FamilyEvent("b", "Winter break", "2026-12-24", "❄️", EventKind.DAY_OFF, until = "2027-01-02")

    @Test fun weekdaysAreSchoolDays() = assertTrue(SchoolDays.isSchoolDay(LocalDate.of(2026, 12, 22), emptyList()))

    @Test fun weekendsAndClosingHolidaysAreNot() {
        assertEquals("Weekend", SchoolDays.reasonOff(LocalDate.of(2026, 12, 26), emptyList()))
        assertEquals("Christmas", SchoolDays.reasonOff(LocalDate.of(2026, 12, 25), emptyList()))
        assertTrue(SchoolDays.isSchoolDay(LocalDate.of(2026, 10, 30), emptyList())) // the day before Halloween
    }

    @Test fun aBreakCoversEveryDayInIt() {
        assertEquals("Winter break", SchoolDays.reasonOff(LocalDate.of(2026, 12, 29), listOf(brk)))
        assertTrue(SchoolDays.isSchoolDay(LocalDate.of(2027, 1, 4), listOf(brk)))
        assertEquals(listOf("Winter break"), Calendar.on(listOf(brk), LocalDate.of(2026, 12, 30)).map { it.title })
    }

    @Test fun stepsFollowTheDay() {
        fun t(id: String, days: String) = Task(id, id, "", "", Routines.AFTERNOON, 0, 25, emptyList(), days = days)
        val list = listOf(t("homework", Days.SCHOOL), t("snack", Days.ALL), t("sled", Days.HOME))
        assertEquals(listOf("homework", "snack"), Routine.tasksFor("k", list, Routines.AFTERNOON, schoolDay = true).map { it.id })
        assertEquals(listOf("sled", "snack"), Routine.tasksFor("k", list, Routines.AFTERNOON, schoolDay = false).map { it.id }.sorted())
        assertEquals(3, Routine.tasksFor("k", list, Routines.AFTERNOON).size)
    }

    @Test fun noSchoolAfternoonsAreForFun() {
        assertEquals(Routines.FUN, Routine.nowRoutine(14, 0, schoolDay = false))
        assertEquals(Routines.MORNING, Routine.nowRoutine(8, 3, schoolDay = false))
        assertEquals(Routines.AFTERNOON, Routine.nowRoutine(15, 0, schoolDay = true))
    }
}

class WeatherFeelTest {
    private fun w(now: Double, low: Double) = Weather(now, now, low, 0, true, 0, 0)

    @Test fun theWordIsAboutRightNow() {
        assertEquals("Cold", w(46.0, 32.0).feel)
        assertEquals("Freezing", w(46.0, 32.0).laterFeel)
        assertEquals(null, w(46.0, 44.0).laterFeel)
    }

    @Test fun clothesStillPlanForTheLow() {
        assertTrue(w(46.0, 32.0).outfit.any { it.second == "Gloves" })
    }
}

class EraserTest {
    private fun s(id: String, vararg p: Float) = Stroke(id, 1, 0.01f, p.toList(), 0)

    @Test fun touchedLinesGoUntouchedStay() {
        val across = s("across", 0.1f, 0.5f, 0.9f, 0.5f)
        val far = s("far", 0.1f, 0.1f, 0.2f, 0.1f)
        val hit = Eraser.hits(listOf(across, far), listOf(0.5f, 0.51f), 0.02f)
        assertEquals(setOf("across"), hit)
    }

    @Test fun aDotCounts() {
        assertEquals(setOf("dot"), Eraser.hits(listOf(s("dot", 0.3f, 0.3f)), listOf(0.305f, 0.3f), 0.01f))
    }

    @Test fun nothingWhenFarAway() {
        assertTrue(Eraser.hits(listOf(s("a", 0.1f, 0.1f, 0.2f, 0.2f)), listOf(0.9f, 0.9f), 0.02f).isEmpty())
    }
}

class BirthdayTest {
    private val today = LocalDate.of(2026, 12, 22)
    private val bday = FamilyEvent("b1", "Mason's birthday", "2019-12-23", "🎂", EventKind.BIRTHDAY)

    @Test fun birthdaysComeBackEveryYear() {
        val all = Calendar.merged(listOf(bday), today)
        assertEquals(listOf("Mason's birthday"), Calendar.on(all, LocalDate.of(2026, 12, 23)).map { it.title })
        assertEquals(listOf("Mason's birthday"), Calendar.on(all, LocalDate.of(2027, 12, 23)).map { it.title })
        assertEquals("b1", Calendar.baseId(Calendar.on(all, LocalDate.of(2026, 12, 23)).first().id))
    }

    @Test fun bannerTheDayBefore() {
        assertEquals("🎂 Mason's birthday is tomorrow", Seasons.look(today, listOf(bday)).banner)
        assertEquals("🎂 Happy Mason's birthday!", Seasons.look(LocalDate.of(2026, 12, 23), listOf(bday)).banner)
    }

    @Test fun phoneEventPictures() {
        assertEquals("🎂", EventEmoji.guess("Grandma Birthday"))
        assertEquals("🛌", EventEmoji.guess("Pajama Day"))
        assertEquals("🎉", EventEmoji.guess("No School - Winter Recess"))
        assertEquals("🦷", EventEmoji.guess("Dentist 3pm"))
        assertEquals("📌", EventEmoji.guess("Meeting"))
    }
}

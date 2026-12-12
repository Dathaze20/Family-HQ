package io.github.dathaze20.familyhq.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {
    @Test fun formatsWholeAndPartialDollars() {
        assertEquals("$0.00", Money.format(0))
        assertEquals("$0.05", Money.format(5))
        assertEquals("$1.25", Money.format(125))
        assertEquals("$15.00", Money.format(1500))
        assertEquals("-$2.50", Money.format(-250))
    }

    @Test fun parsesWhatParentsType() {
        assertEquals(500L, Money.parse("5"))
        assertEquals(250L, Money.parse("2.5"))
        assertEquals(250L, Money.parse("2.50"))
        assertEquals(250L, Money.parse("$2.50"))
        assertEquals(75L, Money.parse(".75"))
        assertNull(Money.parse(""))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("1.234"))
        assertNull(Money.parse("-3"))
    }

    @Test fun balanceIsTheSumOfOneKidsEntries() {
        val ledger = listOf(
            LedgerEntry("1", "a", 25, "Bed"),
            LedgerEntry("2", "a", 50, "Socks"),
            LedgerEntry("3", "b", 100, "Bonus"),
            LedgerEntry("4", "a", -60, "Five Below"),
        )
        assertEquals(15L, Money.balance(ledger, "a"))
        assertEquals(100L, Money.balance(ledger, "b"))
    }
}

class RoutineTest {
    private fun task(id: String, order: Int, kids: List<String> = emptyList(), routine: String = Routines.MORNING) =
        Task(id, "T$id", "", "⭐", routine, order, 25, kids)

    @Test fun kidSeesSharedAndOwnTasksInOrder() {
        val tasks = listOf(task("c", 2), task("a", 0), task("b", 1, listOf("kid2")), task("d", 3, listOf("kid1")))
        assertEquals(listOf("a", "c", "d"), Routine.tasksFor("kid1", tasks, Routines.MORNING).map { it.id })
        assertEquals(listOf("a", "b", "c"), Routine.tasksFor("kid2", tasks, Routines.MORNING).map { it.id })
    }

    @Test fun rejectedStepsComeBackAndPendingOnesCountAsDone() {
        val c = listOf(
            Completion("1", "a", "k", "2026-12-12", CompletionStatus.PENDING, 25, "", ""),
            Completion("2", "b", "k", "2026-12-12", CompletionStatus.REJECTED, 25, "", ""),
            Completion("3", "c", "k", "2026-12-11", CompletionStatus.APPROVED, 25, "", ""),
        )
        assertEquals(setOf("a"), Routine.doneTaskIds("k", "2026-12-12", c))
        val next = Routine.nextTask(listOf(task("a", 0), task("b", 1)), setOf("a"))
        assertEquals("b", next?.id)
        assertEquals(25L, Routine.pendingCents("k", c))
    }

    @Test fun sameStepSameDayHasOneId() {
        assertEquals(Routine.completionId("2026-12-12", "k", "t"), Routine.completionId("2026-12-12", "k", "t"))
        assertNotEquals(Routine.completionId("2026-12-12", "k", "t"), Routine.completionId("2026-12-13", "k", "t"))
    }
}

class PinAndCodeTest {
    @Test fun pinHashIsSaltedAndChecks() {
        val h = Pin.hash("mom", "1234")
        assertTrue(Pin.matches("mom", "1234", h))
        assertFalse(Pin.matches("mom", "4321", h))
        assertNotEquals(h, Pin.hash("dad", "1234"))
        assertFalse(Pin.matches("mom", "1234", null))
        assertTrue(Pin.isValid("0420"))
        assertFalse(Pin.isValid("12a4"))
    }

    @Test fun joinCodesAreReadable() {
        val code = JoinCode.generate()
        assertEquals(6, code.length)
        assertTrue(code.none { it in "01OI" })
        assertEquals("ABC234", JoinCode.normalize(" abc-234 "))
    }

    @Test fun starterRoutineHasTheMorningBasics() {
        val titles = DefaultRoutine.morning.map { it.title }
        assertTrue(titles.contains("Socks on"))
        assertTrue(DefaultRoutine.morning.all { it.cents > 0 })
    }
}

class GoalsTest {
    private val park = Reward("p", "Park trip", "🛝", 1000, null, 0)
    private fun task(id: String, cents: Long) = Task(id, id, "", "⭐", Routines.MORNING, 0, cents, emptyList())

    @Test fun affordableMeansNoPath() {
        val p = Goals.path(1000, 0, park, listOf(task("a", 25)), 275)
        assertEquals(0L, p.needCents)
        assertTrue(p.coveredToday)
        assertTrue(p.todaySteps.isEmpty())
    }

    @Test fun pendingMoneyCountsTowardTheGoal() {
        val p = Goals.path(900, 100, park, emptyList(), 275)
        assertEquals(0L, p.needCents)
    }

    @Test fun todayCanCoverASmallGap() {
        val p = Goals.path(950, 0, park, listOf(task("a", 25), task("b", 50), task("c", 25)), 300)
        assertEquals(50L, p.needCents)
        assertTrue(p.coveredToday)
        assertEquals(listOf("a", "b"), p.todaySteps.map { it.id })
    }

    @Test fun bigGapCountsMornings() {
        // Needs $10; today's steps give $1; $9 left at $2.75 a morning is 4 mornings.
        val p = Goals.path(0, 0, park, listOf(task("a", 50), task("b", 50)), 275)
        assertFalse(p.coveredToday)
        assertEquals(4, p.moreMornings)
    }

    @Test fun progressIsClamped() {
        assertEquals(0.5f, Goals.progress(500, park), 0.001f)
        assertEquals(1f, Goals.progress(5000, park), 0.001f)
    }
}

class UpdateVersionTest {
    @Test fun tagsBecomeOrderedVersionCodes() {
        assertEquals(10100, io.github.dathaze20.familyhq.update.UpdateVersion.codeFromTag("v1.1.0"))
        assertTrue(io.github.dathaze20.familyhq.update.UpdateVersion.isNewer("v1.2.0", 10100))
        assertFalse(io.github.dathaze20.familyhq.update.UpdateVersion.isNewer("v1.1.0", 10100))
        assertNull(io.github.dathaze20.familyhq.update.UpdateVersion.codeFromTag("latest"))
    }

    @Test fun picksTheReleaseApk() {
        assertEquals(
            "family-hq-v1.1.0.apk",
            io.github.dathaze20.familyhq.update.UpdateVersion.pickAsset(listOf("notes.txt", "family-hq-v1.1.0.apk")),
        )
        assertNull(io.github.dathaze20.familyhq.update.UpdateVersion.pickAsset(listOf("other.apk")))
    }
}

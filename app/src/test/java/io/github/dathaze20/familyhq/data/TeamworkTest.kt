package io.github.dathaze20.familyhq.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamworkTest {
    private val goal = TeamGoal("Pizza night", "🍕", 4, "2026-12-20")

    private fun done(kid: String, date: String, cents: Long = 25, status: CompletionStatus = CompletionStatus.APPROVED) =
        Completion("c$kid$date$cents$status", "t", kid, date, status, cents, "Job", "⭐")

    @Test fun countsKidsAndParentsTogether() {
        val p = Teamwork.progress(
            goal,
            listOf(done("k1", "2026-12-21"), done("k2", "2026-12-22")),
            listOf(TeamworkEntry("j1", "mom", "Cooked a meal", "🍳", "2026-12-22")),
        )
        assertEquals(3, p.done)
        assertEquals(1, p.left)
        assertEquals(mapOf("k1" to 1, "k2" to 1, "mom" to 1), p.byMember)
        assertFalse(p.reached)
    }

    @Test fun skipsOldWaitingAndFreeSteps() {
        val p = Teamwork.progress(
            goal,
            listOf(
                done("k1", "2026-12-19"),
                done("k1", "2026-12-21", status = CompletionStatus.PENDING),
                done("k1", "2026-12-21", status = CompletionStatus.REJECTED),
                done("k1", "2026-12-21", cents = 0),
            ),
            listOf(TeamworkEntry("j1", "dad", "Laundry", "🧺", "2026-12-01")),
        )
        assertEquals(0, p.done)
    }

    @Test fun reachedCapsTheBar() {
        val p = Teamwork.progress(goal, (1..6).map { done("k1", "2026-12-2$it") }, emptyList())
        assertTrue(p.reached)
        assertEquals(1f, p.fraction)
        assertEquals(0, p.left)
    }
}

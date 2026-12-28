package io.github.dathaze20.familyhq.data

/**
 * Everything the app knows, as plain Kotlin. Firestore mapping lives in [FamilyRepository] so
 * these stay free of Android and Firebase and can be unit tested.
 *
 * Money is always whole cents in a Long, the same rule Grocery Pricer follows: no float ever
 * touches a balance, so a kid learning to count is never off by a penny.
 */

enum class Role { PARENT, KID }

data class Family(
    val id: String,
    val name: String,
    val joinCode: String,
    val parentUids: List<String>,
    /** Where the weather comes from. Set by a parent; never hard-coded. */
    val place: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** The goal the whole family is working toward together, if one is set. */
    val goal: TeamGoal? = null,
)

data class Member(
    val id: String,
    val name: String,
    val role: Role,
    val colorIndex: Int,
    /** A small JPEG, base64. Kept in Firestore so no paid Storage bucket is needed. */
    val avatar: String?,
    val pinHash: String?,
    val order: Int,
    /** The reward this kid is saving for, if they picked one. */
    val goalRewardId: String? = null,
    /** Removed profiles are archived, never deleted, so their money history is never orphaned. */
    val archived: Boolean = false,
    /** What a parent is called under their circle: Mom, Dad, Grandma... Empty shows "Parent". */
    val title: String = "",
)

data class Task(
    val id: String,
    val title: String,
    val detail: String,
    val emoji: String,
    val routine: String,
    val order: Int,
    val cents: Long,
    /** Empty means every kid gets this task. */
    val kidIds: List<String>,
    /** The kid takes a photo with the app's camera to finish this step. */
    val needsPhoto: Boolean = false,
    /** A parent's photo of what "done right" looks like, shown big on the kid's card. */
    val example: String? = null,
    /** A parent's own recorded voice explaining the step (short AAC clip, base64). */
    val voice: String? = null,
    /** Which days the step shows: every day, school days only, or no-school days only. */
    val days: String = Days.ALL,
)

object Days {
    const val ALL = "all"
    const val SCHOOL = "school"
    const val HOME = "home"

    fun label(d: String) = when (d) {
        SCHOOL -> "School days"
        HOME -> "No-school days"
        else -> "Every day"
    }

    fun fits(d: String, schoolDay: Boolean) = d == ALL || (d == SCHOOL) == schoolDay
}

enum class CompletionStatus { PENDING, APPROVED, REJECTED }

data class Completion(
    val id: String,
    val taskId: String,
    val kidId: String,
    val date: String,
    val status: CompletionStatus,
    val cents: Long,
    val title: String,
    val emoji: String,
    /** Proof photo, small JPEG base64, taken in the app's own camera. */
    val photo: String? = null,
    /** When the app took the photo (phone clock, milliseconds). */
    val photoTakenAt: Long? = null,
    /** When the photo itself says it was taken, if the camera recorded it. */
    val photoExifTime: String? = null,
)

data class LedgerEntry(
    val id: String,
    val kidId: String,
    val cents: Long,
    val reason: String,
    /** When it was recorded (server time, milliseconds). 0 if not known yet. */
    val at: Long = 0,
)

object Routines {
    const val MORNING = "morning"
    const val AFTERNOON = "afternoon"
    /** Extra paid jobs, any time of day: feed the cat, clean the closet. */
    const val JOBS = "jobs"
    /** Unpaid checklist before leaving the house: backpack, water, coat. */
    const val READY = "ready"
    /** Things to do for fun on days off: pick one, do it, tick it. Never paid, never approved. */
    const val FUN = "fun"

    val all = listOf(MORNING, AFTERNOON, JOBS, READY, FUN)

    /** Free routines are just done: no money, no waiting for a parent. */
    fun isFree(r: String) = r == READY || r == FUN

    fun label(r: String) = when (r) {
        MORNING -> "Morning Mission"
        AFTERNOON -> "Afternoon Mission"
        JOBS -> "Extra Jobs"
        READY -> "Ready to Go"
        FUN -> "Fun Today"
        else -> r
    }

    fun shortLabel(r: String) = when (r) {
        MORNING -> "Morning"
        AFTERNOON -> "Afternoon"
        JOBS -> "Jobs"
        READY -> "Ready to Go"
        FUN -> "Fun"
        else -> r
    }

    fun emoji(r: String) = when (r) {
        MORNING -> "🌅"
        AFTERNOON -> "🎒"
        JOBS -> "🧹"
        READY -> "🚀"
        FUN -> "🎮"
        else -> "⭐"
    }
}

/** BIRTHDAY repeats every year. PHONE comes from the phone's own calendar app (read-only here). */
enum class EventKind { APPOINTMENT, SCHOOL, DAY_OFF, FAMILY, HOLIDAY, BIRTHDAY, PHONE }

data class FamilyEvent(
    val id: String,
    val title: String,
    /** yyyy-MM-dd */
    val date: String,
    val emoji: String,
    val kind: EventKind,
    /** Optional, as typed: "3:30 PM". */
    val time: String = "",
    /** Last day for something that spans days, like a school break. Empty for one day. */
    val until: String = "",
)

enum class Stock { FULL, LOW, OUT }

data class KitchenItem(
    val id: String,
    val name: String,
    val emoji: String,
    /** fridge, freezer or pantry */
    val place: String,
    val stock: Stock,
)

data class GroceryItem(
    val id: String,
    val name: String,
    val done: Boolean,
)

data class Stroke(
    val id: String,
    val colorIndex: Int,
    val width: Float,
    /** x0, y0, x1, y1, ... each 0..1 of the board, so every screen size draws the same picture. */
    val points: List<Float>,
    val at: Long,
    /** Who drew it (profile id), so Undo only takes back your own lines. */
    val by: String = "",
)

/** A finished drawing saved to the family gallery. The full picture is loaded only when opened. */
data class Drawing(
    val id: String,
    /** Small JPEG for the gallery grid, base64. */
    val thumb: String,
    val byName: String,
    val byColor: Int,
    val at: Long,
)

/** Something real a kid saves up for: the park, a favorite meal, a store trip. */
data class Reward(
    val id: String,
    val title: String,
    val emoji: String,
    val cents: Long,
    /** Optional small JPEG, base64, like profile pictures. */
    val photo: String?,
    val order: Int,
)

/** A proof photo taken in the app, plus what the app and the camera each say about when. */
data class PhotoProof(val jpegBase64: String, val takenAt: Long, val exifTime: String?)

/** Which lines an eraser path touches. Pure, so it's unit tested. All values are 0..1 of the board. */
object Eraser {
    /** [eraser] is x0,y0,x1,y1,...; [radius] is how far from the eraser's center still counts. */
    fun hits(strokes: List<Stroke>, eraser: List<Float>, radius: Float, aspect: Float = 1f): Set<String> {
        val ex = eraser.chunked(2).filter { it.size == 2 }
        if (ex.isEmpty()) return emptySet()
        val out = mutableSetOf<String>()
        for (s in strokes) {
            val pts = s.points.chunked(2).filter { it.size == 2 }
            if (pts.isEmpty()) continue
            val reach = radius + s.width / 2
            val hit = ex.any { (x, y) ->
                if (pts.size == 1) dist(x, y, pts[0][0], pts[0][1], aspect) <= reach
                else (1 until pts.size).any { i -> segDist(x, y, pts[i - 1][0], pts[i - 1][1], pts[i][0], pts[i][1], aspect) <= reach }
            }
            if (hit) out += s.id
        }
        return out
    }

    // aspect = height/width, so distances are measured in true screen proportions.
    private fun dist(ax: Float, ay: Float, bx: Float, by: Float, aspect: Float): Float {
        val dx = ax - bx
        val dy = (ay - by) * aspect
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    private fun segDist(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float, aspect: Float): Float {
        val ay2 = ay * aspect
        val by2 = by * aspect
        val py2 = py * aspect
        val dx = bx - ax
        val dy = by2 - ay2
        val len = dx * dx + dy * dy
        val t = if (len == 0f) 0f else (((px - ax) * dx + (py2 - ay2) * dy) / len).coerceIn(0f, 1f)
        val cx = ax + t * dx
        val cy = ay2 + t * dy
        val ex = px - cx
        val ey = py2 - cy
        return kotlin.math.sqrt(ex * ex + ey * ey)
    }
}


/** Something the whole family earns together, like pizza night: every finished job counts, parents' too. */
data class TeamGoal(
    val title: String,
    val emoji: String,
    /** How many jobs it takes. */
    val target: Int,
    /** yyyy-MM-dd: jobs from this day on count. */
    val start: String,
)

/** A house job a parent did (cooked dinner, laundry), so the family goal isn't only kids' work. */
data class TeamworkEntry(
    val id: String,
    val by: String,
    val title: String,
    val emoji: String,
    /** yyyy-MM-dd */
    val date: String,
)

/** A high-five or heart from one family member to another, shown when they next open their screen. */
data class Cheer(
    val id: String,
    val from: String,
    val to: String,
    val emoji: String,
    val seen: Boolean,
)

object Teamwork {
    data class Progress(val done: Int, val target: Int, val byMember: Map<String, Int>) {
        val fraction get() = if (target <= 0) 0f else (done.toFloat() / target).coerceAtMost(1f)
        val reached get() = target > 0 && done >= target
        val left get() = (target - done).coerceAtLeast(0)
    }

    /**
     * Kids' approved paid steps and parents' house jobs since the goal started, and who did how
     * many. Free checklist ticks (Ready to Go, Fun) don't count: they're not jobs.
     */
    fun progress(goal: TeamGoal, completions: List<Completion>, jobs: List<TeamworkEntry>): Progress {
        val kidJobs = completions.filter { it.status == CompletionStatus.APPROVED && it.cents > 0 && it.date >= goal.start }
        val parentJobs = jobs.filter { it.date >= goal.start }
        val by = (kidJobs.map { it.kidId } + parentJobs.map { it.by }).groupingBy { it }.eachCount()
        return Progress(kidJobs.size + parentJobs.size, goal.target, by)
    }

    /** Quick picks for parents. */
    val parentJobs = listOf(
        "🍳" to "Cooked a meal",
        "🧺" to "Did laundry",
        "🍽️" to "Did the dishes",
        "🛒" to "Grocery run",
        "🧹" to "Cleaned up",
        "🚗" to "School drop-off",
        "📚" to "Homework help",
        "🛁" to "Bath time",
    )

    val goalIdeas = listOf(
        Triple("🍕", "Pizza night", 30),
        Triple("🎬", "Movie night", 25),
        Triple("🏞️", "Park day", 40),
        Triple("🍦", "Ice cream trip", 20),
        Triple("🎳", "Bowling", 50),
    )
}


/** One walkie-talkie message: who talked, the clip, when, and which phone sent it. */
data class RadioMessage(val id: String, val from: String, val name: String, val clip: String, val at: Long, val device: String)

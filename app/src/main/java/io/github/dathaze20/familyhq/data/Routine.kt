package io.github.dathaze20.familyhq.data

import java.security.MessageDigest

/** Pure rules for a kid's day. No Android, no Firebase. */
object Routine {

    /** [schoolDay] null shows every step; true or false keeps only the steps for that kind of day. */
    fun tasksFor(kidId: String, tasks: List<Task>, routine: String, schoolDay: Boolean? = null): List<Task> =
        tasks.filter {
            it.routine == routine && (it.kidIds.isEmpty() || kidId in it.kidIds) &&
                (schoolDay == null || Days.fits(it.days, schoolDay))
        }.sortedWith(compareBy({ it.order }, { it.title }))

    /** Same id for the same kid, task and day, so a double tap can never pay twice. */
    fun completionId(date: String, kidId: String, taskId: String): String = "${date}_${kidId}_$taskId"

    /** One payment per check-off, ever: the ledger entry's id is derived from the check-off's. */
    fun paymentId(completionId: String): String = "pay_$completionId"

    /** Tasks already checked off today, whether or not a parent has approved them yet. */
    fun doneTaskIds(kidId: String, date: String, completions: List<Completion>): Set<String> =
        completions.filter { it.kidId == kidId && it.date == date && it.status != CompletionStatus.REJECTED }
            .map { it.taskId }
            .toSet()

    fun nextTask(kidTasks: List<Task>, done: Set<String>): Task? = kidTasks.firstOrNull { it.id !in done }

    /** Coat, hat, gloves and scarf only show on Ready to Go when it is actually cold out. */
    fun readyFor(tasks: List<Task>, lowF: Double?): List<Task> =
        if (WeatherRules.needsColdGear(lowF)) tasks
        else tasks.filterNot { t -> COLD_GEAR.any { t.title.contains(it, ignoreCase = true) } }

    private val COLD_GEAR = listOf("coat", "hat", "glove", "scarf", "boots")

    /** Steps still to do today across every paid routine, morning first. */
    fun paidRemaining(kidId: String, tasks: List<Task>, done: Set<String>, schoolDay: Boolean? = null): List<Task> =
        listOf(Routines.MORNING, Routines.AFTERNOON, Routines.JOBS)
            .flatMap { tasksFor(kidId, tasks, it, schoolDay) }
            .filter { it.id !in done && it.cents > 0 }

    /** Which routine the kid home puts first: morning until noon, then afternoon. */
    fun nowRoutine(hour: Int, morningLeft: Int, schoolDay: Boolean = true): String = when {
        hour < 12 && morningLeft > 0 -> Routines.MORNING
        !schoolDay -> Routines.FUN
        hour < 12 -> Routines.READY
        else -> Routines.AFTERNOON
    }

    fun pendingCents(kidId: String, completions: List<Completion>): Long =
        completions.filter { it.kidId == kidId && it.status == CompletionStatus.PENDING }.sumOf { it.cents }
}

object Pin {
    /** Never stores the PIN itself. Salted with the member id so two equal PINs differ. */
    fun hash(memberId: String, pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("familyhq:$memberId:$pin".toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun matches(memberId: String, pin: String, storedHash: String?): Boolean =
        storedHash != null && hash(memberId, pin) == storedHash

    fun isValid(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }
}

/** Six characters, no 0/O or 1/I so nobody misreads it off a screen. */
object JoinCode {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generate(random: java.util.Random = java.security.SecureRandom()): String =
        (1..6).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    fun normalize(input: String): String = input.trim().uppercase().filter { it in ALPHABET }
}

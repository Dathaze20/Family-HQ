package io.github.dathaze20.familyhq.data

import java.security.MessageDigest

/** Pure rules for a kid's day. No Android, no Firebase. */
object Routine {

    fun tasksFor(kidId: String, tasks: List<Task>, routine: String): List<Task> =
        tasks.filter { it.routine == routine && (it.kidIds.isEmpty() || kidId in it.kidIds) }
            .sortedWith(compareBy({ it.order }, { it.title }))

    /** Same id for the same kid, task and day, so a double tap can never pay twice. */
    fun completionId(date: String, kidId: String, taskId: String): String = "${date}_${kidId}_$taskId"

    /** Tasks already checked off today, whether or not a parent has approved them yet. */
    fun doneTaskIds(kidId: String, date: String, completions: List<Completion>): Set<String> =
        completions.filter { it.kidId == kidId && it.date == date && it.status != CompletionStatus.REJECTED }
            .map { it.taskId }
            .toSet()

    fun nextTask(kidTasks: List<Task>, done: Set<String>): Task? = kidTasks.firstOrNull { it.id !in done }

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

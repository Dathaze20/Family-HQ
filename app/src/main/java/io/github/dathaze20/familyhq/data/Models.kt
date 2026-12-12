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
)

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
)

data class LedgerEntry(
    val id: String,
    val kidId: String,
    val cents: Long,
    val reason: String,
)

object Routines {
    const val MORNING = "morning"
}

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

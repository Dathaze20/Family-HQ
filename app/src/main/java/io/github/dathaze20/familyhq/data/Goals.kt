package io.github.dathaze20.familyhq.data

/**
 * The money lesson, as plain rules: how far a kid is from a reward, and the jobs that close the gap.
 * Nothing here spends money. Parents record a purchase when the family actually goes.
 */
object Goals {

    data class Path(
        /** Cents still needed. Zero means they can afford it now. */
        val needCents: Long,
        /** Steps left today, in routine order, that together cover as much of the gap as today can. */
        val todaySteps: List<Task>,
        /** True if finishing [todaySteps] is enough. */
        val coveredToday: Boolean,
        /** Full mornings needed after today if today is not enough; 0 if it is. */
        val moreMornings: Int,
    )

    fun progress(balanceCents: Long, reward: Reward): Float =
        if (reward.cents <= 0) 1f else (balanceCents.toFloat() / reward.cents).coerceIn(0f, 1f)

    /**
     * [remainingToday] are the kid's steps not yet checked off today, in order.
     * [pendingCents] is money already earned today and waiting on a parent; it counts toward the goal.
     * [dailyCents] is what a full morning pays this kid.
     */
    fun path(balanceCents: Long, pendingCents: Long, reward: Reward, remainingToday: List<Task>, dailyCents: Long): Path {
        val need = (reward.cents - balanceCents - pendingCents).coerceAtLeast(0)
        if (need == 0L) return Path(0, emptyList(), coveredToday = true, moreMornings = 0)

        val steps = mutableListOf<Task>()
        var covered = 0L
        for (t in remainingToday) {
            if (covered >= need) break
            if (t.cents <= 0) continue
            steps += t
            covered += t.cents
        }
        if (covered >= need) return Path(need, steps, coveredToday = true, moreMornings = 0)

        val left = need - covered
        val mornings = if (dailyCents <= 0) -1 else ((left + dailyCents - 1) / dailyCents).toInt()
        return Path(need, steps, coveredToday = false, moreMornings = mornings)
    }

    /** "1 candy bar", "3 candy bars": turns a price into things a kid can picture. */
    fun timesItem(priceCents: Long, itemCents: Long): Int =
        if (itemCents <= 0) 0 else (priceCents / itemCents).toInt()

    val starterRewards = listOf(
        Triple("🛝", "Park trip", 1000L),
        Triple("🍕", "Favorite food", 800L),
        Triple("🛍️", "Five Below trip", 1500L),
    )
}

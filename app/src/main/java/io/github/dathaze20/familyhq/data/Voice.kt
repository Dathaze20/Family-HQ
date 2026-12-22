package io.github.dathaze20.familyhq.data

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Answers to what kids actually ask out loud. Pure: the screen gathers the facts, this picks the
 * words. Anything it does not understand gets a friendly list of what it can answer.
 */
object Voice {

    data class Facts(
        val kidName: String,
        val today: LocalDate,
        val balanceCents: Long,
        val pendingCents: Long,
        val goal: Reward?,
        val nextStep: Task?,
        val stepsLeft: Int,
        val weather: Weather?,
        val upcoming: List<FamilyEvent>,
    )

    fun answer(heard: String, f: Facts): String {
        val q = heard.lowercase(Locale.US)
        fun has(vararg words: String) = words.any { it in q }

        return when {
            has("weather", "cold", "hot", "rain", "snow", "coat", "jacket", "wear", "outside") ->
                f.weather?.spoken() ?: "I can't see the weather right now. Ask Mom or Dad to set the place in the app."

            has("money", "wallet", "dollar", "how much", "rich", "save", "saved") -> buildString {
                append("You have ${Money.spoken(f.balanceCents)}.")
                if (f.pendingCents > 0) append(" And ${Money.spoken(f.pendingCents)} is waiting for Mom or Dad to check.")
                f.goal?.let { g ->
                    val need = (g.cents - f.balanceCents).coerceAtLeast(0)
                    if (need == 0L) append(" You have enough for ${g.title}!")
                    else append(" You need ${Money.spoken(need)} more for ${g.title}.")
                }
            }

            has("next", "what do i do", "what should i do", "step", "mission", "left") ->
                f.nextStep?.let { "Next: ${it.title}. ${it.detail}".trim() + if (f.stepsLeft > 1) " Then ${f.stepsLeft - 1} more." else " That is the last one!" }
                    ?: "You finished everything. Great job, ${f.kidName}!"

            has("goal", "reward", "park", "five below", "buy") ->
                f.goal?.let { g ->
                    val need = (g.cents - f.balanceCents).coerceAtLeast(0)
                    if (need == 0L) "You can get ${g.title} now. Ask Mom or Dad!" else "${g.title} costs ${Money.spoken(g.cents)}. You need ${Money.spoken(need)} more."
                } ?: "You have not picked a goal yet. Tap the goal card to choose one."

            has("day", "date", "today") && !has("holiday", "christmas", "birthday") -> {
                val d = f.today
                "Today is ${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)}, ${d.month.getDisplayName(TextStyle.FULL, Locale.US)} ${d.dayOfMonth}."
            }

            has("when", "coming", "calendar", "holiday", "christmas", "birthday", "school", "week") -> {
                val named = f.upcoming.firstOrNull { e -> e.title.lowercase(Locale.US).split(" ").any { w -> w.length > 3 && w in q } }
                val e = named ?: f.upcoming.firstOrNull()
                if (e == null) "Nothing is on the calendar yet."
                else "${e.title} is ${Calendar.whenLabel(e.date, f.today).lowercase(Locale.US).let { if (it.startsWith("in ")) it else "on $it" }.replace("on today", "today").replace("on tomorrow", "tomorrow")}."
            }

            else -> "You can ask me: what's the weather, how much money do I have, what's next, or what's coming up."
        }
    }
}

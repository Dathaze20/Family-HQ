package io.github.dathaze20.familyhq.data

import kotlin.math.abs

object Money {

    /** 125 -> "$1.25", -50 -> "-$0.50". */
    fun format(cents: Long): String {
        val sign = if (cents < 0) "-" else ""
        val a = abs(cents)
        return sign + "\$" + (a / 100) + "." + (a % 100).toString().padStart(2, '0')
    }

    /**
     * Parses what a parent types: "2", "2.5", "2.50", "$2.50", ".75". Digit by digit, never
     * through a Double. Returns null for anything that is not a plain positive amount.
     */
    fun parse(input: String): Long? {
        val s = input.trim().removePrefix("$").trim()
        if (s.isEmpty()) return null
        val parts = s.split('.')
        if (parts.size > 2) return null
        val dollarsText = parts[0].ifEmpty { "0" }
        val centsText = if (parts.size == 2) parts[1] else ""
        if (!dollarsText.all { it.isDigit() } || !centsText.all { it.isDigit() }) return null
        if (centsText.length > 2) return null
        if (dollarsText.length > 6) return null
        val dollars = dollarsText.toLong()
        val cents = centsText.padEnd(2, '0').toLong()
        return dollars * 100 + cents
    }

    fun balance(entries: List<LedgerEntry>, kidId: String): Long =
        entries.filter { it.kidId == kidId }.sumOf { it.cents }
}

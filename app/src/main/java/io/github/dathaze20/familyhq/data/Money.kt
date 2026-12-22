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

    /** Words for read-aloud: 275 -> "2 dollars and 75 cents", 50 -> "50 cents". */
    fun spoken(cents: Long): String {
        val a = abs(cents)
        val d = a / 100
        val c = a % 100
        val dollars = if (d == 1L) "1 dollar" else "$d dollars"
        val cs = if (c == 1L) "1 cent" else "$c cents"
        val words = when {
            d == 0L -> cs
            c == 0L -> dollars
            else -> "$dollars and $cs"
        }
        return if (cents < 0) "minus $words" else words
    }

    /** Newest first. Entries still waiting for the server's time sort to the top. */
    fun history(entries: List<LedgerEntry>, kidId: String): List<LedgerEntry> =
        entries.filter { it.kidId == kidId }.sortedByDescending { if (it.at == 0L) Long.MAX_VALUE else it.at }

    /** A spend can't take a wallet below zero. */
    fun canSpend(balanceCents: Long, spendCents: Long): Boolean = spendCents in 1..balanceCents

    fun balance(entries: List<LedgerEntry>, kidId: String): Long =
        entries.filter { it.kidId == kidId }.sumOf { it.cents }
}

/** The whole money history as a spreadsheet file anyone can open: date, kid, what for, amount, balance. */
object LedgerCsv {
    fun build(entries: List<LedgerEntry>, names: Map<String, String>, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
        val sb = StringBuilder("Date,Kid,What for,Amount,Balance after\n")
        val running = mutableMapOf<String, Long>()
        entries.sortedBy { if (it.at == 0L) Long.MAX_VALUE else it.at }.forEach { e ->
            val bal = (running[e.kidId] ?: 0L) + e.cents
            running[e.kidId] = bal
            val date = if (e.at == 0L) "" else java.time.Instant.ofEpochMilli(e.at).atZone(zone).toLocalDate().toString()
            sb.append(date).append(',')
                .append(cell(names[e.kidId] ?: "Removed profile")).append(',')
                .append(cell(e.reason)).append(',')
                .append(Money.format(e.cents)).append(',')
                .append(Money.format(bal)).append('\n')
        }
        return sb.toString()
    }

    /** Quotes a cell when it holds a comma, quote or line break, and blocks spreadsheet formulas. */
    fun cell(s: String): String {
        val safe = if (s.isNotEmpty() && s[0] in "=+-@") "'$s" else s
        return if (safe.any { it == ',' || it == '"' || it == '\n' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }
}

package com.lifeos.hub.data.model

/** Money helpers shared by repositories and UI. Amounts are always minor units. */
object Money {
    const val CENTS = 100L

    fun of(euros: Double): Long = Math.round(euros * CENTS)

    fun format(cents: Long, symbol: String = "€", withDecimals: Boolean = true): String {
        val negative = cents < 0
        val abs = kotlin.math.abs(cents)
        val whole = abs / CENTS
        val fraction = abs % CENTS
        val wholeText = groupDigits(whole)
        val text = if (withDecimals) {
            "$wholeText.${fraction.toString().padStart(2, '0')}"
        } else {
            wholeText
        }
        return (if (negative) "-" else "") + symbol + text
    }

    /** "€24,860.32" with the symbol before the number, as used on the dashboard. */
    fun formatEur(cents: Long, withDecimals: Boolean = true): String = format(cents, "€", withDecimals)

    /** Signed form for deltas: "+€567.20" or "-€12.00". */
    fun formatSigned(cents: Long): String {
        val sign = if (cents >= 0) "+" else "-"
        return sign + format(kotlin.math.abs(cents), "€", true)
    }

    fun formatCompact(cents: Long): String {
        val abs = kotlin.math.abs(cents)
        val sign = if (cents < 0) "-" else ""
        return when {
            abs >= 100_000_000L -> "$sign€${(abs / 100_000_000.0).round1()}m"
            abs >= 100_000L -> "$sign€${(abs / 100_000.0).round1()}k"
            else -> format(cents, "€", false)
        }
    }

    private fun groupDigits(value: Long): String {
        val raw = value.toString()
        val out = StringBuilder()
        raw.forEachIndexed { index, ch ->
            if (index > 0 && (raw.length - index) % 3 == 0) out.append(',')
            out.append(ch)
        }
        return out.toString()
    }

    private fun Double.round1(): String {
        val rounded = Math.round(this * 10.0) / 10.0
        return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString()
        else String.format(java.util.Locale.US, "%.1f", rounded)
    }
}

/** Percent helpers that keep the one-decimal presentation consistent. */
object Percents {
    fun format(fraction: Double, decimals: Int = 2): String =
        String.format(java.util.Locale.US, "%.${decimals}f%%", fraction * 100.0)

    fun signed(fraction: Double, decimals: Int = 2): String {
        val prefix = if (fraction >= 0) "+" else ""
        return prefix + String.format(java.util.Locale.US, "%.${decimals}f%%", fraction * 100.0)
    }

    fun ofTotal(part: Long, total: Long): Double =
        if (total <= 0L) 0.0 else part.toDouble() / total.toDouble()
}

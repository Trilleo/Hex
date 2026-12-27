package net.trilleo.util

import java.math.BigDecimal
import java.util.*
import kotlin.math.roundToLong

/**
 * Human durations, in both directions: `"2h30m"` in, and out either to be read ([format]) or to be edited ([exact]).
 *
 * A text field with a parser rather than a slider, because the useful range spans seconds (an ability
 * cooldown) to days (a booster cookie), and no single slider step is usable across five orders of magnitude.
 *
 * [parse] is deliberately lenient about what it accepts. [format] is only for reading: it leaves out the smaller units
 * and writes minutes as a clock, `"12:34"`, neither of which can be typed back in. A text field shows [exact] instead.
 */
object Duration {

    private const val SECOND = 1000L
    private const val MINUTE = 60 * SECOND
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    /** The longest duration accepted, matching the clamp the reminder normalizer applies. */
    const val MAX_MS: Long = 7 * DAY

    /**
     * Parses `"90"`, `"90s"`, `"5m"`, `"2h30m"`, `"1d 12h"` into milliseconds, or null if it is not a
     * duration. A bare number is read as seconds, which is what someone typing `30` into a delay field means.
     *
     * Returns null rather than throwing, and rather than silently clamping: the caller is a `validate` hook
     * that needs to tell the difference between "unparseable" and "out of range" to say which is wrong.
     */
    fun parse(raw: String): Long? {
        val text = raw.trim().lowercase(Locale.ROOT).replace(" ", "")
        if (text.isEmpty()) return null

        // A bare number is seconds. Checked for digits first, since Java takes "4d" for the number 4.0 as well.
        if (text.all { it.isDigit() || it == '.' }) {
            val seconds = text.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
            return (seconds * SECOND).roundToLong()
        }

        var total = 0L
        var digits = StringBuilder()
        var sawUnit = false
        for (ch in text) {
            when {
                ch.isDigit() || ch == '.' -> digits.append(ch)
                else -> {
                    val amount = digits.toString().toDoubleOrNull() ?: return null
                    if (!amount.isFinite() || amount < 0) return null
                    val unit = when (ch) {
                        'd' -> DAY
                        'h' -> HOUR
                        'm' -> MINUTE
                        's' -> SECOND
                        else -> return null
                    }
                    total += (amount * unit).roundToLong()
                    digits = StringBuilder()
                    sawUnit = true
                }
            }
        }
        // Trailing digits with no unit ("2h30") would be ambiguous, and a lone unit ("m") carries no amount.
        if (digits.isNotEmpty() || !sawUnit) return null
        return total
    }

    /**
     * Writes a duration the way somebody would type it: `"1m"`, `"2h30m"`, `"1d3h20m"`, `"0s"`. Nothing is left out, and
     * [parse] reads it back as the same one.
     */
    fun exact(ms: Long): String {
        if (ms <= 0) return "0s"
        return buildString {
            var rest = ms
            for ((unit, length) in listOf('d' to DAY, 'h' to HOUR, 'm' to MINUTE)) {
                if (rest >= length) append(rest / length).append(unit)
                rest %= length
            }
            if (rest > 0) append(BigDecimal.valueOf(rest, 3).stripTrailingZeros().toPlainString()).append('s')
        }
    }

    /**
     * Renders a countdown at the coarsest useful precision: `"4d 03h"`, `"2h 05m"`, `"12:34"`, `"47s"`.
     *
     * Two units at most, because this is read at a glance from a HUD panel — knowing a cookie has `3d 07h`
     * left is the whole answer, and the seconds digit changing twenty times a second is noise that would
     * also defeat the render model's change detection.
     */
    fun format(ms: Long): String {
        if (ms <= 0) return "0s"
        val days = ms / DAY
        val hours = (ms % DAY) / HOUR
        val minutes = (ms % HOUR) / MINUTE
        val seconds = (ms % MINUTE) / SECOND
        return when {
            days > 0 -> String.format(Locale.ROOT, "%dd %02dh", days, hours)
            hours > 0 -> String.format(Locale.ROOT, "%dh %02dm", hours, minutes)
            minutes > 0 -> String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
            else -> "${seconds}s"
        }
    }
}

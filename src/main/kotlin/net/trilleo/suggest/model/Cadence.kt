package net.trilleo.suggest.model

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * How long the player usually leaves between two uses of the same line.
 *
 * Skyblock runs on timers: the Dark Auction, the forge, garden visitors, commissions. A command tied to one is used
 * once, then not wanted at all, then wanted again after about the same wait. Frequency and recency both get that
 * wrong, because right after use they are at their highest.
 *
 * Kept as a running mean and variance of the *logarithm* of the gap. Waits are proportional things: five minutes
 * against ten is the same kind of difference as an hour against two.
 */
class Gap {
    var n: Int = 0
    var mean: Double = 0.0
    var spread: Double = 0.0
}

object Cadence {

    /** Folds one more wait into [gap]. Waits too short or too long to be a rhythm are ignored. */
    fun observe(gap: Gap, last: Long, now: Long) {
        val wait = now - last
        if (last <= 0L || wait < SHORTEST_MS || wait > LONGEST_MS) return
        val x = ln(wait.toDouble())
        gap.n++
        // An ordinary running average at first, then an exponential one, so a rhythm that changes is followed.
        val rate = maxOf(1.0 / gap.n, FOLLOW)
        val delta = x - gap.mean
        gap.mean += rate * delta
        gap.spread = (1 - rate) * (gap.spread + rate * delta * delta)
    }

    /**
     * Whether this line is due, from -1 (just used, not wanted yet) through 0 (no rhythm, or no opinion) to 1
     * (about now).
     *
     * Scaled by how regular the rhythm is, so a line used at random says nothing. Once well overdue it fades back to
     * nothing rather than staying at 1: a timer missed by hours is not being kept any more.
     */
    fun due(gap: Gap, last: Long, now: Long): Double {
        if (gap.n < FEWEST || last <= 0L || now <= last) return 0.0
        val deviation = sqrt(gap.spread.coerceAtLeast(0.0))
        val regular = exp(-deviation) * gap.n / (gap.n + FEWEST)
        val z = (ln((now - last).toDouble()) - gap.mean) / deviation.coerceAtLeast(STEADIEST)
        val value = when {
            !z.isFinite() -> 0.0
            z < DUE_FROM -> ((z - DUE_FROM) / 2.0).coerceAtLeast(-1.0)
            z <= OVERDUE_FROM -> 1.0
            else -> (1.0 - (z - OVERDUE_FROM) / 2.0).coerceAtLeast(0.0)
        }
        return value * regular
    }

    /** Under twenty seconds is a repeat, not a rhythm. */
    private const val SHORTEST_MS = 20_000L

    /** Over four hours the gap mostly measures sleep. */
    private const val LONGEST_MS = 4L * 60 * 60 * 1000

    private const val FEWEST = 3
    private const val FOLLOW = 0.15

    /** The least spread assumed, so three identical waits do not become a rhythm accurate to the second. */
    private const val STEADIEST = 0.2

    private const val DUE_FROM = -0.75
    private const val OVERDUE_FROM = 1.5
}

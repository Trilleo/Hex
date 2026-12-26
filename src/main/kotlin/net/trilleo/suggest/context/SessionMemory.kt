package net.trilleo.suggest.context

import net.trilleo.suggest.context.SessionMemory.HOP_MS

/**
 * The part of the context that is about *this* session rather than about the world — what you have just run, and how
 * long you have been here.
 *
 * Deliberately not persisted. "The last command you ran" is meaningless across a restart, and carrying it
 * over would have the model open every session by predicting the continuation of whatever you happened to be
 * doing when you quit yesterday.
 *
 * **Changing island is not a new session.** On Hypixel every island is its own server, so each warp disconnects and
 * joins again. Forgetting at that point forgets the warp itself, at the exact moment what follows a warp is about to
 * happen. So a join counts as a *hop*, and changes nothing, when it is the same server within [HOP_MS].
 *
 * **A command stops being "the last one" after a while.** What you ran two hours ago is not what this command follows.
 */
object SessionMemory {

    private class Ran(val key: String, val at: Long)

    /** The last few commands, oldest first. */
    private val ran = ArrayDeque<Ran>()

    private var server: String? = null
    private var lastSeen: Long = 0L

    /** Ticks since the session began, saturating at [SETTLED_TICKS] so it cannot overflow a long session. */
    private var ticks: Int = 0

    /** The most recent command key, or null when there is none recent enough. Feeds [ContextSnapshot.PREV1]. */
    fun prev1(now: Long): String? = ran.lastOrNull()?.takeIf { fresh(it.at, now) }?.key

    /** The one before that, or null when it was not part of the same stretch. Feeds [ContextSnapshot.PREV2]. */
    fun prev2(now: Long): String? {
        val last = ran.lastOrNull()?.takeIf { fresh(it.at, now) } ?: return null
        return ran.getOrNull(ran.size - 2)?.takeIf { fresh(it.at, last.at) }?.key
    }

    private fun fresh(at: Long, now: Long): Boolean = now - at in 0..ROUTINE_MS

    /**
     * The player joined [address]. Returns true when this is a hop within the same session, and starts a new session
     * otherwise.
     */
    fun join(address: String?, now: Long): Boolean {
        val hop = address != null && address == server && now - lastSeen in 0..HOP_MS
        if (!hop) reset()
        server = address
        lastSeen = now
        return hop
    }

    /** Clears everything. */
    fun reset() {
        ran.clear()
        ticks = 0
        server = null
        lastSeen = 0L
    }

    /** One client tick, while in a world. */
    fun tick(now: Long) {
        lastSeen = now
        if (ticks < SETTLED_TICKS) ticks++
    }

    /** Records that [key] was just run. */
    fun note(key: String, now: Long) {
        ran += Ran(key, now)
        while (ran.size > REMEMBERED) ran.removeFirst()
    }

    /** Takes back the last [note] of [key], for a command that turned out not to have run. */
    fun retract(key: String) {
        val index = ran.indexOfLast { it.key == key }
        if (index >= 0) ran.removeAt(index)
    }

    /** Which phase of the session this is, as [ContextSnapshot.SESSION]'s value. */
    fun phase(): String = when {
        ticks < JOINED_TICKS -> "joined"
        ticks < SETTLED_TICKS -> "early"
        else -> "settled"
    }

    /**
     * Fifteen seconds. The window in which the commands people run are overwhelmingly *arrival* commands —
     * `/is`, `/warp`, `/pl` — rather than whatever they came online to do.
     */
    private const val JOINED_TICKS = 20 * 15

    /** Three minutes, after which one session looks like any other and the feature stops distinguishing. */
    private const val SETTLED_TICKS = 20 * 180

    /** Ten minutes. Past this, the previous command is something that happened earlier, not something being continued. */
    private const val ROUTINE_MS = 10L * 60 * 1000

    /** Longer than any island takes to load, and short enough that coming back from a break is a fresh start. */
    private const val HOP_MS = 45_000L

    private const val REMEMBERED = 8
}

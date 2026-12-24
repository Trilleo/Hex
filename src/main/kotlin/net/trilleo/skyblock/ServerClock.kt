package net.trilleo.skyblock

/**
 * Counts the *server's* ticks, for anything that has to keep time with what the server does.
 *
 * A client ticks 20 times a second whatever happens. A lagging server does not, and water, countdowns and cooldowns
 * on it run slow with it, so a countdown kept in client ticks or real time reaches zero too early. Hypixel sends one
 * ping packet every tick, which makes counting those a clock that stands still exactly when the server does.
 *
 * A server that does not send them is noticed by there being too few, and the client's own ticks are counted
 * instead. Either way [now] only ever goes up.
 *
 * The pings come from `ClientCommonPacketListenerMixin`, and [tick] from [net.trilleo.feature.Features]. Both run on
 * the client thread.
 */
object ServerClock {
    /** Ticks counted so far. Only differences mean anything. */
    var now: Int = 0
        private set

    /** Whether [now] is counting the server's ticks rather than the client's. */
    var synced: Boolean = false
        private set

    private var pings = 0
    private var pingsInWindow = 0
    private var ticksInWindow = 0
    private var silence = 0
    private var floods = 0

    fun onPing() {
        pings++
    }

    fun tick() {
        val heard = pings
        pings = 0
        silence = if (heard == 0) silence + 1 else 0
        now += if (synced) heard else 1

        pingsInWindow += heard
        if (++ticksInWindow >= WINDOW) {
            val flood = pingsInWindow > WINDOW * 3 / 2
            floods = if (flood) floods + 1 else 0
            // About one a tick. A server catching up after a stall sends a burst, which is still one a tick, so it
            // takes several bursts in a row to decide that these pings are something else.
            if (!flood && pingsInWindow >= WINDOW / 2) synced = true
            else if (floods > FLOOD_LIMIT) synced = false
            pingsInWindow = 0
            ticksInWindow = 0
        }
        // A stall is a few seconds at most. Longer than that and there are no pings to wait for.
        if (silence > SILENCE_LIMIT) synced = false
    }

    /** Forgets what is known about the server, on leaving it. [now] keeps counting from where it was. */
    fun reset() {
        synced = false
        pings = 0
        pingsInWindow = 0
        ticksInWindow = 0
        silence = 0
        floods = 0
    }

    private const val WINDOW = 20
    private const val FLOOD_LIMIT = 3
    private const val SILENCE_LIMIT = 100
}

package net.trilleo.suggest.context

import java.util.*

/** Names a server the same way however the player reaches it. */
object Servers {

    const val HYPIXEL: String = "hypixel.net"

    const val SINGLEPLAYER: String = "single"

    /**
     * [address] without its port, lower-cased, and with every Hypixel address read as one.
     *
     * `mc.hypixel.net`, `hypixel.net` and the regional and fallback addresses all lead to the same place, and a player
     * who switches between them has not changed servers.
     */
    fun canonical(address: String): String {
        val host = address.trim().substringBefore(':').trimEnd('.').lowercase(Locale.ROOT)
        return if (host == HYPIXEL || host.endsWith(".$HYPIXEL")) HYPIXEL else host
    }
}

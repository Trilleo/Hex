package net.trilleo.suggest.context

import net.minecraft.client.Minecraft
import net.trilleo.skyblock.TabList
import java.util.*

/**
 * Who is here, by name, for completing a name.
 *
 * Vanilla completes the account names on the player list, which on Skyblock are the wrong thing to read. Hypixel builds
 * its widgets out of made-up entries called `!A-a`, `!A-b` and so on, and writes the text of each line, the names of the
 * real players among them, into what the entry *displays*. So vanilla offers eighty entries nobody could message and not
 * one of the players standing around. This reads the names from every place they really are:
 *
 *  - the account names on the list, without the made-up ones, which is all there is to it on an ordinary server;
 *  - the list's displayed text, where Skyblock writes `[212] Notch`;
 *  - the players in sight, for anyone who has turned that widget off.
 */
object OnlinePlayers {

    /** Everyone here, the player included, in no particular order and without repeats. */
    fun names(client: Minecraft): Collection<String> {
        val names = TreeSet(String.CASE_INSENSITIVE_ORDER)
        client.connection?.onlinePlayers?.forEach { info ->
            val profile = info.profile
            if (!isFiller(profile.name()) && !isNpc(profile.id())) names += profile.name()
        }
        TabList.lines.forEach { line -> named(line)?.let { names += it } }
        client.level?.players()?.forEach { player ->
            val profile = player.gameProfile
            if (!isNpc(profile.id()) && NAME.matches(profile.name())) names += profile.name()
        }
        return names
    }

    /** The same without the player, who is nobody's idea of someone to invite. */
    fun others(client: Minecraft): Collection<String> {
        val own = client.player?.gameProfile?.name() ?: return names(client)
        return names(client).filterNot { it.equals(own, ignoreCase = true) }
    }

    /** Whether [name] is one of the entries Hypixel fills the player list with rather than somebody's name. */
    fun isFiller(name: String): Boolean = name.startsWith('!') && FILLER.matches(name)

    /** The player a line of the list is about, or null when it is about something else. */
    fun named(line: String): String? = PLAYER_LINE.find(line)?.groupValues?.get(1)

    /** Hypixel gives its NPCs version 2 ids. Accounts have version 4, and offline ones version 3. */
    private fun isNpc(id: UUID): Boolean = id.version() == 2

    private val FILLER = Regex("^![A-Z]-[a-z]$")
    private val NAME = Regex("^[A-Za-z0-9_]{2,16}$")

    /**
     * `[212] Notch`, whatever rank comes before the name and whatever emblem or class comes after it.
     *
     * The level is what makes it a player: a pet is `[Lvl 100]`, and no other line opens with a bare number in brackets.
     */
    private val PLAYER_LINE = Regex("^\\s*\\[\\d{1,4}] (?:\\[[A-Za-z+]+] )*([A-Za-z0-9_]{2,16})(?=\\s|$)")
}

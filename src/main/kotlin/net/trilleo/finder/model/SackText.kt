package net.trilleo.finder.model

import java.util.*

/** An amount of one item in a sack. */
data class SackEntry(val id: String?, val name: String, val count: Int)

/** One line of a sack message: [amount] more or, when negative, fewer of [name], in any of [sacks]. */
data class SackChange(val amount: Int, val name: String, val sacks: List<String>)

/**
 * What one `[Sacks]` message says.
 *
 * @property cutShort Hypixel summed up some of the changes as "other items", so which ones is not known.
 * @property windowMillis how far back the changes go: `(Last 5s.)`.
 */
data class SackMessage(val changes: List<SackChange>, val cutShort: Boolean, val windowMillis: Long)

/**
 * The text of the sacks: the lore of the items in a sack menu, and the chat message Hypixel sends when something went
 * in or out. Every line has been through [net.trilleo.util.TextClean.strip].
 */
object SackText {

    private const val AMOUNT = """([\d,.]+[kKmMbB]?)"""

    /** `Stored: 28,183/60.5k` */
    private val STORED = Regex("""^Stored: $AMOUNT/.*$""")

    /** `Rough: 78,999 (78,999)`, one line for each quality of a gemstone. */
    private val GEM_QUALITY = Regex("""^(Rough|Flawed|Fine|Flawless|Perfect): $AMOUNT(?: \(.*\))?$""")

    /** `Amount: 5,968`, when the gemstone sack is filtered to one quality. */
    private val GEM_AMOUNT = Regex("""^Amount: $AMOUNT(?: \(.*\))?$""")

    /** `Rough Jade Gemstone`, `Topaz Gemstones`. */
    private val GEM_NAME = Regex("""^(?:(Rough|Flawed|Fine|Flawless|Perfect) )?(\S+) Gemstones?$""")

    /** `II: 12/64`, one line for each level of a rune. */
    private val RUNE_LEVEL = Regex("""^(I{1,3}): $AMOUNT/.*$""")

    private val CHAT_PREFIX = "[Sacks]"
    private val CHAT_WINDOW = Regex("""\(Last (\d+)s\.?\)""")

    /** `+14 Cobblestone (Mining Sack)`, in the text shown when hovering the message. */
    private val CHAT_CHANGE = Regex("""^([+-][\d,]+) (.+) \(([^()]+)\)$""")
    private const val CHAT_REST = "other items"

    /** The two answers to `/getfromsacks`. */
    private val MOVED = Regex("""^Moved ([\d,]+) (.+) from your Sacks to your inventory\.?$""")
    private val NONE_LEFT = Regex("""^You have no (.+) in your Sacks!?$""")

    /** A symbol in front of a name, as gemstones and runes have in some places and not in others. */
    private val SYMBOL = Regex("""^[^\p{L}\p{N}\[(]+\s+""")

    /**
     * What an item of a sack menu says is stored, one entry each for the qualities of a gemstone or the levels of a
     * rune. Empty for a button. Entries of 0 are kept: they say that this sack holds the item, so a later message about
     * it can be counted.
     */
    fun entries(id: String?, name: String, lore: List<String>): List<SackEntry> {
        val lines = lore.map { it.trim() }
        GEM_NAME.matchEntire(plain(name))?.let { m ->
            val gem = m.groupValues[2]
            fun entry(quality: String, amount: String): SackEntry? = number(amount)?.let {
                SackEntry("${quality}_${gem}_GEM".uppercase(Locale.ROOT), "$quality $gem Gemstone", it)
            }

            val byQuality = lines.mapNotNull { GEM_QUALITY.matchEntire(it) }
                .mapNotNull { entry(it.groupValues[1], it.groupValues[2]) }
            if (byQuality.isNotEmpty()) return byQuality
            val quality = m.groupValues[1]
            val amount = lines.firstNotNullOfOrNull { GEM_AMOUNT.matchEntire(it) }?.groupValues?.get(1)
            if (quality.isNotEmpty() && amount != null) return listOfNotNull(entry(quality, amount))
        }
        lines.firstNotNullOfOrNull { STORED.matchEntire(it) }?.let { m ->
            return listOfNotNull(number(m.groupValues[1])?.let { SackEntry(id, plain(name), it) })
        }
        return lines.mapNotNull { RUNE_LEVEL.matchEntire(it) }.mapNotNull { m ->
            number(m.groupValues[2])?.let { SackEntry(id, "${plain(name)} ${m.groupValues[1]}", it) }
        }
    }

    /** Whether a chat line is a sack message at all. */
    fun isMessage(line: String): Boolean = line.trimStart().startsWith(CHAT_PREFIX)

    /**
     * Reads a sack message. The line itself only says `+14 items, -1 item. (Last 5s.)`; which items is in [hovers], the
     * texts shown when hovering its parts. Several parts can share one text, so equal ones count once.
     */
    fun message(line: String, hovers: Collection<String>): SackMessage {
        val changes = ArrayList<SackChange>()
        var cutShort = false
        for (hover in hovers.toSet()) {
            for (raw in hover.split('\n')) {
                val text = raw.trim()
                val m = CHAT_CHANGE.matchEntire(text)
                if (m == null) {
                    if (CHAT_REST in text) cutShort = true
                    continue
                }
                val amount = m.groupValues[1].replace(",", "").toIntOrNull() ?: continue
                changes += SackChange(amount, plain(m.groupValues[2]), m.groupValues[3].split(',').map { it.trim() })
            }
        }
        val seconds = CHAT_WINDOW.find(line)?.groupValues?.get(1)?.toLongOrNull() ?: DEFAULT_WINDOW_SECONDS
        return SackMessage(changes, cutShort, seconds * 1000)
    }

    /** How many of what `/getfromsacks` has just moved to the inventory, if that is what [line] says. */
    fun moved(line: String): Pair<Int, String>? = MOVED.matchEntire(line.trim())?.let { m ->
        number(m.groupValues[1])?.let { it to plain(m.groupValues[2]) }
    }

    /** The item [line] says there is none of in any sack, or null. */
    fun noneLeft(line: String): String? = NONE_LEFT.matchEntire(line.trim())?.let { plain(it.groupValues[1]) }

    private fun plain(name: String): String = name.trim().replace(SYMBOL, "")

    /** `28,183`, `60.5k` or `1.2M` as a number, or null. */
    fun number(text: String): Int? {
        val plain = text.trim().replace(",", "")
        val scale = when (plain.lastOrNull()?.lowercaseChar()) {
            'k' -> 1_000.0
            'm' -> 1_000_000.0
            'b' -> 1_000_000_000.0
            else -> 1.0
        }
        val digits = if (scale == 1.0) plain else plain.dropLast(1)
        val value = digits.toDoubleOrNull() ?: return null
        return Math.round(value * scale).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
    }

    private const val DEFAULT_WINDOW_SECONDS = 30L
}

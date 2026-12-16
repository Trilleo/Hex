package net.trilleo.chatshare

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.trilleo.skyblock.Sidebar
import net.trilleo.skyblock.SkyblockCalendar
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.util.TextClean
import java.util.*

/**
 * One piece of information the panel can put into a message.
 *
 * Each piece renders itself as a finished fragment — label and value together, `Server: m12AB` — through a
 * translation key, so the label is in the sender's language. The values themselves are not translated: island
 * and area names, the server id and the Skyblock date are Hypixel's own English text, read straight off the
 * scoreboard, and a teammate will recognise them in that form.
 *
 * [render] returns null when the piece has nothing honest to say right now — no sidebar yet, an empty hand —
 * and the message simply leaves it out rather than sending a placeholder.
 */
enum class SharePiece(val id: String) {
    COORDS("coords"),
    LOCATION("location"),
    SERVER("server"),
    HELD_ITEM("held_item"),
    DATE("date"),
    ;

    val label: Component get() = Component.translatable("hex.chat_share.piece.$id")

    /** This piece as message text, or null when it is unavailable. Reads live state: call it per refresh. */
    fun render(client: Minecraft): String? = when (this) {
        COORDS -> client.player?.blockPosition()?.let {
            Component.translatable("hex.chat_share.value.coords", it.x, it.y, it.z).string
        }

        LOCATION -> location()?.let { Component.translatable("hex.chat_share.value.location", it).string }
        SERVER -> server()?.let { Component.translatable("hex.chat_share.value.server", it).string }
        HELD_ITEM -> heldItem(client)?.let { Component.translatable("hex.chat_share.value.held_item", it).string }
        DATE -> date()?.let { Component.translatable("hex.chat_share.value.date", it).string }
    }

    private companion object {
        /**
         * The scoreboard's top line, `12/16/26 m12AB`: today's date, then the server the player is on. The id
         * is what someone types into `/warp`-adjacent lobby finders, and what a friend compares to their own.
         */
        val SERVER_LINE = Regex("""^\d{1,2}/\d{1,2}/\d{2}\s+([A-Za-z0-9]+)""")

        /** `Hub (Village)`, or just the island when the area is missing or names the same place. */
        fun location(): String? {
            val island = SkyblockLocation.island?.let(::titleCase)
            val area = SkyblockLocation.area?.let(::titleCase)
            return when {
                island == null -> area
                area == null || area.equals(island, ignoreCase = true) -> island
                else -> "$island ($area)"
            }
        }

        fun server(): String? = Sidebar.lines.firstNotNullOfOrNull { SERVER_LINE.find(it)?.groupValues?.get(1) }

        /** The held item's plain name, prefixed with the count for a stack: `64x Enchanted Diamond`. */
        fun heldItem(client: Minecraft): String? {
            val stack = client.player?.mainHandItem ?: return null
            if (stack.isEmpty) return null
            val name = TextClean.strip(stack.hoverName.string).trim().ifEmpty { return null }
            return if (stack.count > 1) "${stack.count}x $name" else name
        }

        /**
         * `Late Summer 14th, 3:40am`, written the way the scoreboard writes it. Hypixel's own format rather than
         * a localised one, because it is a Skyblock date: the reader checks it against their own sidebar.
         */
        fun date(): String? {
            val month = SkyblockCalendar.month ?: return null
            val day = SkyblockCalendar.day.takeIf { it > 0 } ?: return null
            val date = "${titleCase(month)} $day${ordinal(day)}"
            val hour = SkyblockCalendar.hour
            val minute = SkyblockCalendar.minute
            if (hour < 0 || minute < 0) return date
            val twelve = if (hour % 12 == 0) 12 else hour % 12
            val half = if (hour < 12) "am" else "pm"
            return String.format(Locale.ROOT, "%s, %d:%02d%s", date, twelve, minute, half)
        }

        fun ordinal(day: Int): String = when {
            day % 100 in 11..13 -> "th"
            day % 10 == 1 -> "st"
            day % 10 == 2 -> "nd"
            day % 10 == 3 -> "rd"
            else -> "th"
        }

        fun titleCase(text: String): String =
            text.split(' ').joinToString(" ") { word -> word.replaceFirstChar { it.titlecase(Locale.ROOT) } }
    }
}

package net.trilleo.chatshare

import net.minecraft.network.chat.Component

/**
 * Where a shared message goes, as the Hypixel command that puts it there.
 *
 * Every channel is a command rather than plain chat, and that includes [ALL]: plain chat goes to whichever
 * channel the player last picked with `/chat`, so typing into it while set to party would send "all chat"
 * coordinates to the party instead. `/ac` always means all chat, whatever `/chat` says.
 *
 * The commands are Hypixel's, not language, so they are not translated — only the names are.
 *
 * @property id stable key, stored in the config and used for the translation key.
 * @property command the command without its slash; the message (and for [PRIVATE], the player) follows it.
 */
enum class ShareChannel(val id: String, val command: String) {
    ALL("all", "ac"),
    PARTY("party", "pc"),
    GUILD("guild", "gc"),
    OFFICER("officer", "oc"),
    COOP("coop", "cc"),

    /** A direct message to one player; the only channel that needs a name. */
    PRIVATE("private", "msg"),
    ;

    val label: Component get() = Component.translatable("hex.chat_share.channel.$id")

    /** The channel after this one, wrapping round — what a click on the channel button moves to. */
    fun next(): ShareChannel = entries[(ordinal + 1) % entries.size]

    companion object {
        /** The channel stored as [id], or [PARTY] for anything unknown. */
        fun byId(id: String?): ShareChannel = entries.firstOrNull { it.id == id } ?: PARTY
    }
}

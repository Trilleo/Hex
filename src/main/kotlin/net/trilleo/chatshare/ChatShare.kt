package net.trilleo.chatshare

import net.minecraft.client.Minecraft

/**
 * Turns the panel's choices into a message and a command, and sends it.
 *
 * Kept apart from the screen so the composition rules — order, separator, length — have one home, and so the
 * preview the player reads is built by exactly the code that builds what is sent.
 */
object ChatShare {

    /** Between pieces. A symbol rather than a word, so it needs no translation. */
    private const val SEPARATOR = " | "

    /**
     * Hypixel's limit on one chat line, command included. A longer line is refused by the server outright, so
     * the message is cut to fit rather than lost.
     */
    const val MAX_LINE = 256

    /** A Minecraft account name: 1–16 letters, digits or underscores. */
    private val PLAYER_NAME = Regex("""^\w{1,16}$""")

    fun isValidTarget(name: String): Boolean = PLAYER_NAME.matches(name)

    /** The message body for [pieces], skipping any that are unavailable — empty when none are. */
    fun compose(client: Minecraft, pieces: Collection<SharePiece>): String =
        pieces.mapNotNull { it.render(client) }.joinToString(SEPARATOR)

    /**
     * The full command, without its slash, that sends [body] to [channel] — or null when it cannot be sent:
     * nothing to say, or a private message without a valid player name.
     */
    fun commandLine(channel: ShareChannel, target: String, body: String): String? {
        if (body.isBlank()) return null
        val prefix = when (channel) {
            ShareChannel.PRIVATE -> {
                if (!isValidTarget(target)) return null
                "${channel.command} $target "
            }

            else -> "${channel.command} "
        }
        // Minus one for the slash the client puts back in front.
        return prefix + body.take(MAX_LINE - 1 - prefix.length)
    }

    /** Sends [line], a command from [commandLine], as the player. */
    fun send(client: Minecraft, line: String) {
        client.player?.connection?.sendCommand(line)
    }
}

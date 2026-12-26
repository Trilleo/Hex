package net.trilleo.suggest.context

import net.trilleo.suggest.model.CommandParser
import java.util.*

/**
 * Commands chat has just put in front of the player: the ones behind messages that can be clicked.
 *
 * "[MVP+] Foo has invited you to join their party! Click here to join!" carries `/party accept Foo`. No model has to
 * work out what the answer is, because the server has written it down.
 *
 * **Offered, never run.** This only makes the line a candidate in the list. Clicking the message was always the
 * faster way; this is for hands that are already on the keyboard.
 *
 * Hypixel also hangs commands on things that are not questions, a social menu on every name in chat above all, and
 * uses throwaway codes the player was never meant to type. [accept] keeps those out.
 */
object ChatOffers {

    /** One offered line: as written, and when. */
    class Offer(val text: String, val at: Long)

    private val offers = LinkedHashMap<String, Offer>()

    /** Takes the [command] behind a clickable message. Returns whether it was one worth offering. */
    fun accept(command: String, now: Long): Boolean {
        val line = command.trim().removePrefix("/")
        if (line.isEmpty() || line.length > LONGEST) return false
        val tokens = line.split(' ')
        if (tokens[0].lowercase(Locale.ROOT) in NOISE) return false
        if (tokens.size > MOST_WORDS || tokens.any { !WORD.matches(it) || CODE.matches(it) }) return false
        // The parser decides what may be suggested the same way it decides what may be learned.
        if (CommandParser.parse(line)?.truncated != false) return false

        val key = line.lowercase(Locale.ROOT)
        offers.remove(key)
        offers[key] = Offer(line, now)
        while (offers.size > MOST) offers.remove(offers.keys.first())
        return true
    }

    /** How fresh each current offer is, from 1 just now down to 0, by lower-cased line. */
    fun current(now: Long): Map<String, Pair<String, Double>> {
        if (offers.isEmpty()) return emptyMap()
        offers.values.removeAll { now - it.at !in 0 until WINDOW_MS }
        return offers.mapValues { (_, offer) -> offer.text to 1.0 - (now - offer.at).toDouble() / (2 * WINDOW_MS) }
    }

    /** Drops an offer that has been taken up. */
    fun taken(key: String) {
        offers.remove(key)
    }

    fun reset() = offers.clear()

    /** Commands Hypixel attaches to ordinary messages, or uses to carry a click back to itself. */
    private val NOISE = setOf(
        "socialoptions", "viewprofile", "cb", "chatprompt", "selectnpcoption", "selectnpcdialogue", "show", "msg",
        "hypixelcommand:socialoptions", "dn", "locraw",
    )

    private val WORD = Regex("^[A-Za-z0-9_.:#\\-]{1,32}$")

    /** A generated id: long, and made of nothing but hex digits and dashes. */
    private val CODE = Regex("^(?=.*[0-9])[0-9a-fA-F\\-]{12,}$")

    /** A Hypixel invite lasts a minute, and is the longest-lived thing here. */
    private const val WINDOW_MS = 60_000L

    private const val LONGEST = 64
    private const val MOST_WORDS = 4
    private const val MOST = 6
}

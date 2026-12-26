package net.trilleo.skyblock

import java.util.*

/**
 * Where a rule applies, as the one string its config file and its text field hold: island names separated by commas,
 * lower-cased, or `""` for anywhere.
 *
 * A single name is simply a list of one, so a rule saved when it could only name one island reads the same as ever.
 */
object IslandList {
    /** No Hypixel island has one in its name. */
    const val SEPARATOR: Char = ','

    /** Puts what somebody typed, or wrote into a file, in the stored form. */
    fun normalize(raw: String): String = names(raw).joinToString("$SEPARATOR ")

    fun names(list: String): List<String> =
        list.split(SEPARATOR).map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct()

    /** Whether a rule for [list], in its stored form, applies on [island]. Null, for not knowing, is nowhere. */
    fun allows(list: String, island: String?): Boolean {
        if (list.isEmpty()) return true
        if (island == null) return false
        if (SEPARATOR !in list) return list == island
        return list.splitToSequence(SEPARATOR).any { it.trim() == island }
    }
}

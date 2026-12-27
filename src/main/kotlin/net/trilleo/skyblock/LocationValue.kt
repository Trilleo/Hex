package net.trilleo.skyblock

import net.minecraft.network.chat.Component
import java.util.*

/**
 * What a location setting in this mod may hold, and how that text is compared with where the player is.
 *
 * Every place a player can choose, whether a highlight's, a reminder's or a profile's, is stored as text of one form:
 *
 *  - **`"dwarven mines"`**: a whole island, lower-cased, by any name it has or once had. See [Islands].
 *  - **`"hub/village"`**: one area of an island, as the sidebar names it.
 *  - **`"hub, the end/dragon's nest"`**: any of several, for settings that take more than one.
 *  - **`""`**: anywhere, or not chosen yet.
 *
 * A place is one string rather than an island field and an area field, so a setting that could only name an island
 * before can name an area now without its file changing shape, and what an older Hex saved is read as it stands.
 * No island or area has a comma or a slash in its name.
 *
 * ### Adding a location setting to a feature
 *
 * Use `ConfigCategory.Builder.location`, which produces the row that opens
 * [net.trilleo.picker.gui.LocationPickerScreen], store what it gives, and ask [allows]. Do not hand-roll a field for it.
 */
object LocationValue {
    const val ANYWHERE: String = ""
    const val SEPARATOR: Char = ','
    const val AREA: Char = '/'

    /** Long enough for every island there is, and too short to paste an essay into. */
    const val MAX_LENGTH: Int = 1024

    /** Puts what somebody typed, or wrote into a file, in the stored form. */
    fun normalize(raw: String): String = entries(raw).joinToString("$SEPARATOR ")

    /** The places in [list], one by one. */
    fun entries(list: String): List<String> = list.split(SEPARATOR).map(::normalizeEntry).filter { it.isNotEmpty() }.distinct()

    private fun normalizeEntry(raw: String): String {
        val text = raw.trim().lowercase(Locale.ROOT)
        val slash = text.indexOf(AREA)
        if (slash < 0) return text
        return of(text.substring(0, slash), text.substring(slash + 1))
    }

    /** The entry for [area] on [island], or for all of the island without one. */
    fun of(island: String, area: String? = null): String {
        val place = island.trim().lowercase(Locale.ROOT)
        val part = area?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return if (part.isEmpty() || place.isEmpty()) place else "$place$AREA$part"
    }

    fun island(entry: String): String = entry.substringBefore(AREA)

    fun area(entry: String): String? = entry.substringAfter(AREA, "").takeIf { it.isNotEmpty() }

    /** Whether two entries mean one place, whatever each calls the island. */
    fun same(a: String, b: String): Boolean = a == b || Islands.same(island(a), island(b)) && area(a) == area(b)

    /**
     * Whether a rule for [list], in its stored form, applies [here]. Nothing named means everywhere, and not knowing
     * where the player is means nowhere.
     */
    fun allows(list: String, here: Here): Boolean {
        if (list.isEmpty()) return true
        if (here.place == null) return false
        if (SEPARATOR !in list) return isAt(list, here)
        return list.splitToSequence(SEPARATOR).any { isAt(it.trim(), here) }
    }

    /** Whether [here] is in one of the places in [list]. Unlike [allows], naming nothing means nowhere. */
    fun isIn(list: String, here: Here): Boolean = list.isNotEmpty() && allows(list, here)

    /**
     * The same with a third answer: null for "I cannot tell". That is the case where the player may be anywhere, and
     * where they are on the island of an area that is named but the sidebar does not say which area this is.
     */
    fun presence(list: String, here: Here): Boolean? = when {
        list.isEmpty() -> false
        here.place == null -> null
        allows(list, here) -> true
        here.area == null && entries(list).any { area(it) != null && Islands.same(island(it), here.place) } -> null
        else -> false
    }

    private fun isAt(entry: String, here: Here): Boolean {
        val place = here.place ?: return false
        val slash = entry.indexOf(AREA)
        if (slash < 0) return Islands.same(entry, place)
        val area = here.area ?: return false
        if (entry.length - slash - 1 != area.length || !entry.endsWith(area)) return false
        // Without an answer from Hypixel only the sidebar is left to go by, and it names the area alone.
        return here.island == null || Islands.same(entry.substring(0, slash), here.island)
    }

    /** What a button says for [list]: the place, or how many there are. */
    fun describe(list: String): Component {
        val entries = entries(list)
        return when (entries.size) {
            0 -> Component.translatable("hex.location.anywhere")
            1 -> Component.literal(title(entries.first()))
            else -> Component.translatable("hex.location.several", title(entries.first()), entries.size - 1)
        }
    }

    /** The same as plain text, for a line that is put together from words. */
    fun phrase(list: String): String = describe(list).string

    /** One entry as it is written: `Village (Hub)`. Hypixel's own names, which are the same in every language. */
    fun title(entry: String): String {
        val island = Islands.title(island(entry))
        return if (area(entry) == null) island else "${areaTitle(entry)} ($island)"
    }

    /** The area of [entry] as it is written, `Divan's Gateway`. */
    fun areaTitle(entry: String): String {
        val area = area(entry).orEmpty()
        return Islands.find(island(entry))?.areas?.firstOrNull { it.name.equals(area, ignoreCase = true) }?.name ?: Islands.titleCase(area)
    }
}

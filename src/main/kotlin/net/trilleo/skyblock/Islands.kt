package net.trilleo.skyblock

import net.trilleo.repo.LiveArea
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * One island.
 *
 * @property mode Hypixel's own id for the kind of server, `mining_3`.
 * @property title what it is called today, `Dwarven Mines`. Hypixel's own word, so it is never translated.
 * @property areas the areas known to be on it.
 */
class Island(val mode: String, val title: String, val areas: List<LiveArea>) {
    /** How a rule stores it. */
    val name: String = title.lowercase(Locale.ROOT)
}

/**
 * Which islands there are, and which names mean the same one.
 *
 * Hypixel renames islands now and then: Galatea is the Moonglade Marsh today, and the Gold Mine is the Golemforge. A
 * rule names its island by what it was called when it was made, so comparing names alone would quietly switch such a
 * rule off. What never changes is the [mode][Island.mode], so two names are the [same] when they lead to one mode.
 *
 * Names come from three places, the later ones winning: the list below, which also knows the former names, the live
 * repositories, and what Hypixel itself says when the player arrives somewhere.
 */
object Islands {

    /** Every island at the time of writing in the order a player meets them, with its present name first. */
    private val BUNDLED: List<Pair<String, List<String>>> = listOf(
        "dynamic" to listOf("Private Island"),
        "hub" to listOf("Hub"),
        "farming_1" to listOf("The Farming Islands"),
        "garden" to listOf("Garden"),
        "foraging_1" to listOf("The Park"),
        "foraging_2" to listOf("Moonglade Marsh", "Galatea"),
        "foraging_3" to listOf("Torrhus Canyon"),
        "fishing_1" to listOf("Backwater Bayou"),
        "lotus_atoll" to listOf("Lotus Atoll"),
        "safari" to listOf("Critter Safari", "Safari"),
        "mining_1" to listOf("Golemforge", "Gold Mine", "Gold Mines"),
        "mining_2" to listOf("Deep Caverns"),
        "mining_3" to listOf("Dwarven Mines"),
        "crystal_hollows" to listOf("Crystal Hollows"),
        "mineshaft" to listOf("Mineshaft", "Glacite Mineshafts", "Glacite Mineshaft"),
        "combat_1" to listOf("Spider's Den"),
        "combat_3" to listOf("The End"),
        "crimson_isle" to listOf("Crimson Isle"),
        "kuudra" to listOf("Kuudra", "Kuudra's Hollow"),
        "dungeon_hub" to listOf("Dungeon Hub"),
        "dungeon" to listOf("Catacombs", "Dungeon", "Dungeons"),
        "rift" to listOf("The Rift"),
        "winter" to listOf("Jerry's Workshop"),
        "dark_auction" to listOf("Dark Auction"),
    )

    /** What the sidebar says where it names a floor or a tier rather than an area. No repository lists these. */
    private val BUNDLED_AREAS: Map<String, List<LiveArea>> = mapOf(
        "dungeon" to (listOf("E") + (1..7).map { "F$it" } + (1..7).map { "M$it" }).map { LiveArea("The Catacombs ($it)", small = false) },
        "kuudra" to (1..5).map { LiveArea("Kuudra's Hollow (T$it)", small = false) },
    )

    /** Everything worked out from one set of live data. */
    private class Known(val from: SkyblockData, val islands: List<Island>, modes: Map<String, String>) {
        private val byMode = islands.associateBy { it.mode }
        private val modes = ConcurrentHashMap(modes)

        /** Names as they were asked for, since folding one on every comparison would add up. */
        private val keys = ConcurrentHashMap<String, String>()

        fun island(mode: String): Island? = byMode[mode]
        fun mode(name: String): String? = modes[fold(name)]
        fun key(name: String): String = keys.getOrPut(name) { mode(name) ?: fold(name) }
    }

    @Volatile
    private var known: Known? = null

    /** What Hypixel called an island in this session, by mode. */
    private val heard = ConcurrentHashMap<String, String>()

    /** Every island there is, in a sensible order. */
    val all: List<Island> get() = known().islands

    /** The island called [name], today or formerly, or null when there is none. */
    fun find(name: String): Island? = known().let { known -> known.mode(name)?.let(known::island) }

    /** Whether [a] and [b] are names of one island. Two names nobody knows are the same when they are spelled the same. */
    fun same(a: String, b: String): Boolean = a == b || known().let { it.key(a) == it.key(b) }

    /** Every name the island with this [mode] has or once had, today's first. */
    fun namesOf(mode: String): List<String> {
        val live = SkyblockRepo.data.islands.firstOrNull { it.mode == mode }?.names.orEmpty()
        return (listOfNotNull(known().island(mode)?.name) + live + BUNDLED.firstOrNull { it.first == mode }?.second.orEmpty().map { it.lowercase(Locale.ROOT) }).distinct()
    }

    /** What [name]'s island is called today, or [name] itself in title case when that is not known. */
    fun title(name: String): String = find(name)?.title ?: titleCase(name)

    /** Hypixel says the player is on an island with this [mode], which it calls [name]. Only news when that name is new. */
    internal fun heard(mode: String, name: String) {
        val title = name.trim()
        if (mode.isBlank() || title.isEmpty() || known().mode(title) == mode) return
        heard[mode] = title
        known = null
    }

    private fun known(): Known {
        val data = SkyblockRepo.data
        known?.let { if (it.from === data) return it }
        return build(data, heard).also { known = it }
    }

    private fun build(data: SkyblockData, heard: Map<String, String>): Known {
        val live = data.islands.associateBy { it.mode }
        val bundled = BUNDLED.toMap()
        val modes = HashMap<String, String>()
        // From the least to the most certain, since a name can move from one island to another.
        bundled.forEach { (mode, names) -> names.forEach { modes[fold(it)] = mode } }
        live.values.forEach { island -> island.names.forEach { modes[fold(it)] = island.mode } }
        bundled.forEach { (mode, names) -> if (mode !in live) modes[fold(names.first())] = mode }
        live.values.forEach { modes[fold(it.name)] = it.mode }
        heard.forEach { (mode, name) -> modes[fold(name)] = mode }

        val order = BUNDLED.map { it.first } + data.islands.map { it.mode } + heard.keys
        val islands = order.distinct().map { mode ->
            val areas = live[mode]?.areas.orEmpty().ifEmpty { BUNDLED_AREAS[mode].orEmpty() }
            Island(mode, heard[mode] ?: live[mode]?.title ?: bundled.getValue(mode).first(), areas)
        }
        return Known(data, islands, modes)
    }

    /** `The Spider's Den` and `spiders den` are one name to whoever types it. */
    private fun fold(name: String): String =
        name.trim().lowercase(Locale.ROOT).replace("'", "").replace("’", "").removePrefix("the ")

    /** `dwarven mines` as it would be written: `Dwarven Mines`. */
    fun titleCase(name: String): String {
        val out = StringBuilder(name.length)
        var start = true
        for (c in name) {
            out.append(if (start) c.uppercaseChar() else c)
            start = c == ' ' || c == '(' || c == '-' || c == '"'
        }
        return out.toString()
    }
}

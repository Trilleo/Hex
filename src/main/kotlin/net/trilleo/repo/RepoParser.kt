package net.trilleo.repo

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.trilleo.sync.ShardText
import net.trilleo.util.TextClean
import java.net.URI
import java.util.*

/**
 * Turns stored repository files into [SkyblockData]. The one place that knows what either repository looks like inside.
 *
 * **Every part is read on its own and may fail on its own.** These files belong to other people, who rearrange them
 * when it suits their mods. A file that has changed shape costs the features behind that file their live data and
 * leaves a line in [SkyblockData.problems]; everything else carries on.
 *
 * **Nothing is passed on unchecked.** What comes out of here ends up in the chat box and in the player's configs, so a
 * warp has to look like a warp and a block like a block, and a list much shorter than it has any business being is
 * taken for a broken file rather than for the news.
 *
 * Touches no part of the game, and is unit tested.
 */
object RepoParser {

    fun parse(snapshots: Map<RepoSource, RepoSnapshot>): SkyblockData {
        val problems = ArrayList<String>()

        /** Reads one part, or gives [otherwise] and says why. Nothing is said about a source that is not there. */
        fun <T> part(source: RepoSource, path: String, otherwise: T, read: (RepoSnapshot, JsonObject) -> T): T {
            val snapshot = snapshots[source] ?: return otherwise
            return runCatching {
                val text = snapshot.text(path) ?: error("missing")
                read(snapshot, JsonParser.parseString(text).asJsonObject)
            }.getOrElse {
                problems += "${source.title} $path: ${it.message ?: it.javaClass.simpleName}"
                otherwise
            }
        }

        val sky = part(RepoSource.SKYHANNI, RepoSource.ISLANDS, emptyMap(), ::islandTypes)
        val neu = part(RepoSource.NEU, RepoSource.NEU_ISLANDS, emptyList()) { _, json -> areaNames(json) }
        val islands = islands(sky, neu, snapshots[RepoSource.SKYHANNI]?.let { areas(it, problems) } ?: emptyMap())
        val nameOf = islands.associate { it.mode to it.name }

        var warps = part(RepoSource.SKYHANNI, RepoSource.WARPS, Warps.NONE) { _, json -> warps(json, sky) }
        // A second list, for when the better one is switched off or broken. Not merged with it: a word only one of
        // them has heard of is as likely to be a mistake as a discovery.
        if (warps.names.isEmpty()) {
            warps = part(RepoSource.NEU, RepoSource.NEU_ISLANDS, Warps.NONE) { _, json -> neuWarps(json, nameOf) }
        }

        val entries = snapshots[RepoSource.NEU]?.let(::entries) ?: emptyList()
        val (beings, items) = entries.map { it.item }.partition { BEING.containsMatchIn(it.name) }
        if (RepoSource.NEU in snapshots && items.size < FEWEST_ITEMS) problems += "NotEnoughUpdates items: only ${items.size}"

        return SkyblockData(
            warps = warps.places,
            warpNames = warps.names,
            islands = islands,
            items = ItemIndex(items),
            book = RecipeBook(entries.flatMap { it.recipes }),
            sackItems = part(RepoSource.NEU, RepoSource.SACKS, emptyList()) { _, json -> sacks(json) },
            contacts = part(RepoSource.NEU, RepoSource.CONTACTS, emptyList()) { _, json -> contacts(json) },
            shards = part(RepoSource.NEU, RepoSource.SHARDS, ShardIndex.EMPTY) { _, json -> shards(json) },
            materials = snapshots[RepoSource.NEU]?.let { materials(it, nameOf, problems) } ?: emptyList(),
            entities = (part(RepoSource.NEU, RepoSource.BESTIARY, emptyList()) { _, json -> mobs(json) } +
                    beings.map { it.name.replace(BEING, "") }).filter { it.length in 2..40 }.distinct().sorted(),
            commits = snapshots.mapValues { it.value.commit },
            problems = problems,
        )
    }

    // ---- islands and warps -------------------------------------------------------------------------------

    /**
     * SkyHanni's islands by its own name for them (`DWARVEN_MINES`), null for one without a mode. Those are not places
     * a player can be: a guest's view of an island, or "any".
     */
    private fun islandTypes(@Suppress("unused") snapshot: RepoSnapshot, json: JsonObject): Map<String, LiveIsland?> =
        json.getAsJsonObject("islands").entrySet().associate { (key, value) ->
            val island = value.asJsonObject
            key to island(island.text("api_name"), island.text("name"))
        }.atLeast(FEWEST_ISLANDS) { it.values.count { island -> island != null } }

    /** SkyHanni's names are the ones the game shows today. NEU's fill in for any island it has not got. */
    private fun islands(sky: Map<String, LiveIsland?>, neu: List<LiveIsland>, areas: Map<String, List<LiveArea>>): List<LiveIsland> {
        val others = neu.associateBy { it.mode }
        val first = sky.mapNotNull { (key, island) ->
            island?.let { LiveIsland(it.mode, it.name, it.title, it.names + others[it.mode]?.names.orEmpty(), areas[key].orEmpty()) }
        }
        return (first + neu).distinctBy { it.mode }
    }

    /** The areas of every island that has any, by SkyHanni's name for it. Written by [SlimGraph]. */
    private fun areas(snapshot: RepoSnapshot, problems: MutableList<String>): Map<String, List<LiveArea>> {
        val found = HashMap<String, List<LiveArea>>()
        snapshot.files.keys.filter { it.startsWith(RepoSource.GRAPHS) }.sorted().forEach { path ->
            runCatching {
                val json = JsonParser.parseString(snapshot.text(path)).asJsonObject
                fun read(key: String, small: Boolean) = json[key]?.asJsonArray.orEmpty().map { it.asString.trim() }
                    .filter(AREA::matches).map { LiveArea(it.replaceFirstChar(Char::uppercaseChar), small) }

                val key = path.removePrefix(RepoSource.GRAPHS).removeSuffix(".json")
                found.merge(PARTS[key] ?: key, read("areas", small = false) + read("small", small = true)) { a, b ->
                    (a + b).distinctBy { it.name }
                }
            }.onFailure { problems += "SkyHanni $path: ${it.message ?: it.javaClass.simpleName}" }
        }
        return found
    }

    private fun areaNames(json: JsonObject): List<LiveIsland> =
        json.getAsJsonObject("area_names").entrySet().mapNotNull { (mode, name) -> island(mode, name.asString) }
            .atLeast(FEWEST_ISLANDS) { it.size }

    private fun island(mode: String?, name: String?): LiveIsland? {
        if (mode == null || !WORD.matches(mode)) return null
        val title = TextClean.strip(name.orEmpty())
        val called = title.lowercase(Locale.ROOT)
        return if (ISLAND.matches(called)) LiveIsland(mode, called, title) else null
    }

    private class Warps(val places: List<LiveWarp>, val names: Set<String>) {
        companion object {
            val NONE = Warps(emptyList(), emptySet())
        }
    }

    /**
     * SkyHanni keeps two lists: every word `/warp` takes, and where some of them go. The first is the authority. The
     * second also names things that are not warps at all, such as `warpforge`, which is a command of its own.
     */
    private fun warps(json: JsonObject, islands: Map<String, LiveIsland?>): Warps {
        val names = (json["warpCommands"] ?: json["warp_commands"]).asJsonArray.map { it.asString.lowercase(Locale.ROOT) }
            .filterTo(LinkedHashSet(), WORD::matches).atLeast(FEWEST_WARPS) { it.size }
        val locations = (json["warpLocation"] ?: json["warp_location"])?.asJsonObject ?: JsonObject()

        val taken = HashSet<String>()
        val places = locations.entrySet().mapNotNull { (key, value) ->
            val location = value.asJsonObject
            val words = location["commands"]?.asJsonArray?.map { it.asString.lowercase(Locale.ROOT) }.orEmpty()
                .filter { it in names && taken.add(it) }
            val type = location.text("island")
            place(words, key, islands[type], type)
        }
        val alone = (names - taken).map { word ->
            // Nothing says where this goes, except that it is spelled like an island: `safari`.
            val (type, island) = islands.entries.firstOrNull { (type, island) -> island != null && isNameOf(word, type, island) }
                ?: return@map LiveWarp(listOf(word), null, arrival = false)
            LiveWarp(listOf(word), island?.name, arrival = type.isNotEmpty())
        }
        return Warps(places + alone, names)
    }

    private fun neuWarps(json: JsonObject, nameOf: Map<String, String>): Warps {
        val places = json.getAsJsonArray("island_warps").mapNotNull { element ->
            val warp = element.asJsonObject
            val first = warp.text("warp") ?: return@mapNotNull null
            val words = (listOf(first) + warp["aliases"]?.asJsonArray?.map { it.asString }.orEmpty())
                .map { it.lowercase(Locale.ROOT) }.filter(WORD::matches)
            val mode = warp.text("mode")
            place(words, first, nameOf[mode]?.let { LiveIsland(mode!!, it) }, mode)
        }
        return Warps(places, places.flatMapTo(LinkedHashSet()) { it.names }.atLeast(FEWEST_WARPS) { it.size })
    }

    private fun place(words: List<String>, key: String, island: LiveIsland?, type: String?): LiveWarp? {
        if (words.isEmpty()) return null
        val called = key.lowercase(Locale.ROOT)
        val first = words.firstOrNull { it == called } ?: words.first()
        val arrival = island != null && words.any { isNameOf(it, type.orEmpty(), island) }
        return LiveWarp(listOf(first) + (words - first), island?.name, arrival)
    }

    /**
     * Whether [word] is the island's own name, which is what the warp onto it is nearly always called. A spot within an
     * island is called after the spot.
     */
    private fun isNameOf(word: String, type: String, island: LiveIsland): Boolean {
        fun plain(name: String) = name.lowercase(Locale.ROOT).replace("'", "").replace(' ', '_').removePrefix("the_")
        val asked = plain(word)
        return asked == plain(type) || asked == plain(island.name) || asked == plain(island.mode)
    }

    // ---- items -------------------------------------------------------------------------------------------

    /** One item file: the item, and the recipes in it. A shop's are in the file of whoever keeps the shop. */
    private class Entry(val item: LiveItem, val recipes: List<LiveRecipe>)

    /** Written by [SlimItem]. A copy that an older build stored has neither looks, lore nor recipes in it. */
    private fun entries(snapshot: RepoSnapshot): List<Entry> = snapshot.files.mapNotNull { (path, content) ->
        if (!path.startsWith(RepoSource.ITEMS)) return@mapNotNull null
        runCatching {
            val json = JsonParser.parseString(String(content, Charsets.UTF_8)).asJsonObject
            val id = json.text("id") ?: return@runCatching null
            if (!ITEM_ID.matches(id)) return@runCatching null
            val (rarity, category) = kind(json.text("type").orEmpty())
            // Gemstones, runes and starred items wear a symbol in front, which only Hypixel's resource pack can draw.
            val name = json.text("name").orEmpty().replace(PET_LEVEL, "").trimStart { !it.isLetterOrDigit() }.trim()
            val item = LiveItem(
                id, name.ifEmpty { id }, rarity, category, json.text("wiki")?.takeIf(::isWiki),
                json["crafted"]?.asBoolean == true, json.text("needs").orEmpty(), look(json["look"]?.asJsonObject),
                json["lore"]?.asJsonArray?.map { it.asString }.orEmpty(),
            )
            Entry(item, json["recipes"]?.asJsonArray.orEmpty().mapNotNull { runCatching { recipe(item, it.asJsonObject) }.getOrNull() })
        }.getOrNull()
    }

    private fun look(json: JsonObject?): ItemLook? = ItemLook(
        item = json?.text("item")?.takeIf(BLOCK::matches) ?: return null,
        damage = json["damage"]?.asInt ?: 0,
        model = json.text("model").orEmpty(),
        skin = json.text("skin").orEmpty(),
        color = json["color"]?.asInt,
        glint = json["glint"]?.asBoolean == true,
    )

    private fun recipe(item: LiveItem, json: JsonObject): LiveRecipe? {
        val kind = LiveRecipe.Kind.of(json.text("k").orEmpty()) ?: return null
        val slots = json.getAsJsonArray("in").map { Ingredient.parse(it.asString) }
        val output = json.text("out")?.let(Ingredient::parse) ?: Ingredient(item.id, json["n"]?.asLong ?: 1)
        val ids = slots.mapNotNull { it?.id } + output.id
        if (slots.all { it == null } || !ids.all(ITEM_ID::matches)) return null
        return LiveRecipe(
            kind, output.id, output.amount, slots, json["s"]?.asLong ?: 0,
            seller = if (kind == LiveRecipe.Kind.SHOP) item.name.replace(BEING, "") else "",
            menu = if (kind == LiveRecipe.Kind.CRAFT || kind == LiveRecipe.Kind.FORGE) json.text("menu") ?: menu(item) else null,
        )
    }

    /** What `/viewrecipe` calls [item]. It has its own way to write the ones that come in kinds, and none for some. */
    private fun menu(item: LiveItem): String? {
        val name = item.id.substringBefore(';')
        val level = item.id.substringAfter(';', "")
        return when {
            level.isEmpty() -> item.id.replace(DAMAGE, ":$1")
            item.category == "PET" || name.endsWith("_RUNE") -> name
            item.look?.item != "minecraft:enchanted_book" -> null
            name.startsWith("ULTIMATE_") -> name
            else -> "ENCHANTED_BOOK_${name}_$level"
        }
    }

    private fun com.google.gson.JsonArray?.orEmpty() = this ?: com.google.gson.JsonArray()

    /**
     * What the last line of an item's lore says it is: `LEGENDARY DUNGEON SWORD` is a legendary sword.
     *
     * Dungeon gear is still the same gear, so the word goes, except from a DUNGEON ITEM, which is nothing without it.
     */
    internal fun kind(line: String): Pair<String, String> {
        val match = KIND.matchEntire(line.trim()) ?: return "" to ""
        val category = match.groupValues[2].trim()
        val plain = category.removePrefix("DUNGEON ").takeIf { it != "ITEM" } ?: category
        return match.groupValues[1].lowercase(Locale.ROOT) to plain
    }

    /** The one part of this a player can click, so it only ever leads to a wiki. */
    private fun isWiki(url: String): Boolean = runCatching {
        val uri = URI(url)
        uri.scheme == "https" && uri.userInfo == null && uri.host in WIKIS
    }.getOrDefault(false)

    private fun sacks(json: JsonObject): List<String> = json.getAsJsonObject("sacks").entrySet()
        .flatMap { (_, sack) -> sack.asJsonObject["contents"]?.asJsonArray?.map { it.asString }.orEmpty() }
        .filter { ITEM_ID.matches(it) && ';' !in it }
        // NEU cannot have a colon in a file name, so it writes INK_SACK:4 with a dash. The game does not.
        .map { id -> id.replace(DAMAGE, ":$1") }
        .distinct().sorted().atLeast(FEWEST_SACKED) { it.size }

    private fun contacts(json: JsonObject): List<String> = json.entrySet().flatMap { (name, contact) ->
        contact.asJsonObject["callNames"]?.asJsonArray?.map { it.asString } ?: listOf(name)
    }.map { it.trim().lowercase(Locale.ROOT) }.filter(WORD::matches).distinct().sorted()

    private fun shards(json: JsonObject): ShardIndex {
        val names = HashMap<String, String>()
        val attributes = HashMap<String, String>()
        json.getAsJsonArray("attributes").map { it.asJsonObject }.forEach { shard ->
            val id = shard.text("bazaarName")?.takeIf(SHARD_ID::matches) ?: return@forEach
            shard.text("displayName")?.let { names[ShardText.nameKey(it)] = id }
            shard.text("abilityName")?.let { attributes[ShardText.nameKey(it)] = id }
        }
        return ShardIndex(names, attributes).atLeast(FEWEST_SHARDS) { it.size }
    }

    // ---- blocks and mobs ---------------------------------------------------------------------------------

    private fun materials(snapshot: RepoSnapshot, nameOf: Map<String, String>, problems: MutableList<String>): List<LiveMaterial> =
        snapshot.files.keys.filter { it.startsWith(RepoSource.BLOCKS) }.sorted().mapNotNull { path ->
            runCatching {
                material(path.removePrefix(RepoSource.BLOCKS), JsonParser.parseString(snapshot.text(path)).asJsonObject, nameOf)
            }.getOrElse {
                problems += "NotEnoughUpdates $path: ${it.message ?: it.javaClass.simpleName}"
                null
            }
        }

    private fun material(file: String, json: JsonObject, nameOf: Map<String, String>): LiveMaterial? {
        // Block to the islands it means this on. No list means everywhere.
        val blocks = json.getAsJsonArray("blocks189").map { it.asJsonObject }.mapNotNull { block ->
            val id = block.text("itemId")?.takeIf(BLOCK::matches) ?: return@mapNotNull null
            id to block["onlyIn"]?.asJsonArray?.map { it.asString }?.toSet()
        }
        if (blocks.isEmpty()) return null

        val limited = blocks.mapNotNull { it.second }
        var modes = if (limited.isEmpty()) emptySet() else limited.reduce { a, b -> a intersect b }
        var kept = blocks
        if (limited.isNotEmpty() && modes.isEmpty()) {
            // No island has all of them, so take the one with the most and leave the rest out.
            val best = limited.flatten().groupingBy { it }.eachCount().maxBy { it.value }.key
            modes = setOf(best)
            kept = blocks.filter { it.second == null || best in it.second!! }
        }
        val islands = modes.mapNotNull(nameOf::get).sorted()
        // Limited to somewhere this has no name for. Offering it for everywhere would be wrong, so it is not offered.
        if (modes.isNotEmpty() && islands.isEmpty()) return null

        val group = when (file.substringBefore('/', "")) {
            "gemstones" -> LiveMaterial.Group.GEMSTONES
            "ores" -> LiveMaterial.Group.ORES
            else -> LiveMaterial.Group.MINING
        }
        val key = file.substringAfterLast('/').removeSuffix(".json").lowercase(Locale.ROOT)
        val name = TextClean.strip(json.text("name").orEmpty()).removeSuffix(" Gemstone").removeSuffix(" Ore")
        if (!WORD.matches(key) || name.isBlank()) return null
        return LiveMaterial(key, name, group, kept.map { it.first }.distinct(), islands)
    }

    /** Mobs are nested by island and sometimes by family, so this looks for them at any depth. */
    private fun mobs(json: JsonObject): List<String> {
        val names = TreeSet<String>()
        fun walk(element: JsonElement) {
            when {
                element.isJsonArray -> element.asJsonArray.forEach(::walk)
                element.isJsonObject -> element.asJsonObject.entrySet().forEach { (key, value) ->
                    if (key == "mobs" && value.isJsonArray) {
                        value.asJsonArray.filter { it.isJsonObject }.mapNotNull { it.asJsonObject.text("name") }
                            .mapTo(names, TextClean::strip)
                    }
                    walk(value)
                }
            }
        }
        walk(json)
        return names.toList().atLeast(FEWEST_MOBS) { it.size }
    }

    // ---- checks ------------------------------------------------------------------------------------------

    private fun JsonObject.text(key: String): String? =
        this[key]?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

    private fun <T> T.atLeast(fewest: Int, count: (T) -> Int): T {
        val found = count(this)
        if (found < fewest) error("only $found entries")
        return this
    }

    /** One word of a command, or an id made like one. */
    private val WORD = Regex("[a-z0-9_]{1,32}")
    private val ISLAND = Regex("[a-z][a-z' ]{1,39}")

    /** Free of what separates one place from the next in a config: see [net.trilleo.skyblock.LocationValue]. */
    private val AREA = Regex("(?=.*\\p{L})[\\p{L}\\p{N} '\"&.()\\-]{2,40}")

    /** Islands that SkyHanni keeps in more than one graph, which are one place to Hypixel. */
    private val PARTS = mapOf("GLACITE_TUNNELS" to "DWARVEN_MINES")
    private val ITEM_ID = Regex("[A-Z0-9_:;.\\-]{1,80}")
    private val SHARD_ID = Regex("SHARD_[A-Z0-9_]{1,60}")
    private val BLOCK = Regex("minecraft:[a-z0-9_]{1,60}")
    private val DAMAGE = Regex("-(\\d+)$")
    private val PET_LEVEL = Regex("^\\[Lvl [^]]*] ")

    /** NEU files NPCs, mobs and bosses among the items, as `Howling Spirit (Monster)`. */
    private val BEING = Regex(" \\((?:[A-Za-z ]+ )?(?:NPC|Monster|Creature|BOSS|MINIBOSS|Mayor)\\)$")
    private val KIND = Regex(
        "(?:a )?(?:SHINY )?(VERY SPECIAL|COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SUPREME|ULTIMATE|SPECIAL|ADMIN)" +
                "(?: ([A-Z][A-Z ]*?))?(?: a)?",
    )
    private val WIKIS = setOf("wiki.hypixel.net", "hypixelskyblock.minecraft.wiki", "hypixel-skyblock.fandom.com")

    // Well under what each held when this was written, and well over what a broken file would.
    private const val FEWEST_ISLANDS = 10
    private const val FEWEST_WARPS = 20
    private const val FEWEST_ITEMS = 1000
    private const val FEWEST_SACKED = 100
    private const val FEWEST_SHARDS = 50
    private const val FEWEST_MOBS = 50
}

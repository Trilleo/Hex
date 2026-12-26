package net.trilleo.repo

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.trilleo.util.TextClean

/**
 * A community data repository Hex reads Skyblock's facts from.
 *
 * These are the two the wider modding scene keeps current: NotEnoughUpdates' item repository, which Firmament,
 * Skyblocker and SkyHanni all read too, and SkyHanni's own constants. When Hypixel adds a warp or an item, somebody
 * adds it to one of them within days, and every mod that reads them knows about it without a release. Both are MIT
 * licensed. Only the *data* is used; Hex runs nothing out of either.
 *
 * **Which file a feature reads is decided here and in [RepoParser], nowhere else.** To use another one, let [wants]
 * keep it, give [SkyblockData] a view of it, and raise [RepoArchive.FORMAT] so that installations which have already
 * thrown it away fetch it.
 *
 * @property title a proper name, shown untranslated.
 * @property large whether its archive is big enough to be worth avoiding when only a few files have changed.
 */
enum class RepoSource(val owner: String, val repo: String, val branch: String, val title: String, val large: Boolean) {
    /** Small and hand-kept: which `/warp` names exist, and what Hypixel calls each island. */
    SKYHANNI("SkyHanniStudios", "SkyHanni-REPO", "main", "SkyHanni", large = false) {
        override fun wants(path: String): Boolean = path == WARPS || path == ISLANDS
    },

    /** Large, and mostly items: about nine thousand files of one item each. */
    NEU("NotEnoughUpdates", "NotEnoughUpdates-REPO", "master", "NotEnoughUpdates", large = true) {
        override fun wants(path: String): Boolean =
            path in NEU_CONSTANTS || path.endsWith(".json") && (path.startsWith(ITEMS) || path.startsWith(BLOCKS))

        override fun slim(path: String, content: ByteArray): ByteArray =
            if (path.startsWith(ITEMS)) slimItem(content) else content
    };

    /** Whether the file at [path] is worth keeping. Everything else is dropped as it is downloaded. */
    abstract fun wants(path: String): Boolean

    /** Cuts a wanted file down to what is read out of it, before it is stored. */
    open fun slim(path: String, content: ByteArray): ByteArray = content

    /** The name its file on disk goes by. */
    val fileName: String get() = name.lowercase()

    companion object {
        const val WARPS = "constants/Warps.json"
        const val ISLANDS = "constants/misc/IslandType.json"

        const val ITEMS = "items/"
        const val BLOCKS = "mining/blocks/"
        const val NEU_ISLANDS = "constants/islands.json"
        const val SHARDS = "constants/attribute_shards.json"
        const val SACKS = "constants/sacks.json"
        const val BESTIARY = "constants/bestiary.json"
        const val CONTACTS = "constants/abiphone.json"

        private const val BOOK = "Enchanted Book"
        private val NEU_CONSTANTS = setOf(NEU_ISLANDS, SHARDS, SACKS, BESTIARY, CONTACTS)

        /**
         * An item without its lore, its NBT and its recipes, which are nine tenths of the repository and nothing Hex
         * reads. The lore's last line stays: it is where Hypixel writes what kind of item it is.
         *
         * A file that does not parse comes back as an empty object rather than failing the download. One typo upstream
         * must not cost the other nine thousand items.
         */
        internal fun slimItem(content: ByteArray): ByteArray {
            val slim = JsonObject()
            runCatching {
                val item = JsonParser.parseString(String(content, Charsets.UTF_8)).asJsonObject
                slim.addProperty("id", item["internalname"].asString)
                val lore = item["lore"]?.asJsonArray.orEmpty().map { TextClean.strip(it.asString) }
                val name = TextClean.strip(item["displayname"].asString)
                // Every enchanted book is called that. Which one it is stands below the line about the anvil.
                val book = if (name == BOOK) lore.firstOrNull { it.isNotEmpty() && !it.startsWith("Combinable") } else null
                slim.addProperty("name", book ?: name)
                lore.lastOrNull()?.let { slim.addProperty("type", it) }
                item["info"]?.asJsonArray?.firstOrNull { it.asString.startsWith("https://") }
                    ?.let { slim.addProperty("wiki", it.asString) }
                val crafted = item.has("recipe") || item["recipes"]?.asJsonArray.orEmpty().any {
                    (it.asJsonObject["type"]?.asString ?: "crafting") == "crafting"
                }
                if (crafted) slim.addProperty("crafted", true)
            }.onFailure { return "{}".toByteArray() }
            return slim.toString().toByteArray(Charsets.UTF_8)
        }

        private fun com.google.gson.JsonArray?.orEmpty() = this ?: com.google.gson.JsonArray()
    }
}

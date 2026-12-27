package net.trilleo.repo

/**
 * A community data repository Hex reads Skyblock's facts from.
 *
 * These are the two the wider modding scene keeps current: NotEnoughUpdates' item repository, which Firmament,
 * Skyblocker and SkyHanni all read too, and SkyHanni's own constants. When Hypixel adds a warp or an item, somebody
 * adds it to one of them within days, and every mod that reads them knows about it without a release. Both are MIT
 * licensed. Only the *data* is used; Hex runs nothing out of either.
 *
 * **Which file a feature reads is decided here and in [RepoParser], nowhere else.** To use another one, let [wants]
 * keep it, give [SkyblockData] a view of it, and raise its [format] so that installations which have already thrown it
 * away fetch it.
 *
 * @property title a proper name, shown untranslated.
 * @property large whether its archive is big enough to be worth avoiding when only a few files have changed.
 * @property format raised whenever [wants] or [slim] changes what a stored copy holds, which has every installation
 *   download that source again. Each has its own, so that one more small file does not cost anyone the large archive.
 */
enum class RepoSource(
    val owner: String, val repo: String, val branch: String, val title: String, val large: Boolean, val format: Int,
) {
    /**
     * Small and hand-kept: which `/warp` names exist, what Hypixel calls each island, and which areas are on it.
     *
     * Format 3: with the areas.
     */
    SKYHANNI("SkyHanniStudios", "SkyHanni-REPO", "main", "SkyHanni", large = false, format = 3) {
        override fun wants(path: String): Boolean =
            path == WARPS || path == ISLANDS || path.startsWith(GRAPHS) && path.endsWith(".json")

        override fun slim(path: String, content: ByteArray): ByteArray =
            if (path.startsWith(GRAPHS)) SlimGraph.cut(content) else content
    },

    /**
     * Large, and mostly items: about nine thousand files of one item each.
     *
     * Format 2: items with their recipes, their looks and their lore.
     */
    NEU("NotEnoughUpdates", "NotEnoughUpdates-REPO", "master", "NotEnoughUpdates", large = true, format = 2) {
        override fun wants(path: String): Boolean =
            path in NEU_CONSTANTS || path.endsWith(".json") && (path.startsWith(ITEMS) || path.startsWith(BLOCKS))

        override fun slim(path: String, content: ByteArray): ByteArray =
            if (path.startsWith(ITEMS)) SlimItem.cut(content) else content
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
        const val GRAPHS = "constants/island_graphs/"

        const val ITEMS = "items/"
        const val BLOCKS = "mining/blocks/"
        const val NEU_ISLANDS = "constants/islands.json"
        const val SHARDS = "constants/attribute_shards.json"
        const val SACKS = "constants/sacks.json"
        const val BESTIARY = "constants/bestiary.json"
        const val CONTACTS = "constants/abiphone.json"

        private val NEU_CONSTANTS = setOf(NEU_ISLANDS, SHARDS, SACKS, BESTIARY, CONTACTS)
    }
}

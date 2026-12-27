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

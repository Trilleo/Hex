package net.trilleo.sync

import net.trilleo.repo.SkyblockRepo
import org.slf4j.LoggerFactory

/**
 * Shard names to Hypixel item IDs, from the site's own list at `GET /v1/skyblock/shards`.
 *
 * The menus only ever show names (see [ShardText]), and a few shards are named differently from their IDs,
 * so guessing `SHARD_<NAME>` alone would upload some shards under IDs the site does not know. The site's
 * list carries each shard's `name` and the `attribute` it grants, so both spellings map to the right ID.
 *
 * Fetched lazily on [SyncThread] the first time a sync needs it, and kept for the session. A shard the list does not
 * have, or a list that could not be fetched, is looked up in the live Skyblock data ([SkyblockRepo]) instead. Failing
 * that too, the sync goes ahead on [ShardText.fallbackId] — the site skips any ID it does not recognise and says so,
 * which is better than holding back everything the player read — and the list is tried again later.
 */
internal object ShardCatalog {
    private val LOGGER = LoggerFactory.getLogger("hex/sync")

    private var byName: Map<String, String> = emptyMap()
    private var byAttribute: Map<String, String> = emptyMap()
    private var loadedFrom: String? = null
    private var attemptedFrom: String? = null
    private var lastAttempt = 0L

    /** The item ID for a shard name. */
    fun resolve(name: String): String {
        ensureLoaded()
        val key = ShardText.nameKey(name)
        val live = SkyblockRepo.data.shards
        return byName[key] ?: byAttribute[key] ?: live.byName(name) ?: live.byAttribute(name) ?: ShardText.fallbackId(name)
    }

    /**
     * The item ID of the shard that grants [attribute], or null when the list does not know it or could not be
     * fetched. No guessing here, unlike [resolve]: an attribute's name says nothing about its shard's ID.
     *
     * Kept apart from shard names on purpose — `Starborn` is both a shard and the attribute of a different
     * one, the Sun Fish.
     */
    fun attributeId(attribute: String): String? {
        ensureLoaded()
        return byAttribute[ShardText.nameKey(attribute)] ?: SkyblockRepo.data.shards.byAttribute(attribute)
    }

    private fun ensureLoaded() {
        val base = TrilleoApi.base()
        if (loadedFrom == base) return
        val now = System.currentTimeMillis()
        // A failed fetch is not retried on every sync, only after a while — unless the address changed.
        if (attemptedFrom == base && now - lastAttempt < RETRY_MILLIS) return
        attemptedFrom = base
        lastAttempt = now
        when (val result = TrilleoApi.call("GET", "/v1/skyblock/shards")) {
            is ApiResult.Ok -> {
                val names = HashMap<String, String>()
                val attributes = HashMap<String, String>()
                result.body.getAsJsonArray("items")?.forEach { element ->
                    val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
                    val id = item.stringOrNull("id") ?: return@forEach
                    item.stringOrNull("name")?.let { names[ShardText.nameKey(it)] = id }
                    item.stringOrNull("attribute")?.let { attributes[ShardText.nameKey(it)] = id }
                }
                if (names.isNotEmpty()) {
                    byName = names
                    byAttribute = attributes
                    loadedFrom = base
                }
            }

            is ApiResult.Error -> LOGGER.warn("Could not read the shard list: {}", result.error.code)
            is ApiResult.Network -> LOGGER.info("Could not read the shard list: {}", result.reason)
        }
    }

    private const val RETRY_MILLIS = 10 * 60 * 1000L
}

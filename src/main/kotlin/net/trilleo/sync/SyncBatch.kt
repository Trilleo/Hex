package net.trilleo.sync

/** How the site applies a list: `replace` sets everything left out to 0, `merge` changes only what is sent. */
enum class SyncMode(val apiName: String) {
    REPLACE("replace"),
    MERGE("merge"),
}

/** One list waiting to be sent: shard item ID to level or count, and how the site should apply it. */
data class ListPart(val mode: SyncMode, val entries: Map<String, Int>)

/**
 * The pure rules for combining reads that pile up before a sync goes out.
 *
 * Both rules keep the meaning of what the player saw. A newer complete read is the whole truth, so it
 * replaces whatever was waiting. A newer partial read only knows the shards it saw, so it is laid over what
 * was waiting — and a waiting complete list stays complete, its seen shards simply updated.
 */
object SyncBatch {

    /**
     * [next] combined into what was already waiting for the same list.
     *
     * [keepHigher] is for attribute levels, which only ever go up: a partial read never lowers a level that is
     * waiting, because the lower number can only be the older one — a Hunting Box page last read just before
     * a syphon, say, arriving after the syphon report. A complete read is still taken whole.
     */
    fun coalesce(waiting: ListPart?, next: ListPart, keepHigher: Boolean = false): ListPart {
        if (waiting == null || next.mode == SyncMode.REPLACE) return next
        val merged = LinkedHashMap(waiting.entries)
        next.entries.forEach { (id, value) ->
            merged[id] = if (keepHigher) maxOf(value, merged[id] ?: value) else value
        }
        return ListPart(waiting.mode, merged)
    }

    /**
     * The attribute levels a Hunting Box read shows, by shard ID.
     *
     * Each shard's candidate lore lines (see [ShardText.heldAttributeLines]) are tried in every reading
     * [ShardText.splitLevel] offers, and a level is kept only when [attributeId] says that attribute belongs
     * to this very shard. A line that merely looks like an attribute, or an attribute the shard list does not
     * know, gives nothing rather than a wrong level.
     */
    fun heldLevels(
        attributes: Map<String, List<String>>,
        shardId: (String) -> String,
        attributeId: (String) -> String?,
    ): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        attributes.forEach { (shard, lines) ->
            val id = shardId(shard)
            val level = lines.firstNotNullOfOrNull { line ->
                ShardText.splitLevel(line).firstOrNull { (name, _) -> attributeId(name) == id }?.second
            } ?: return@forEach
            out[id] = level
        }
        return out
    }

    /**
     * Splits the two waiting lists into requests. One request carries one `mode` for both lists, so two lists
     * with different modes go as two requests; a list left out of a request is untouched by it.
     */
    fun requests(levels: ListPart?, held: ListPart?): List<Pair<ListPart?, ListPart?>> = when {
        levels == null && held == null -> emptyList()
        levels == null || held == null || levels.mode == held.mode -> listOf(levels to held)
        else -> listOf(levels to null, null to held)
    }
}

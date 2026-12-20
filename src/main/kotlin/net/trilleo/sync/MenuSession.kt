package net.trilleo.sync

/**
 * What one visit to a shard menu read, across however many of its pages the player looked at.
 *
 * @property entries shard name to level (Attribute Menu) or count (Hunting Box).
 * @property complete every page was seen and no search narrowed any of them, so [entries] is the whole list.
 *   Only a complete read may be sent as `replace`, which sets everything left out to 0.
 * @property attributes Hunting Box only: shard name to the lore lines that may name its attribute and level,
 *   such as `Yummy X`. Which of them is real is settled against the shard list when the read is sent.
 */
data class MenuSnapshot(
    val menu: ShardMenu,
    val entries: Map<String, Int>,
    val complete: Boolean,
    val attributes: Map<String, List<String>> = emptyMap(),
)

/**
 * Accumulates the pages of one menu visit until the player closes it or leaves for another screen.
 *
 * Paging through a Hypixel menu opens a new container each time, titled `(2/3) …`, so a visit is a run of
 * screens of the same menu. Each page keeps only its latest read: items arrive over several ticks and can
 * change while open, and the last read is the one closest to what the player left the menu showing.
 *
 * **Syphoned to nothing.** Syphoning every last shard of a kind takes its item out of the Hunting Box, so a
 * partial read would simply not mention it and the site would keep the old count. A shard that was on a page,
 * is gone from every page now, *and* was named in a syphon report during this visit is counted as 0. Both
 * conditions are needed: a shard can also leave a page because the items behind it shifted up.
 */
class MenuSession(val menu: ShardMenu) {
    private val pages = HashMap<Int, Map<String, Int>>()
    private val attributes = HashMap<String, List<String>>()
    private val syphoned = ArrayList<String>()
    private var totalPages = 1
    private var searched = false

    /**
     * Records a read of [page]. [loaded] says whether the container had any items in it at all — a read taken
     * before the server has filled the menu is not evidence that a page is empty.
     */
    fun accept(
        page: MenuPage,
        entries: Map<String, Int>,
        searchActive: Boolean,
        loaded: Boolean,
        attributeLines: Map<String, List<String>> = emptyMap(),
    ) {
        if (page.menu != menu || !loaded) return
        totalPages = maxOf(totalPages, page.pages)
        if (searchActive) searched = true
        pages[page.page] = entries
        attributes.putAll(attributeLines)
    }

    /** A syphon report named [attribute] while this visit was open. */
    fun noteSyphoned(attribute: String) {
        syphoned += attribute
    }

    /** The visit so far, or null when no page was ever read. */
    fun snapshot(): MenuSnapshot? {
        if (pages.isEmpty()) return null
        val merged = LinkedHashMap<String, Int>()
        pages.keys.sorted().forEach { merged.putAll(pages.getValue(it)) }
        if (menu == ShardMenu.HUNTING_BOX && syphoned.isNotEmpty()) {
            attributes.forEach { (shard, lines) ->
                if (shard in merged) return@forEach
                val emptied = lines.any { line -> syphoned.any { ShardText.sameAttribute(line, it) } }
                if (emptied) merged[shard] = 0
            }
        }
        val complete = !searched && (1..totalPages).all { it in pages }
        return MenuSnapshot(menu, merged, complete, attributes.filterKeys { merged[it] != 0 })
    }
}

package net.trilleo.picker

import net.trilleo.finder.model.ItemFace
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.StoredItem
import net.trilleo.finder.model.StoredPlace
import net.trilleo.repo.ItemIndex
import net.trilleo.repo.LiveItem
import net.trilleo.skyblock.item.ItemValue

/** What a setting that asks for an item is able to tell apart. */
enum class ItemScope {
    /** Kinds of item only: every Hyperion is as good as another. */
    KINDS,

    /** Kinds, or one single copy that the player owns. */
    KINDS_AND_COPIES,

    /** Only single copies. */
    COPIES,
}

/** The ways to narrow the list down, in the order of the buttons. */
enum class ItemFilter {
    ALL, RECENT, OWNED, WEAPONS, TOOLS, ARMOR, ACCESSORIES, PETS, BOOKS, OTHER, VANILLA, CHOSEN;

    val id: String get() = name.lowercase()

    /** Whether [item] is of this group. False for the filters that are about something other than the item itself. */
    fun covers(item: LiveItem): Boolean = when (this) {
        WEAPONS -> item.category in WEAPON
        TOOLS -> item.category in TOOL
        ARMOR -> item.category in WORN
        ACCESSORIES -> item.category == "ACCESSORY" || item.category == "HATCESSORY"
        PETS -> item.category == "PET"
        BOOKS -> isBook(item)
        OTHER -> KINDS.none { it.covers(item) }
        else -> false
    }

    companion object {
        /** The filters that go by what the item is. [OTHER] is what these leave over. */
        private val KINDS = listOf(WEAPONS, TOOLS, ARMOR, ACCESSORIES, PETS, BOOKS)

        private val WEAPON = setOf("SWORD", "SLAYER SWORD", "LONGSWORD", "BOW", "WAND", "FISHING WEAPON")
        private val TOOL = setOf(
            "PICKAXE", "DRILL", "AXE", "SHOVEL", "HOE", "FARMING TOOL", "FISHING ROD", "FISHING NET", "SHEARS", "GAUNTLET",
            "CHISEL", "LASSO", "VACUUM", "WATERING CAN", "TRAP", "DEPLOYABLE",
        )
        private val WORN = setOf(
            "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "BELT", "NECKLACE", "CLOAK", "GLOVES", "BRACELET", "CARNIVAL MASK",
        )

        private fun isBook(item: LiveItem): Boolean = ';' in item.id && item.look?.item == "minecraft:enchanted_book"
    }
}

/** One copy of an item that the player owns. */
class OwnedCopy(val item: StoredItem, val place: StoredPlace) {
    val face: ItemFace get() = item.face
    val value: String = ItemValue.ofUuid(item.uuid.orEmpty(), face.name)
}

/**
 * Everything the player has of one kind of item.
 *
 * @property value the kind, as an [ItemValue].
 * @property face what one of them looks like.
 * @property copies those that can be told apart, the closest at hand first.
 */
class OwnedKind(val value: String, val face: ItemFace, val count: Long, val copies: List<OwnedCopy>)

/** One line of the picker's list. */
sealed interface ItemRow {
    /** What choosing it gives, or null for a line that can't be chosen. */
    val value: String?

    /** Which line it is, or null for one that can't be chosen. */
    val key: RowKey<ItemFilter>?

    /** A kind of item. [item] is null for one the live data does not know, [owned] when the player has none. */
    class Kind(override val value: String, private val section: ItemFilter, val item: LiveItem?, val owned: OwnedKind?, val open: Boolean) : ItemRow {
        override val key get() = RowKey(section, value)
    }

    /** A single copy, [under] the line of its kind or on its own. */
    class Copy(val copy: OwnedCopy, private val section: ItemFilter, val under: Boolean) : ItemRow {
        override val value: String get() = copy.value
        override val key get() = RowKey(section, value, under)
    }

    /** What was typed, taken for an id. It is the way to anything no list has. */
    class Typed(override val value: String) : ItemRow {
        override val key get() = RowKey(ItemFilter.ALL, value)
    }

    /** Says what follows. */
    class Heading(val section: ItemFilter) : ItemRow {
        override val value: String? get() = null
        override val key: RowKey<ItemFilter>? get() = null
    }
}

/**
 * What the item picker has to offer, and what of it fits what was typed.
 *
 * Works with any part missing: without live data there are the player's own items and whatever is typed, and without
 * those there is the live data. Touches no part of the game, and is unit tested.
 *
 * @param places what the player owns, by place.
 * @param typeOf exactly which item a stack is.
 * @param vanilla the Minecraft items by id and name, for a setting that takes them, or nothing.
 */
class ItemCatalogue(
    private val items: ItemIndex,
    places: Collection<StoredPlace>,
    private val scope: ItemScope,
    typeOf: (ItemFace) -> String? = { it.type },
    private val vanilla: List<Pair<String, String>> = emptyList(),
) {
    private val owned: Map<String, OwnedKind> = own(places, typeOf)

    /** Sorted by name once, since that is what an empty search box shows. */
    private val byName: List<LiveItem> by lazy { items.all.filter(::isItem).sortedWith(compareBy({ it.name.lowercase() }, { it.id })) }

    val ownsAnything: Boolean get() = owned.isNotEmpty()

    /** The filters that have anything behind them. */
    val filters: List<ItemFilter> = if (scope == ItemScope.COPIES) listOf(ItemFilter.OWNED) else ItemFilter.entries.filter {
        when (it) {
            ItemFilter.ALL, ItemFilter.RECENT, ItemFilter.OWNED, ItemFilter.CHOSEN -> true
            ItemFilter.VANILLA -> vanilla.isNotEmpty()
            else -> items.size > 0
        }
    }

    /**
     * The lines to show.
     *
     * @param recent what was chosen lately, and [chosen] what is chosen now.
     * @param open the lines whose copies are shown below them. Only what was chosen has a section of its own, since that is
     * where a kind can be listed a second time.
     */
    fun rows(filter: ItemFilter, typed: String, recent: List<String>, chosen: List<String>, open: Set<RowKey<ItemFilter>>): List<ItemRow> {
        val query = typed.trim()
        if (scope == ItemScope.COPIES) return copies(query)
        val rows = when (filter) {
            ItemFilter.ALL -> all(query, recent, open)
            ItemFilter.RECENT -> recent.filter { named(it, query) }.flatMap { rows(it, filter, open) }
            ItemFilter.CHOSEN -> chosen.filter { named(it, query) }.flatMap { rows(it, filter, open) }
            ItemFilter.OWNED -> ownedKinds(query).flatMap { kind(it.value, open) }
            ItemFilter.VANILLA -> vanilla(query).map { bare(it) }
            else -> live(query, filter::covers).flatMap { kind(it.id, open) }
        }
        return rows + listOfNotNull(typed(query, rows))
    }

    private fun all(query: String, recent: List<String>, open: Set<RowKey<ItemFilter>>): List<ItemRow> {
        val first: List<ItemRow>
        val heading: ItemFilter
        if (query.isEmpty()) {
            heading = ItemFilter.RECENT
            first = recent.take(FEW_RECENT).flatMap { rows(it, heading, open) }
        } else {
            heading = ItemFilter.OWNED
            first = ownedKinds(query).take(MOST_OWNED).flatMap { kind(it.value, open) }
        }
        // Whoever types a whole name means that item, and not one of their own that has the word in its name.
        val exact = if (query.isEmpty()) emptyList() else items.search(query, FEW_EXACT) {
            isItem(it) && it.id !in owned && it.name.equals(query, ignoreCase = true)
        }.flatMap { kind(it.id, open) }
        val shown = if (query.isEmpty()) emptySet() else (exact + first).mapNotNullTo(HashSet()) { it.value }
        val rest = live(query) { it.id !in shown }.flatMap { kind(it.id, open) } +
                families(query).map { bare(it) }
        // A few Minecraft items at the end, so that a setting which takes them says so without its filter being pressed.
        val plain = if (query.isEmpty()) emptyList() else vanilla(query).take(FEW_VANILLA).map { bare(it) }
        return buildList {
            addAll(exact)
            if (first.isNotEmpty()) {
                add(ItemRow.Heading(heading))
                addAll(first)
                if (rest.isNotEmpty()) add(ItemRow.Heading(ItemFilter.ALL))
            }
            addAll(rest)
            if (plain.isNotEmpty()) {
                add(ItemRow.Heading(ItemFilter.VANILLA))
                addAll(plain)
            }
        }
    }

    /** The line for [value], whichever form it has. */
    private fun rows(value: String, section: ItemFilter, open: Set<RowKey<ItemFilter>>): List<ItemRow> {
        val uuid = ItemValue.uuid(value) ?: return kind(value, open, section)
        if (scope == ItemScope.KINDS) return emptyList()
        // Named by what it is called now, if it is still there.
        val copy = owned.values.firstNotNullOfOrNull { kind -> kind.copies.firstOrNull { it.item.uuid == uuid } }
        return listOf(if (copy != null) ItemRow.Copy(copy, section, under = false) else bare(value, section))
    }

    /** One kind, with its copies below it where that was asked for. */
    private fun kind(value: String, open: Set<RowKey<ItemFilter>>, section: ItemFilter = ItemFilter.ALL): List<ItemRow> {
        val mine = owned[value]
        val copies = if (scope == ItemScope.KINDS) emptyList() else mine?.copies.orEmpty()
        val isOpen = copies.isNotEmpty() && RowKey(section, value) in open
        val row = ItemRow.Kind(value, section, items[value], mine, isOpen)
        return if (isOpen) listOf(row) + copies.map { ItemRow.Copy(it, section, under = true) } else listOf(row)
    }

    /** A line for something of which nothing but its name is known here. */
    private fun bare(value: String, section: ItemFilter = ItemFilter.ALL): ItemRow = ItemRow.Kind(value, section, null, null, open = false)

    private fun live(query: String, keep: (LiveItem) -> Boolean): List<LiveItem> =
        if (query.isEmpty()) byName.filter(keep) else items.search(query, MOST_FOUND) { isItem(it) && keep(it) }

    /** By the item's own name first, and then by what the player's copies are called: `heroic`, `withered`. */
    private fun ownedKinds(query: String): List<OwnedKind> {
        if (query.isEmpty()) return owned.values.sortedBy { nameOf(it).lowercase() }
        val known = items.search(query, MOST_FOUND) { it.id in owned }.mapNotNull { owned[it.id] }
        val words = words(query)
        val called = owned.values.filter { kind ->
            fits(kind.face.name, words) || kind.copies.any { fits(it.face.name, words) } || items[kind.value] == null && fits(kind.value, words)
        }.sortedBy { nameOf(it).length }
        return (known + called).distinct()
    }

    private fun copies(query: String): List<ItemRow> {
        val words = words(query)
        return owned.values.flatMap { it.copies }
            .filter { copy -> fits("${copy.face.name} ${copy.face.id.orEmpty().replace('_', ' ')} ${copy.face.detail}", words) }
            .sortedWith(compareBy({ it.face.name.lowercase() }, { it.place.key.kind.ordinal }))
            .map { ItemRow.Copy(it, ItemFilter.OWNED, under = false) }
    }

    private fun vanilla(query: String): List<String> {
        val words = words(query)
        return vanilla.asSequence().filter { (id, name) -> fits(name, words) || fits(id.substringAfter(':').replace('_', ' '), words) }
            .sortedBy { (_, name) -> if (query.isEmpty()) 0 else name.length }.map { it.first }.toList()
    }

    /** The ids that stand for a whole family, offered to whoever types the family's name. */
    private fun families(query: String): List<String> =
        if (query.length < 3) emptyList() else FAMILIES.filter { it.replace('_', ' ').startsWith(query, ignoreCase = true) }

    private fun typed(query: String, rows: List<ItemRow>): ItemRow? {
        val value = ItemValue.normalize(query.replace(ItemValue.SEPARATOR, ' ').trim().replace(' ', '_'))
        if (value.length < SHORTEST_ID || rows.any { it.value == value }) return null
        if (ItemValue.isUuid(value) && scope == ItemScope.KINDS || ItemValue.isVanilla(value) && vanilla.isEmpty()) return null
        return ItemRow.Typed(value)
    }

    private fun named(value: String, query: String): Boolean {
        if (query.isEmpty()) return true
        val name = items[value]?.name ?: ItemValue.uuidName(value).ifEmpty { vanilla.firstOrNull { it.first == value }?.second ?: value }
        return fits("$name ${value.replace('_', ' ')}", words(query))
    }

    private fun nameOf(kind: OwnedKind): String = items[kind.value]?.name ?: kind.face.name

    private fun own(places: Collection<StoredPlace>, typeOf: (ItemFace) -> String?): Map<String, OwnedKind> {
        class Pile(val face: ItemFace) {
            var count = 0L
            val copies = ArrayList<OwnedCopy>()
        }

        val piles = LinkedHashMap<String, Pile>()
        val seen = HashSet<String>()
        // What the player carries comes first. A copy that is also remembered elsewhere has since been taken from there.
        for (place in places.sortedBy { it.key.kind.ordinal }) for (item in place.items) {
            if (item.count <= 0 || item.uuid != null && !seen.add(item.uuid)) continue
            val kind = typeOf(item.face) ?: item.face.id?.let(ItemValue::normalize) ?: continue
            val pile = piles.getOrPut(kind) { Pile(item.face) }
            pile.count += item.count
            if (item.uuid != null) pile.copies += OwnedCopy(item, place)
        }
        // The copy somebody has put the most into is the one they are most likely to mean.
        val order = compareBy<OwnedCopy>({ it.place.key.kind != PlaceKind.INVENTORY }, { -it.face.upgrades.weight })
        return piles.mapValues { (value, pile) -> OwnedKind(value, pile.face, pile.count, pile.copies.sortedWith(order)) }
    }

    companion object {
        /** What the id of every item of a family is, for "any pet". */
        val FAMILIES = listOf("PET", "ENCHANTED_BOOK", "RUNE", "POTION", "ATTRIBUTE_SHARD")

        /** Kept among the items by the live data, and nothing a player can have in their hand. */
        private val NOT_ITEMS = setOf("SEA CREATURE", "RABBIT")

        private const val MOST_FOUND = 300
        private const val MOST_OWNED = 40
        private const val FEW_RECENT = 6
        private const val FEW_EXACT = 3
        private const val FEW_VANILLA = 20
        private const val SHORTEST_ID = 3

        private fun isItem(item: LiveItem): Boolean = item.category !in NOT_ITEMS

        private fun words(query: String): List<String> = fold(query).split(' ').filter { it.isNotEmpty() }

        private fun fits(text: String, words: List<String>): Boolean = fold(text).let { folded -> words.all { it in folded } }

        private fun fold(text: String): String = text.lowercase().replace("'", "").replace("’", "")
    }
}

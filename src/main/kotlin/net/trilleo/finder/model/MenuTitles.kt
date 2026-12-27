package net.trilleo.finder.model

/** A storage menu, as its title describes it. [title] is the part worth keeping, such as `Jumbo Backpack`. */
data class MenuPage(val key: PlaceKey, val title: String = "")

/**
 * The titles of Hypixel's storage menus, and which of a menu's slots hold the player's items rather than buttons.
 *
 * Every input has been through [net.trilleo.util.TextClean.strip]. Pages are written both before and after the name,
 * `(1/3) Armor Sets` and `Accessory Bag (1/2)`, and not at all when there is only one, so both are read everywhere.
 */
object MenuTitles {

    private val NAMED = mapOf(
        "Ender Chest" to PlaceKind.ENDER_CHEST,
        "Rift Storage" to PlaceKind.RIFT_STORAGE,
        "Personal Vault" to PlaceKind.VAULT,
        "Armor Sets" to PlaceKind.ARMOR_SETS,
        "Wardrobe" to PlaceKind.ARMOR_SETS,
        "Equipment Sets" to PlaceKind.EQUIPMENT_SETS,
        "Your Equipment and Stats" to PlaceKind.EQUIPMENT,
        "Stats & Equipment" to PlaceKind.EQUIPMENT,
        "Accessory Bag" to PlaceKind.ACCESSORY_BAG,
        "Quiver" to PlaceKind.QUIVER,
        "Potion Bag" to PlaceKind.POTION_BAG,
        "Fishing Bag" to PlaceKind.FISHING_BAG,
    )

    /** The name with an optional page counter on either side, and the `✦` Hypixel puts on an upgraded one. */
    private val PAGED = Regex("""^(?:\((\d+)/\d+\) )?(.+?)(?: ✦)?(?: \((\d+)/\d+\))?$""")

    private val BACKPACK = Regex("""^(.+ Backpack)(?: ?✦)? \(Slot #(\d+)\)$""")

    private val MINION = Regex("""^(.+ Minion) (?:[IVXL]+|\d+)$""")

    /** What the storage overview shows in place of a backpack that isn't there. */
    private val NO_BACKPACK = Regex("""^(?:Empty|Locked) Backpack Slot (\d+)$""")

    /** The overview of all ender chest pages and backpacks. */
    const val OVERVIEW: String = "Storage"

    /** The menu of the storage block placed next to a minion. */
    const val MINION_CHEST: String = "Minion Chest"

    /** Which place [title] shows, or null for any other menu. Not for places on the island: a title can't say which. */
    fun page(title: String): MenuPage? {
        val text = title.trim()
        BACKPACK.matchEntire(text)?.let { m ->
            val slot = m.groupValues[2].toIntOrNull()?.takeIf { it > 0 } ?: return null
            return MenuPage(PlaceKey(PlaceKind.BACKPACK, slot), m.groupValues[1])
        }
        val m = PAGED.matchEntire(text) ?: return null
        val name = m.groupValues[2]
        val page = (m.groupValues[1].ifEmpty { m.groupValues[3] }).ifEmpty { "1" }.toIntOrNull()?.takeIf { it > 0 }
            ?: return null
        NAMED[name]?.let { return MenuPage(PlaceKey(it, page)) }
        // Sacks have a single page. Should one ever get a second, that is a place of its own rather than a replacement.
        return if (name.endsWith(" Sack")) MenuPage(PlaceKey(PlaceKind.SACK, name = if (page == 1) name else text)) else null
    }

    /** The minion a title names, without its tier, or null. `Inferno Minion Recipes` is not one. */
    fun minion(title: String): String? = MINION.matchEntire(title.trim())?.groupValues?.get(1)

    /** The backpack slot an item of the storage overview says is empty or locked, or null. */
    fun missingBackpack(itemName: String): Int? = NO_BACKPACK.matchEntire(itemName.trim())?.groupValues?.get(1)?.toIntOrNull()

    /**
     * Whether a slot of a menu holds something of the player's.
     *
     * Buttons and fillers have no Skyblock id and stored items do, which settles it almost everywhere. A chest block is
     * all content. The first row of an ender chest or backpack is navigation, and below it an item without an id is
     * still the player's unless it is a [blank] pane.
     */
    fun holdsItem(kind: PlaceKind, slot: Int, hasId: Boolean, blank: Boolean): Boolean {
        val row = slot / 9
        val column = slot % 9
        return when (kind) {
            PlaceKind.CHEST -> true
            PlaceKind.ENDER_CHEST, PlaceKind.BACKPACK, PlaceKind.RIFT_STORAGE -> row >= 1 && (hasId || !blank)
            // Four pieces per set, one set per column, with the buttons underneath.
            PlaceKind.ARMOR_SETS, PlaceKind.EQUIPMENT_SETS -> row < 4 && hasId
            PlaceKind.EQUIPMENT -> slot in EQUIPMENT_SLOTS && hasId
            // The minion itself is at the top and its upgrades are down the left side.
            PlaceKind.MINION -> row in 2..4 && column in 2..7 && hasId
            else -> hasId
        }
    }

    /** Necklace, cloak, belt and gloves. The rest of that menu is worn armor, which the inventory already has. */
    private val EQUIPMENT_SLOTS = setOf(10, 19, 28, 37)
}

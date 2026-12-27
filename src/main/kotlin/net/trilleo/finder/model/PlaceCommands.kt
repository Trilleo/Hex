package net.trilleo.finder.model

/** The commands that open what a player keeps, without the slash. */
object PlaceCommands {

    /** The command that opens [key], or as close to it as a command gets, or null for a place that has none. */
    fun opening(key: PlaceKey): String? = when (key.kind) {
        // In the Rift the ender chest command opens the storage of the Rift.
        PlaceKind.ENDER_CHEST, PlaceKind.RIFT_STORAGE -> "ec ${key.page}"
        PlaceKind.BACKPACK -> "bp ${key.page}"
        // These two open a menu that leads there. [button] says which way.
        PlaceKind.SACK -> "sacks"
        PlaceKind.VAULT -> "bank"
        PlaceKind.ARMOR_SETS -> "wd ${key.page}"
        PlaceKind.EQUIPMENT_SETS -> "eq ${key.page}"
        PlaceKind.EQUIPMENT -> "equipment"
        PlaceKind.ACCESSORY_BAG -> "accessorybag"
        PlaceKind.QUIVER -> "quiver"
        PlaceKind.POTION_BAG -> "potionbag"
        PlaceKind.FISHING_BAG -> "fishingbag"
        PlaceKind.INVENTORY, PlaceKind.CHEST, PlaceKind.MINION, PlaceKind.MINION_CHEST -> null
    }

    /** Takes [amount] of the item with this id out of the sacks. */
    fun fromSacks(id: String, amount: Int): String = "getfromsacks $id $amount"

    /**
     * Which of the [names] in an open menu to click next on the way to [target], or null when none leads there.
     *
     * @param open the place the menu shows, or null when it isn't one.
     */
    fun button(target: PlaceKey, open: PlaceKey?, names: Collection<String>): String? = when {
        open != null && open.kind == target.kind && open.page != target.page ->
            (if (target.page > open.page) "Next Page" else "Previous Page").takeIf { it in names }
        // The sack's item can say how big it is as well. The shortest one is the sack itself, as "Mining Sack" is also
        // the end of "Enchanted Mining Sack".
        open == null && target.kind == PlaceKind.SACK -> names.filter { it.endsWith(target.name) }.minByOrNull { it.length }
        open == null && target.kind == PlaceKind.VAULT -> names.firstOrNull { it == "Personal Vault" }
        else -> null
    }
}

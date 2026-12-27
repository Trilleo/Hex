package net.trilleo.finder

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.InventoryMenu
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.trilleo.finder.model.BlockSpot
import net.trilleo.finder.model.ItemFace
import net.trilleo.finder.model.MenuPage
import net.trilleo.finder.model.MenuTitles
import net.trilleo.finder.model.PlaceGroup
import net.trilleo.finder.model.PlaceKey
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.SackText
import net.trilleo.finder.model.StoredItem
import net.trilleo.finder.model.StoredPlace
import net.trilleo.skyblock.Sidebar
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.util.TextClean

/**
 * Reads a storage menu when the player closes it.
 *
 * On closing rather than while it is open, because that is what the place now holds: whatever was moved is moved, and
 * one look is enough. The menu object keeps its items after the screen is gone, so nothing is lost by waiting.
 *
 * Nothing is ever opened, clicked or requested. What the player doesn't open is not read.
 */
object MenuReader {

    /** One menu the player has open. [place] is null for a menu that isn't storage. */
    class Visit(val screen: AbstractContainerScreen<*>, val title: String, val place: MenuPage?, val other: BlockSpot?) {
        val menu: AbstractContainerMenu = screen.menu
        var ticks = 0

        /** The slots of the menu itself, without the player's own inventory below it. */
        val slots: List<Slot> = menu.slots.filter { it.container !is Inventory }
    }

    var visit: Visit? = null
        private set

    fun reset() {
        visit = null
    }

    fun tick(client: Minecraft) {
        val screen = client.gui.screen() as? AbstractContainerScreen<*>
        val current = visit
        if (screen !== current?.screen) {
            visit = null
            if (current != null) {
                finish(client, current)
                Guide.onMenuClosed(current)
            }
            // The player's own inventory is not a place to read: what is in it is looked up when it is needed.
            if (screen != null && screen.menu !is InventoryMenu && Sidebar.onSkyblock) visit = begin(screen)
        }
        visit?.let { it.ticks++ }
    }

    private fun begin(screen: AbstractContainerScreen<*>): Visit {
        val title = TextClean.strip(screen.title.string)
        val slots = screen.menu.slots.count { it.container !is Inventory }
        fun onIsland(kind: PlaceKind, spot: BlockSpot, name: String, other: BlockSpot? = null) =
            Visit(screen, title, MenuPage(PlaceKey(kind, pos = spot), name), other)

        if (IslandWatch.onOwnIsland) {
            val minion = MenuTitles.minion(title)
            when {
                isContainerTitle(screen.title, title) ->
                    IslandWatch.takeBlock(slots)?.let { return onIsland(PlaceKind.CHEST, it.spot, it.block, it.other) }

                title == MenuTitles.MINION_CHEST ->
                    IslandWatch.takeBlock(slots)?.let { return onIsland(PlaceKind.MINION_CHEST, it.spot, "") }

                minion != null -> IslandWatch.takeEntity()?.let { return onIsland(PlaceKind.MINION, it, minion) }
            }
        }
        return Visit(screen, title, MenuTitles.page(title), null)
    }

    /**
     * Whether this is the plain menu of a container block. Its title is a translation key, so its text depends on the
     * player's language; the English ones are for a server that sends them as text.
     */
    private fun isContainerTitle(title: Component, text: String): Boolean {
        val key = (title.contents as? TranslatableContents)?.key
        return key?.startsWith("container.") == true || text == "Chest" || text == "Large Chest"
    }

    private fun finish(client: Minecraft, visit: Visit) {
        if (visit.title == MenuTitles.OVERVIEW) return readOverview(visit)
        val page = visit.place ?: return
        val kind = page.key.kind
        if (!FinderConfig.covers(kind.group) || !loaded(visit)) return
        // The Rift has its own set of what is worn, and it is not worth mixing up with the real one.
        if (kind.group == PlaceGroup.WARDROBE && inRift()) return

        val items = ArrayList<StoredItem>()
        for (slot in visit.slots) {
            val stack = slot.item
            if (stack.isEmpty) continue
            val facts = StackReader.Facts(stack)
            if (kind == PlaceKind.SACK) {
                items += sackItems(client, facts, slot.containerSlot)
            } else if (MenuTitles.holdsItem(kind, slot.containerSlot, facts.id != null, isBlank(stack, facts.name))) {
                items += StackReader.item(client, facts, slot.containerSlot)
            }
        }
        val place = StoredPlace(page.key, items, System.currentTimeMillis(), title = page.title, other = visit.other)
        ItemStore.edit { it.put(place) }
    }

    private fun sackItems(client: Minecraft, facts: StackReader.Facts, slot: Int): List<StoredItem> {
        val entries = SackText.entries(facts.id, facts.name, facts.lore)
        if (entries.isEmpty()) return emptyList()
        val look = StackReader.look(client, facts, tooltip = false)
        return entries.map { StoredItem(ItemFace(it.id, it.name, look = look), slot, it.count) }
    }

    /** A backpack taken out of its slot took its contents along. */
    private fun readOverview(visit: Visit) {
        val gone = visit.slots.mapNotNull { slot ->
            slot.item.takeIf { !it.isEmpty }?.let { MenuTitles.missingBackpack(StackReader.Facts(it).name) }
        }
        if (gone.isNotEmpty()) ItemStore.edit { ledger -> gone.forEach { ledger.remove(PlaceKey(PlaceKind.BACKPACK, it)) } }
    }

    /**
     * Whether the server had filled the menu before it was closed. One that shows nothing yet is not an empty chest, and
     * taking it for one would forget everything in it.
     */
    private fun loaded(visit: Visit): Boolean {
        val anything = visit.slots.any { it.hasItem() }
        return if (visit.place?.key?.kind == PlaceKind.CHEST) anything || visit.menu.stateId != 0 || visit.ticks >= EMPTY_TICKS
        // Hypixel's own menus always have buttons in them, and can fill up over a few ticks.
        else anything && visit.ticks >= FILL_TICKS
    }

    private fun isBlank(stack: ItemStack, name: String): Boolean =
        name.isEmpty() || stack.item.descriptionId.endsWith("glass_pane")

    fun inRift(): Boolean = SkyblockLocation.current?.contains("rift", ignoreCase = true) == true

    private const val EMPTY_TICKS = 10
    private const val FILL_TICKS = 4
}

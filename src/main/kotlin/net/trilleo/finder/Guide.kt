package net.trilleo.finder

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.inventory.Slot
import net.trilleo.finder.model.ItemFace
import net.trilleo.finder.model.PlaceCommands
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.SackText
import net.trilleo.finder.model.StoredPlace
import net.trilleo.skyblock.Sidebar
import net.trilleo.util.Notify

/**
 * Takes the player to an item: opens the place with its command, or marks the chest it is in, and then marks the slots
 * that hold it.
 *
 * It sends the one command the player asked for and marks things. Every click stays the player's.
 */
object Guide {

    /**
     * What the player is being shown.
     *
     * @property here it can be reached from where the player is. False for a chest while the player is off the island.
     */
    class Target(val place: StoredPlace, val face: ItemFace, var until: Long, var here: Boolean)

    var target: Target? = null
        private set

    /** The slots of the open menu to mark: those with the item in them, or the button that leads there. */
    var slots: List<Slot> = emptyList()
        private set
    private var slotsOf: AbstractContainerScreen<*>? = null
    private var ticksUntilLook = 0

    fun clear() {
        target = null
        slots = emptyList()
        slotsOf = null
    }

    /** Goes to [face] in [place]. */
    fun start(client: Minecraft, place: StoredPlace, face: ItemFace) {
        val player = client.player ?: return
        clear()
        val now = System.currentTimeMillis()
        val kind = place.key.kind
        if (kind == PlaceKind.INVENTORY) {
            target = Target(place, face, now + MENU_MILLIS, true)
            client.gui.setScreen(InventoryScreen(player))
            return
        }
        // Out of the search screen, so that whatever Hypixel answers can be read.
        client.gui.setScreen(null)
        if (!Sidebar.onSkyblock) return tell(client, "hex.find.go.not_skyblock")
        val inRift = MenuReader.inRift()
        if (kind == PlaceKind.RIFT_STORAGE && !inRift) return tell(client, "hex.find.go.only_rift")
        if (kind != PlaceKind.RIFT_STORAGE && inRift) return tell(client, "hex.find.go.not_rift")

        if (kind.onIsland) {
            when {
                IslandWatch.onOwnIsland -> target = Target(place, face, now + markMillis(), true)
                FinderConfig.settings.warpHome -> {
                    target = Target(place, face, now + WARP_MILLIS, false)
                    player.connection.sendCommand("warp home")
                }

                else -> {
                    target = Target(place, face, now + REMEMBER_MILLIS, false)
                    Notify.chat(client, Component.translatable("hex.find.go.later", PlaceNames.of(place)))
                }
            }
            return
        }
        val command = PlaceCommands.opening(place.key) ?: return
        target = Target(place, face, now + MENU_MILLIS, true)
        player.connection.sendCommand(command)
    }

    private fun tell(client: Minecraft, key: String) = Notify.chat(client, Component.translatable(key), ChatFormatting.RED)

    fun tick(client: Minecraft) {
        val target = target ?: return
        val now = System.currentTimeMillis()
        if (!target.here && IslandWatch.onOwnIsland) {
            target.here = true
            target.until = now + markMillis()
        }
        val pos = target.place.key.pos
        // The chest was broken, or the profile is another one now.
        val gone = pos != null && target.here && ItemStore.ready && ItemStore.ledger.at(pos) == null
        if (now > target.until || gone) return clear()

        val screen = client.gui.screen() as? AbstractContainerScreen<*>
        if (screen !== slotsOf) {
            slotsOf = screen
            slots = emptyList()
            ticksUntilLook = 0
        }
        if (screen == null || --ticksUntilLook > 0) return
        ticksUntilLook = LOOK_TICKS
        slots = if (FinderConfig.settings.highlightSlots) toMark(screen, target) else emptyList()
    }

    /** The menu of the place was opened and closed again, so the player has been there. */
    fun onMenuClosed(visit: MenuReader.Visit) {
        if (target?.let { shows(visit, it) } == true) clear()
    }

    private fun toMark(screen: AbstractContainerScreen<*>, target: Target): List<Slot> {
        if (target.place.key.kind == PlaceKind.INVENTORY) {
            return screen.menu.slots.filter { it.container is Inventory && holds(it, target) }
        }
        val visit = MenuReader.visit?.takeIf { it.screen === screen } ?: return emptyList()
        if (shows(visit, target)) return visit.slots.filter { holds(it, target) }
        val names = visit.slots.filter { it.hasItem() }.associateWith { StackReader.Facts(it.item).name }
        val button = PlaceCommands.button(target.place.key, visit.place?.key, names.values) ?: return emptyList()
        return names.filterValues { it == button }.keys.toList()
    }

    private fun shows(visit: MenuReader.Visit, target: Target): Boolean {
        val open = visit.place?.key ?: return false
        val pos = open.pos ?: return open == target.place.key
        return open.kind == target.place.key.kind && target.place.covers(pos)
    }

    private fun holds(slot: Slot, target: Target): Boolean {
        if (!slot.hasItem()) return false
        val facts = StackReader.Facts(slot.item)
        if (target.place.key.kind != PlaceKind.SACK) return facts.sameItemAs(target.face)
        return SackText.entries(facts.id, facts.name, facts.lore).any { it.name == target.face.name }
    }

    private fun markMillis(): Long = (FinderConfig.settings.highlightSeconds * 1000).toLong()

    private const val MENU_MILLIS = 60_000L
    private const val WARP_MILLIS = 30_000L

    /** For someone who gets to their island in their own time. */
    private const val REMEMBER_MILLIS = 10 * 60_000L
    private const val LOOK_TICKS = 4
}

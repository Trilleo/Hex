package net.trilleo.finder

import net.minecraft.client.Minecraft
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.trilleo.finder.model.PlaceKey
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.StoredPlace

/** What the player has on them, worn armor included. Always looked up, never saved: it is right there. */
object Carried {

    fun place(client: Minecraft): StoredPlace? {
        val inventory = client.player?.inventory ?: return null
        val items = (0 until inventory.containerSize).mapNotNull { slot ->
            val stack = inventory.getItem(slot)
            if (stack.isEmpty) return@mapNotNull null
            val facts = StackReader.Facts(stack)
            // The nether star in the last hotbar slot is a button.
            if (facts.id == "SKYBLOCK_MENU") null else StackReader.item(client, facts, slot)
        }
        return StoredPlace(PlaceKey(PlaceKind.INVENTORY), items, System.currentTimeMillis())
    }

    /** How many more items that look like [stack] and have this Skyblock [id] fit in the inventory. */
    fun room(client: Minecraft, stack: ItemStack, id: String): Int {
        val inventory: Inventory = client.player?.inventory ?: return 0
        val size = stackSize(stack)
        return inventory.nonEquipmentItems.sumOf { held ->
            when {
                held.isEmpty -> size
                StackReader.Facts(held).id == id -> (size - held.count).coerceAtLeast(0)
                else -> 0
            }
        }
    }

    fun stackSize(stack: ItemStack): Int = if (stack.isEmpty) 64 else stack.maxStackSize
}

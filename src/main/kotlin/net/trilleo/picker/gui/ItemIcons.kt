package net.trilleo.picker.gui

import net.minecraft.client.Minecraft
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.trilleo.finder.ItemStore
import net.trilleo.finder.StackReader
import net.trilleo.repo.LiveItemStacks
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.item.ItemValue
import net.trilleo.skyblock.item.SkyblockItem

/** What an [ItemValue] looks like, for the rows that show one. Slow enough to be asked for once and kept. */
object ItemIcons {

    fun of(value: String): ItemStack {
        if (value.isEmpty() || !LiveItemStacks.ready) return ItemStack.EMPTY
        ItemValue.uuid(value)?.let { return copy(it) ?: ItemStack(Items.NAME_TAG) }
        if (ItemValue.isVanilla(value)) {
            val item = Identifier.tryParse(value)?.let(BuiltInRegistries.ITEM::getOptional)?.orElse(null)
            return ItemStack(item ?: Items.PAPER)
        }
        return SkyblockRepo.data.items[value]?.let(LiveItemStacks::of) ?: ItemStack(Items.PAPER)
    }

    /** The copy with this [uuid] itself if the player carries it, or as it was last seen, or null. */
    fun copy(uuid: String): ItemStack? {
        val client = Minecraft.getInstance()
        client.player?.inventory?.let { inventory ->
            for (slot in 0 until inventory.containerSize) {
                val stack = inventory.getItem(slot)
                if (SkyblockItem.uuidOf(stack) == uuid) return stack.copy()
            }
        }
        val face = ItemStore.ledger.all().firstNotNullOfOrNull { place -> place.items.firstOrNull { it.uuid == uuid } }?.face
        return face?.let { StackReader.stack(client, it) }?.takeIf { !it.isEmpty }
    }
}

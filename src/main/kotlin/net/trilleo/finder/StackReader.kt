package net.trilleo.finder

import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponentType
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.ItemAttributeModifiers
import net.trilleo.finder.model.ItemFace
import net.trilleo.finder.model.StoredItem
import net.trilleo.skyblock.item.ItemType
import net.trilleo.skyblock.item.SkyblockItem
import net.trilleo.skyblock.item.Upgrades
import net.trilleo.util.TextClean

/**
 * Turns item stacks into what the ledger keeps, and back into something that can be drawn.
 *
 * Only what is needed to draw an item and its tooltip is kept. A Skyblock item carries a good deal more, and with a few
 * thousand of them that would be most of the file.
 */
object StackReader {

    /** What a stack says about itself, read once: every look at its custom data copies the whole of it. */
    class Facts(val stack: ItemStack) {
        private val extra: CompoundTag? = SkyblockItem.attributes(stack)
        val id: String? = extra?.let(SkyblockItem::idIn)
        val uuid: String? = extra?.let(SkyblockItem::uuidIn)
        val type: String? by lazy { extra?.let(ItemType::of) }
        val upgrades: Upgrades by lazy { extra?.let(Upgrades::of) ?: Upgrades.NONE }

        /** Hypixel's own name, not one the player gave the item on this client. */
        val name: String = TextClean.strip(
            (stack.get(DataComponents.CUSTOM_NAME) ?: stack.get(DataComponents.ITEM_NAME) ?: stack.hoverName).string,
        )
        val lore: List<String> by lazy {
            stack.get(DataComponents.LORE)?.lines()?.map { TextClean.strip(it.string) }.orEmpty()
        }

        /** Every enchanted book is called just that, so the enchantment has to come from the first line below. */
        val detail: String get() = if (id == "ENCHANTED_BOOK") lore.firstOrNull { it.isNotEmpty() }.orEmpty() else ""

        fun sameItemAs(face: ItemFace): Boolean =
            id == face.id && name == face.name && detail == face.detail && upgrades == face.upgrades
    }

    fun item(client: Minecraft, facts: Facts, slot: Int): StoredItem = StoredItem(
        ItemFace(
            facts.id, facts.name, facts.detail, facts.lore, look(client, facts, tooltip = true), facts.type, facts.upgrades,
        ),
        slot, facts.stack.count, facts.uuid,
    )

    /**
     * The stack as JSON, or an empty string when it can't be written. Without its [tooltip] for something whose tooltip
     * is about the place rather than the item, such as a sack's "Stored: 12/60k".
     */
    fun look(client: Minecraft, facts: Facts, tooltip: Boolean): String = runCatching {
        val stack = facts.stack
        val light = ItemStack(stack.item)
        LOOKS.forEach { copy(it, stack, light) }
        if (tooltip) {
            copy(DataComponents.CUSTOM_NAME, stack, light)
            copy(DataComponents.LORE, stack, light)
            // Enough for item customization to recognise the item and show it as it looks everywhere else.
            if (facts.uuid != null) {
                CustomData.set(DataComponents.CUSTOM_DATA, light, CompoundTag().apply {
                    facts.id?.let { putString("id", it) }
                    putString("uuid", facts.uuid)
                })
            }
        }
        val ops = client.level!!.registryAccess().createSerializationContext(JsonOps.INSTANCE)
        ItemStack.CODEC.encodeStart(ops, light).result().map { it.toString() }.orElse("")
    }.getOrDefault("")

    /** The stack [face] was read from, near enough to draw, or an empty one. */
    fun stack(client: Minecraft, face: ItemFace): ItemStack {
        if (face.look.isEmpty()) return ItemStack.EMPTY
        return runCatching {
            val ops = client.level!!.registryAccess().createSerializationContext(JsonOps.INSTANCE)
            ItemStack.CODEC.parse(ops, JsonParser.parseString(face.look)).result().orElse(ItemStack.EMPTY).also {
                // The vanilla item's own attack damage means nothing on Skyblock, and Hypixel hides it.
                if (!it.isEmpty) it.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
            }
        }.getOrDefault(ItemStack.EMPTY)
    }

    private fun <T : Any> copy(type: DataComponentType<T>, from: ItemStack, to: ItemStack) {
        from.get(type)?.let { to.set(type, it) }
    }

    private val LOOKS: List<DataComponentType<*>> = listOf(
        DataComponents.ITEM_NAME,
        DataComponents.ITEM_MODEL,
        DataComponents.CUSTOM_MODEL_DATA,
        DataComponents.PROFILE,
        DataComponents.DYED_COLOR,
        DataComponents.TRIM,
        DataComponents.POTION_CONTENTS,
        DataComponents.BANNER_PATTERNS,
        DataComponents.BASE_COLOR,
        DataComponents.FIREWORK_EXPLOSION,
        DataComponents.ENCHANTMENTS,
        DataComponents.ENCHANTMENT_GLINT_OVERRIDE,
        DataComponents.TOOLTIP_DISPLAY,
    )
}

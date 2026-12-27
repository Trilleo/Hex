package net.trilleo.repo

import com.mojang.serialization.Dynamic
import net.minecraft.ChatFormatting
import net.minecraft.SharedConstants
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.datafix.DataFixers
import net.minecraft.util.datafix.fixes.References
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.DyedItemColor
import net.minecraft.world.item.component.ItemAttributeModifiers
import net.minecraft.world.item.component.ItemLore
import net.minecraft.world.item.component.TooltipDisplay
import net.trilleo.itemcustom.ItemCustomizer
import java.util.*

/**
 * Turns a [LiveItem] into a stack that looks like the real thing, for an item the player has never held.
 *
 * Every item knows the model Hypixel draws it with. Half of those are heads, whose skin comes from Mojang's server like
 * that of any other head, and some are in Hypixel's resource pack. Without the pack such an item is drawn as the
 * Minecraft item it is underneath, as Hypixel itself would show it.
 *
 * Only for showing. The stack carries no Skyblock attributes, so nothing takes it for an item somebody owns.
 */
object LiveItemStacks {

    /** What an item from 1.8 is called now, as `skull/3` to `minecraft:player_head`. */
    private val modern = HashMap<String, ItemStack>()

    fun of(item: LiveItem): ItemStack = runCatching { build(item) }.getOrElse { ItemStack(Items.PAPER) }

    private fun build(item: LiveItem): ItemStack {
        val look = item.look ?: return named(ItemStack(Items.PAPER), item)
        val model = Identifier.tryParse(look.model).takeIf { look.model.isNotEmpty() }
        val stack = base(look, model)
        val head = ItemCustomizer.headProfile(look.skin)
        if (head != null) stack.set(DataComponents.PROFILE, head)
        if (model != null && ItemCustomizer.modelKnown(look.model)) stack.set(DataComponents.ITEM_MODEL, model)
        look.color?.let { stack.set(DataComponents.DYED_COLOR, DyedItemColor(it and 0xFFFFFF)) }
        if (look.glint) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)
        // What the vanilla item does means nothing on Skyblock, and Hypixel hides it.
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
        stack.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(DataComponents.POTION_CONTENTS, true))
        return named(stack, item)
    }

    private fun named(stack: ItemStack, item: LiveItem): ItemStack {
        stack.set(DataComponents.CUSTOM_NAME, name(item).withStyle { it.withItalic(false) })
        if (item.lore.isNotEmpty()) {
            stack.set(DataComponents.LORE, ItemLore(item.lore.map { line -> Component.literal(line).withStyle { it.withItalic(false) } }))
        }
        return stack
    }

    private fun base(look: ItemLook, model: Identifier?): ItemStack {
        // Nearly always the item is named after its model, which is the shorter way there. A damage value says more than
        // that: which potion it is, for one.
        if (look.damage == 0) item(model)?.let { return it }
        return modern.getOrPut("${look.item}/${look.damage}") {
            upgrade(look) ?: item(Identifier.tryParse(look.item)) ?: ItemStack(Items.PAPER)
        }.copy()
    }

    private fun item(id: Identifier?): ItemStack? =
        id?.takeIf(BuiltInRegistries.ITEM::containsKey)?.let { ItemStack(BuiltInRegistries.ITEM.getValue(it)) }

    /** Asks Minecraft what it would make of the item in a world saved by 1.8. */
    private fun upgrade(look: ItemLook): ItemStack? {
        val old = CompoundTag().apply {
            putString("id", look.item)
            putByte("Count", 1)
            putShort("Damage", look.damage.toShort())
        }
        val now = SharedConstants.getCurrentVersion().dataVersion().version()
        val new = DataFixers.getDataFixer().update(References.ITEM_STACK, Dynamic(NbtOps.INSTANCE, old), BEFORE_VERSIONS, now)
        return ItemStack.CODEC.parse(new).result().orElse(null)
    }

    /** The item's name in the colour of its rarity. */
    fun name(item: LiveItem) = Component.literal(item.name).withStyle(color(item.rarity))

    fun color(rarity: String): ChatFormatting = when (rarity.lowercase(Locale.ROOT)) {
        "common" -> ChatFormatting.WHITE
        "uncommon" -> ChatFormatting.GREEN
        "rare" -> ChatFormatting.BLUE
        "epic" -> ChatFormatting.DARK_PURPLE
        "legendary" -> ChatFormatting.GOLD
        "mythic" -> ChatFormatting.LIGHT_PURPLE
        "divine" -> ChatFormatting.AQUA
        "special", "very special" -> ChatFormatting.RED
        "supreme", "ultimate", "admin" -> ChatFormatting.DARK_RED
        else -> ChatFormatting.WHITE
    }

    /** 1.8 did not number its data yet. */
    private const val BEFORE_VERSIONS = -1
}

package net.trilleo.finder.craft

import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.trilleo.repo.Ingredient
import net.trilleo.repo.LiveItemStacks
import net.trilleo.repo.LiveRecipe
import net.trilleo.repo.SkyblockRepo
import java.util.*

/** What the crafting helper calls things, and what it draws them as. */
object CraftNames {

    fun name(type: String): Component = when {
        type == Ingredient.COINS -> Component.translatable("hex.craft.coins")
        else -> SkyblockRepo.data.items[type]?.let(LiveItemStacks::name) ?: Component.literal(type)
    }

    fun stack(type: String): ItemStack = SkyblockRepo.data.items[type]?.let(LiveItemStacks::of)
        ?: ItemStack(if (type == Ingredient.COINS) Items.GOLD_NUGGET else Items.PAPER).apply { set(DataComponents.CUSTOM_NAME, name(type)) }

    fun kind(recipe: LiveRecipe): Component = when (recipe.kind) {
        LiveRecipe.Kind.CRAFT -> Component.translatable("hex.craft.kind.craft")
        LiveRecipe.Kind.FORGE -> Component.translatable("hex.craft.kind.forge", time(recipe.seconds))
        LiveRecipe.Kind.KAT -> Component.translatable("hex.craft.kind.kat", time(recipe.seconds))
        LiveRecipe.Kind.TRADE -> Component.translatable("hex.craft.kind.trade")
        LiveRecipe.Kind.SHOP -> Component.translatable("hex.craft.kind.shop", recipe.seller)
    }

    /** In one unit, and a half of it where there is one. */
    fun time(seconds: Long): Component {
        val (unit, length) = listOf("days" to 86_400L, "hours" to 3_600L, "minutes" to 60L).firstOrNull { seconds >= it.second } ?: ("seconds" to 1L)
        return Component.translatable("hex.craft.time.$unit", String.format(Locale.ROOT, "%.1f", seconds.toDouble() / length).removeSuffix(".0"))
    }

    /** Short enough to stand on a slot: `160`, `1.2k`, `400M`. */
    fun brief(amount: Long): String {
        val (size, letter) = listOf(1_000_000_000L to "B", 1_000_000L to "M", 1_000L to "k").firstOrNull { amount >= it.first } ?: return amount.toString()
        val tenths = amount * 10 / size
        return (if (tenths >= 100 || tenths % 10 == 0L) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}") + letter
    }
}

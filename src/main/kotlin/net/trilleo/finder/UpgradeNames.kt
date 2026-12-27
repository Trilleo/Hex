package net.trilleo.finder

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.trilleo.skyblock.item.Upgrades
import java.util.*

/** What has been put into an item, in words: `Heroic, stars: 5, recombobulated, enchantments: 12`. */
object UpgradeNames {

    /** Empty for an item as it comes. */
    fun of(upgrades: Upgrades): MutableComponent {
        fun count(key: String, count: Int) = if (count > 0) Component.translatable("hex.find.upgrade.$key", count) else null
        val parts = listOfNotNull(
            // Hypixel's own word, which is what the item is called in every language.
            upgrades.reforge.takeIf { it.isNotEmpty() }?.let { Component.literal(title(it)) },
            count("stars", upgrades.stars),
            if (upgrades.recombobulated) Component.translatable("hex.find.upgrade.recombobulated") else null,
            if (upgrades.trained) Component.translatable("hex.find.upgrade.trained") else null,
            count("potato_books", upgrades.potatoBooks),
            count("enchantments", upgrades.enchantments),
            count("gemstones", upgrades.gemstones),
            count("others", upgrades.others),
        )
        val line = Component.empty()
        parts.forEachIndexed { i, part ->
            if (i > 0) line.append(Component.translatable("hex.find.list.separator"))
            line.append(part)
        }
        return line
    }

    private fun title(word: String): String = word.split('_', ' ').filter { it.isNotEmpty() }
        .joinToString(" ") { it.lowercase(Locale.ROOT).replaceFirstChar(Char::uppercase) }
}

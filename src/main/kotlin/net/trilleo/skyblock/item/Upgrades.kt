package net.trilleo.skyblock.item

import net.minecraft.nbt.CompoundTag

/**
 * What a player has put into one copy of an item, on top of what it is.
 *
 * None of it changes which item it is, so a Heroic Hyperion with five stars is still a Hyperion to a recipe. It does
 * make a copy worth more than another, which matters as soon as something is about to use one up.
 *
 * @property reforge Hypixel's own word for it, `heroic`, or empty.
 * @property potatoBooks hot and fuming ones together, as Hypixel counts them.
 * @property others how many upgrades there are of the kinds that have no count here: scrolls, drill parts, skins, dyes.
 * @property trained a pet that has gained experience.
 */
data class Upgrades(
    val reforge: String = "",
    val stars: Int = 0,
    val recombobulated: Boolean = false,
    val potatoBooks: Int = 0,
    val enchantments: Int = 0,
    val gemstones: Int = 0,
    val others: Int = 0,
    val trained: Boolean = false,
) {
    val isEmpty: Boolean get() = this == NONE

    /** Orders copies from the plainest to the one it would hurt most to lose. */
    val weight: Int
        get() = stars * 5 + potatoBooks + enchantments + gemstones * 5 + others * 10 +
                (if (reforge.isEmpty()) 0 else 1) + (if (recombobulated) 50 else 0) + (if (trained) 20 else 0)

    companion object {
        val NONE = Upgrades()

        /** These are what the item is, not something done to it. */
        private val PLAIN = setOf("ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD", "POTION")

        private val OTHERS = listOf(
            "ability_scroll", "power_ability_scroll", "art_of_war_count", "artOfPeaceApplied", "wood_singularity_count",
            "farming_for_dummies_count", "tuned_transmission", "ethermerge", "mana_disintegrator_count", "jalapeno_count",
            "divan_powder_coating", "polarvoid", "bookworm_books", "wet_book_count", "stats_book", "levelable_overclocks",
            "talisman_enrichment", "drill_part_upgrade_module", "drill_part_engine", "drill_part_fuel_tank", "skin", "dye_item",
        )

        /** Reads them off the attributes of an item. */
        fun of(extra: CompoundTag): Upgrades {
            val id = SkyblockItem.idIn(extra)
            if (id == null || id in PLAIN) return NONE
            val pet = if (id == "PET") ItemType.pet(extra) else null
            fun held(key: String) = pet?.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.isNotEmpty() == true
            // A slot takes two entries in here, `COMBAT_0` for the quality and `COMBAT_0_gem` for the stone.
            val gems = extra.getCompoundOrEmpty("gems").keySet().count { it != "unlocked_slots" && !it.endsWith("_gem") }
            return Upgrades(
                reforge = SkyblockItem.stringIn(extra, "modifier").orEmpty(),
                // The second is how it was written before stars could be put on anything but dungeon gear.
                stars = maxOf(extra.getIntOr("upgrade_level", 0), extra.getIntOr("dungeon_item_level", 0)),
                recombobulated = extra.getIntOr("rarity_upgrades", 0) > 0,
                potatoBooks = extra.getIntOr("hot_potato_count", 0),
                enchantments = extra.getCompoundOrEmpty("enchantments").keySet().size,
                gemstones = gems,
                others = OTHERS.count(extra::contains) + extra.getCompoundOrEmpty("runes").keySet().size +
                        listOf("heldItem", "skin").count(::held),
                trained = (pet?.get("exp")?.takeIf { it.isJsonPrimitive }?.asDouble ?: 0.0) > 0.0,
            )
        }
    }
}

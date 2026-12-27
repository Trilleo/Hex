package net.trilleo.skyblock.item

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.minecraft.nbt.CompoundTag
import java.util.*

/**
 * Exactly which item a stack is, whatever has been done to it.
 *
 * Its `id` answers that for most items, and stays the same however an item is reforged, starred or enchanted. For a few
 * families it doesn't: every pet is a `PET` and every enchanted book an `ENCHANTED_BOOK`, and which one it is stands in
 * another attribute. This is the id that tells them apart, written the way the item data of
 * [net.trilleo.repo.SkyblockRepo] writes it: `SHARPNESS;5`, `AMMONITE;4`, `MUSIC_RUNE;1`.
 */
object ItemType {
    private val FAMILIES = setOf("PET", "ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD", "POTION", "ABICASE")

    /** In the order of the number a pet's type ends in. */
    private val TIERS = listOf("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL")

    /** `INK_SACK:4`, an item that 1.8 told apart by its damage value. */
    private val VARIANT = Regex("^([A-Z0-9_]+):(\\d+)$")
    private val DAMAGE = Regex("-(\\d+)$")

    /** The type of the item with these attributes, or null when they don't say. */
    fun of(extra: CompoundTag): String? {
        val id = SkyblockItem.idIn(extra) ?: return null
        return when (id) {
            "PET" -> pet(extra)?.let { pet ->
                val tier = TIERS.indexOf(pet["tier"]?.asString?.uppercase(Locale.ROOT))
                pet["type"]?.asString?.takeIf { tier >= 0 }?.let { "${it.uppercase(Locale.ROOT)};$tier" }
            }
            // One that holds several enchantments is none of the books there are recipes with.
            "ENCHANTED_BOOK" -> single(extra, "enchantments") { name, level -> "$name;$level" }
            "RUNE", "UNIQUE_RUNE" -> single(extra, "runes") { name, level -> "${name}_RUNE;$level" }
            "ATTRIBUTE_SHARD" -> single(extra, "attributes") { name, level -> "ATTRIBUTE_SHARD_$name;$level" }
            "POTION" -> (word(extra, "potion_name") ?: word(extra, "potion"))
                ?.let { "POTION_$it;${extra.getIntOr("potion_level", 1)}" }

            "ABICASE" -> word(extra, "model")?.let { "ABICASE_$it" }
            else -> hat(id, extra) ?: ofId(id)
        }
    }

    /** The type that [id] alone gives away, or null for one of the families. */
    fun ofId(id: String?): String? = when (id) {
        null, in FAMILIES -> null
        else -> id.replace(VARIANT, "$1-$2")
    }

    /** The other way around: how Hypixel's commands spell the item, or null for a kind of one of the families. */
    fun commandId(type: String): String? = if (';' in type) null else type.replace(DAMAGE, ":$1")

    /** The party hats, which come in colours and moods. */
    private fun hat(id: String, extra: CompoundTag): String? {
        if ("_HAT_" !in id) return null
        word(extra, "party_hat_emoji")?.let { return "PARTY_HAT_SLOTH_$it" }
        val color = word(extra, "party_hat_color")?.takeUnless { id.endsWith(it) } ?: return null
        val animated = id.endsWith("_ANIMATED") || id == "PARTY_HAT_CRAB" && extra.getIntOr("party_hat_year", 0) == 2022
        return id.removeSuffix("_ANIMATED") + "_$color" + if (animated) "_ANIMATED" else ""
    }

    /** What Hypixel knows about a pet, which it keeps as JSON inside one string. */
    internal fun pet(extra: CompoundTag): JsonObject? = SkyblockItem.stringIn(extra, "petInfo")?.let { text ->
        runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull()
    }

    private fun single(extra: CompoundTag, key: String, write: (String, Int) -> String): String? {
        val all = extra.getCompoundOrEmpty(key)
        val name = all.keySet().singleOrNull() ?: return null
        return write(name.uppercase(Locale.ROOT), all.getIntOr(name, 1))
    }

    private fun word(extra: CompoundTag, key: String): String? =
        SkyblockItem.stringIn(extra, key)?.uppercase(Locale.ROOT)?.replace(' ', '_')
}

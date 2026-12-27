package net.trilleo.skyblock.item

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.trilleo.repo.LiveItemStacks
import net.trilleo.repo.SkyblockRepo
import java.util.*

/**
 * Everything one stack can be recognised by.
 *
 * @property id its Skyblock id, `HYPERION`, or null for an item Skyblock knows nothing of.
 * @property type exactly which item it is where the id does not say, `AMMONITE;4`: see [ItemType].
 * @property uuid what tells this one copy from every other, or null for an item that stacks.
 * @property vanilla the Minecraft item it is, `minecraft:diamond_hoe`.
 */
data class ItemIdentity(val id: String?, val type: String? = ItemType.ofId(id), val uuid: String? = null, val vanilla: String? = null) {
    companion object {
        /** Null for an empty stack. Copies the stack's data once, so not for every frame: see [HeldItem]. */
        fun of(stack: ItemStack): ItemIdentity? {
            if (stack.isEmpty) return null
            val vanilla = BuiltInRegistries.ITEM.getKey(stack.item).toString()
            val extra = SkyblockItem.attributes(stack) ?: return ItemIdentity(null, vanilla = vanilla)
            return ItemIdentity(SkyblockItem.idIn(extra), ItemType.of(extra), SkyblockItem.uuidIn(extra), vanilla)
        }
    }
}

/**
 * What an item setting in this mod may hold, and how that text is compared with an item.
 *
 * Every item a player can choose is stored as text of one of these forms:
 *
 *  - **`"HYPERION"`**: every copy of a Skyblock item, by its id. `"PET"` is every pet.
 *  - **`"AMMONITE;4"`, `"SHARPNESS;7"`, `"INK_SACK-4"`**: one kind of an item whose id does not say which it is, written
 *    the way the live item data writes it. See [ItemType].
 *  - **`"uuid:3f2a…|Heroic Hyperion"`**: one single copy, by what tells it from all the others. What follows the bar is
 *    what it was called when it was chosen. It is only there to be read, since nobody knows their sword by its uuid.
 *  - **`"minecraft:diamond_hoe"`**: anything that is this Minecraft item underneath, for settings that take one.
 *  - **`""`**: not chosen yet.
 *
 * A setting that takes several holds a list of these, or where its file has a single text, those with commas in between.
 *
 * The forms cannot be mistaken for each other: a Skyblock id has no colon except before a number, which is another way
 * to write a dash, and no Minecraft namespace is called `uuid`.
 *
 * ### Adding an item setting to a feature
 *
 * Use `ConfigCategory.Builder.item` or `.items`, which produce the row that opens
 * [net.trilleo.picker.gui.ItemPickerScreen], store what they give, and ask [matches]. Do not hand-roll a field for it.
 */
object ItemValue {
    const val NONE: String = ""
    const val SEPARATOR: Char = ','

    private const val UUID_PREFIX = "uuid:"
    private const val NAME_MARK = '|'
    private const val MOST_NAME = 48

    /** The longest one value gets, and the limit of a list of them. */
    const val MAX_LENGTH: Int = 128
    const val MAX_LIST_LENGTH: Int = 4096

    private val UUID_FORM = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

    /** `ink_sack:4`, which is how Hypixel writes it and how an older Hex kept it, taking it for a Minecraft item. */
    private val VARIANT = Regex("(?:SKYBLOCK:)?([A-Z0-9_]+):(\\d+)")

    fun isUuid(value: String): Boolean = value.startsWith(UUID_PREFIX)

    /** Whether [value] names a Minecraft item rather than a Skyblock one. */
    fun isVanilla(value: String): Boolean = ':' in value && !isUuid(value)

    /** The value for the one copy with this [uuid], which is called [name]. */
    fun ofUuid(uuid: String, name: String = ""): String {
        val called = name.filter { it != NAME_MARK && it != SEPARATOR && !it.isISOControl() }.trim().take(MOST_NAME).trim()
        return UUID_PREFIX + uuid.trim().lowercase(Locale.ROOT) + if (called.isEmpty()) "" else "$NAME_MARK$called"
    }

    /** The uuid in [value], or null when it is not of that form. */
    fun uuid(value: String): String? = if (isUuid(value)) value.removePrefix(UUID_PREFIX).substringBefore(NAME_MARK) else null

    /** What the copy that [value] names was called when it was chosen. Often empty. */
    fun uuidName(value: String): String = if (isUuid(value)) value.substringAfter(NAME_MARK, "") else ""

    /** Puts one value that was typed, or read from a file of any age, in the stored form. */
    fun normalize(raw: String): String {
        val text = raw.trim()
        if (text.startsWith(UUID_PREFIX, ignoreCase = true)) {
            val rest = text.substring(UUID_PREFIX.length)
            val uuid = rest.substringBefore(NAME_MARK).trim()
            return if (uuid.isEmpty()) NONE else ofUuid(uuid, rest.substringAfter(NAME_MARK, ""))
        }
        if (UUID_FORM.matches(text)) return ofUuid(text)
        val upper = text.uppercase(Locale.ROOT)
        VARIANT.matchEntire(upper)?.let { return "${it.groupValues[1]}-${it.groupValues[2]}" }
        return if (':' in text) text.lowercase(Locale.ROOT) else upper
    }

    /**
     * The same for an item that something is drawn as: a note's, or a ring slice's. Up to 1.15.1 that was always a Minecraft
     * item, in lower case and often without the `minecraft:` in front. Skyblock's own ids are in upper case, so the two can
     * be told apart.
     */
    fun normalizeIcon(raw: String): String {
        val text = raw.trim()
        val bare = text.isNotEmpty() && ':' !in text && text == text.lowercase(Locale.ROOT)
        return normalize(if (bare) "minecraft:$text" else text)
    }

    /** The values in [list], one by one, in the stored form. */
    fun entries(list: String): List<String> = clean(list.split(SEPARATOR))

    fun join(entries: Collection<String>): String = entries.joinToString("$SEPARATOR ")

    fun normalizeList(raw: String): String = join(entries(raw))

    /** [entries] in the stored form, without blanks and without the same one twice. */
    fun clean(entries: Iterable<String?>): List<String> =
        entries.map { normalize(it.orEmpty()) }.filter { it.isNotEmpty() }.distinctBy { uuid(it) ?: it }

    /** Whether two values mean the same item, whatever a single copy was called when either was chosen. */
    fun same(a: String, b: String): Boolean = a == b || isUuid(a) && uuid(a) == uuid(b)

    /** Whether [item] is what [value], in its stored form, names. */
    fun matches(value: String, item: ItemIdentity): Boolean = when {
        value.isEmpty() -> false
        isUuid(value) -> item.uuid != null && value.startsWith(item.uuid, UUID_PREFIX.length) &&
                (value.length == UUID_PREFIX.length + item.uuid.length || value[UUID_PREFIX.length + item.uuid.length] == NAME_MARK)

        isVanilla(value) -> value == item.vanilla
        else -> value == item.id || value == item.type
    }

    /** Whether [item] is any of [values]. */
    fun matchesAny(values: List<String>, item: ItemIdentity?): Boolean =
        item != null && values.any { matches(it, item) }

    /** The same for several in one text. */
    fun matchesList(list: String, item: ItemIdentity?): Boolean = when {
        item == null || list.isEmpty() -> false
        SEPARATOR !in list -> matches(list, item)
        else -> list.splitToSequence(SEPARATOR).any { matches(it.trim(), item) }
    }

    /** The narrowest value for [item]: this one copy where it has a uuid and [single] allows it, and its kind otherwise. */
    fun of(item: ItemIdentity, name: String, single: Boolean, vanilla: Boolean): String = when {
        single && item.uuid != null -> ofUuid(item.uuid, name)
        item.type != null -> item.type
        item.id != null -> item.id
        vanilla && item.vanilla != null -> item.vanilla
        else -> NONE
    }

    // ---- showing it ------------------------------------------------------------------------------------

    /** What [value] is called, in the colour of its rarity where that is known. */
    fun name(value: String): Component {
        if (value.isEmpty()) return Component.translatable("hex.item.none")
        if (isUuid(value)) {
            val called = uuidName(value)
            return if (called.isEmpty()) Component.translatable("hex.item.one_copy", uuid(value).orEmpty().take(8)) else Component.literal(called)
        }
        if (isVanilla(value)) {
            val item = Identifier.tryParse(value)?.takeIf(BuiltInRegistries.ITEM::containsKey)?.let(BuiltInRegistries.ITEM::getValue)
            return item?.let { Component.translatable(it.descriptionId) } ?: Component.literal(value)
        }
        // Without the live data there is only the id, which says enough.
        return SkyblockRepo.data.items[value]?.let(LiveItemStacks::name) ?: Component.literal(value)
    }

    /** What a button says for [values]: the item, or how many there are. */
    fun describe(values: List<String>): Component = when (values.size) {
        0 -> Component.translatable("hex.item.none")
        1 -> name(values.first())
        else -> Component.translatable("hex.item.several", name(values.first()), values.size - 1)
    }
}

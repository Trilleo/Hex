package net.trilleo.notebook

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.trilleo.notebook.NoteIcon.DEFAULT
import net.trilleo.repo.LiveItemStacks
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.item.ItemValue

/**
 * Turning a note's icon id into something drawable.
 *
 * An icon is stored as an [ItemValue] rather than as one of a few blessed choices, so every Skyblock item and the whole
 * of Minecraft's registry are available without this having to know about any of it. The cost is that the id can be wrong,
 * or a Skyblock item's while there is no live data. [resolve] answers that with the default book rather than with nothing:
 * an icon column that is sometimes blank reads as a rendering bug.
 *
 * What is cached is the *holder*, not a stack. Resolving happens per visible row per frame, so the registry
 * parse and lookup are worth keeping; the [ItemStack] itself is not, because a stack snapshots the item's
 * components at construction and those are bound per world — see [resolve].
 */
object NoteIcon {

    /** The icon a note gets when it names none, and the fallback for one that names something unknown. */
    private val DEFAULT: Holder.Reference<Item> = Items.WRITABLE_BOOK.builtInRegistryHolder()

    private val cache = HashMap<String, Holder.Reference<Item>>()

    /** The Skyblock items in use as icons. Good for one world and one set of live data, for the reason in [resolve]. */
    private val skyblock = HashMap<String, ItemStack>()
    private var skyblockData: SkyblockData? = null
    private var skyblockLevel: ClientLevel? = null

    /**
     * The stack to draw for [id], or null when there is nothing safe to draw yet.
     *
     * Item components are data-driven, so they are bound when a world's data packs load and are *unbound*
     * before that — on the title screen, which the notebook can be opened from. Constructing an [ItemStack]
     * there throws (`Components not bound yet`), and inside a screen's extract pass that throw is a client
     * crash, so this reports "no icon" instead and the row simply leaves the slot empty. The next time the
     * screen is opened in a world the icons are back.
     *
     * A fresh stack per call rather than a cached one for the same reason: a stack copies the item's
     * components as they were bound when it was built, so one kept across a world change would be drawn with
     * another world's data. A Skyblock item costs more to make, so those are kept until either changes.
     */
    fun resolve(id: String): ItemStack? {
        val value = ItemValue.normalizeIcon(id)
        if (value.isNotEmpty() && !ItemValue.isVanilla(value)) skyblockIcon(value)?.let { return it }
        val holder = holderFor(value)
        if (!holder.areComponentsBound()) return null
        return ItemStack(holder)
    }

    private fun skyblockIcon(value: String): ItemStack? {
        if (!LiveItemStacks.ready) return null
        val data = SkyblockRepo.data
        val level = Minecraft.getInstance().level
        if (data !== skyblockData || level !== skyblockLevel) {
            skyblock.clear()
            skyblockData = data
            skyblockLevel = level
        }
        skyblock[value]?.let { return it }
        return data.items[value]?.let(LiveItemStacks::of)?.also { skyblock[value] = it }
    }


    /** The holder [id] names, or [DEFAULT] when it is blank, malformed, or names nothing this client has. */
    private fun holderFor(id: String): Holder.Reference<Item> {
        val trimmed = id.trim()
        if (trimmed.isEmpty()) return DEFAULT
        return cache.getOrPut(trimmed) {
            val parsed = Identifier.tryParse(trimmed) ?: return@getOrPut DEFAULT
            BuiltInRegistries.ITEM.get(parsed).orElse(DEFAULT)
        }
    }
}

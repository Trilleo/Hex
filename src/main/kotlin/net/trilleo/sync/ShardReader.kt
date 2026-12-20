package net.trilleo.sync

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.ItemStack
import net.trilleo.util.TextClean

/**
 * Watches for the Attribute Menu and the Hunting Box, reads them while open, and hands one [MenuSnapshot] to
 * [SyncQueue] when the player leaves the menu.
 *
 * The Hunting Box gives more than counts: each shard's lore names the attribute it grants and that attribute's
 * level (`Yummy X (Foraging)`), so a look at the box also brings the levels of every shard in it up to date —
 * no trip to the Attribute Menu needed.
 *
 * Polled from the tick rather than hooked into the screen, for the same reason as the rest of the mod's
 * Skyblock readers: a best-effort reader should degrade when Hypixel changes something, not fail to load.
 * The menu is re-read every few ticks while open because its items arrive over several packets after the
 * screen appears.
 *
 * All the text interpretation is [ShardText]'s; this only walks the slots.
 */
object ShardReader {

    private var session: MenuSession? = null
    private var ticksUntilRead = 0

    /**
     * Whether a shard menu is open right now. [SyncQueue] holds its automatic sync while it is, so syphoning
     * shard after shard in the Hunting Box goes up as one sync when the player closes it, not one a minute.
     */
    @Volatile
    var menuOpen: Boolean = false
        private set

    /** Drops a half-read visit without sending it; the next server is not where it was read. */
    fun reset() {
        val wasOpen = menuOpen
        session = null
        menuOpen = false
        ticksUntilRead = 0
        // Syphon reports held for this visit to end still go up.
        if (wasOpen) SyncQueue.menuClosed(null)
    }

    /** A syphon report named these attributes. Only an open Hunting Box visit needs to know. */
    fun onSyphoned(attributes: List<String>) {
        val current = session?.takeIf { it.menu == ShardMenu.HUNTING_BOX } ?: return
        attributes.forEach(current::noteSyphoned)
    }

    fun tick(client: Minecraft) {
        val screen = client.gui.screen() as? AbstractContainerScreen<*>
        val page = screen?.let { ShardText.menuPage(TextClean.strip(it.title.string)) }

        val current = session
        if (current != null && page?.menu != current.menu) {
            session = null
            menuOpen = false
            SyncQueue.menuClosed(current.snapshot())
        }
        if (page == null) return
        menuOpen = true

        if (--ticksUntilRead > 0) return
        ticksUntilRead = READ_INTERVAL_TICKS

        val menu = screen.menu as? ChestMenu ?: return
        val active = session ?: MenuSession(page.menu).also { session = it }
        runCatching { read(menu, page, active) }
    }

    private fun read(menu: ChestMenu, page: MenuPage, into: MenuSession) {
        val container = menu.container
        val size = minOf(container.containerSize, menu.rowCount * 9)
        val entries = LinkedHashMap<String, Int>()
        val attributes = HashMap<String, List<String>>()
        var loaded = false
        var searching = false

        for (slot in 0 until size) {
            val stack = container.getItem(slot)
            if (stack.isEmpty) continue
            loaded = true
            val name = TextClean.strip(stack.hoverName.string)
            val lore = loreOf(stack)
            when (page.menu) {
                ShardMenu.ATTRIBUTES -> {
                    if (ShardText.isSearchActive(lore)) searching = true
                    ShardText.attributeEntry(name, lore)?.let { (shard, level) -> entries[shard] = level }
                }

                ShardMenu.HUNTING_BOX -> {
                    if (!ShardText.isContentSlot(slot)) {
                        if (ShardText.isSearchActive(lore)) searching = true
                        continue
                    }
                    val (shard, count) = ShardText.heldEntry(name, lore) ?: continue
                    entries[shard] = count
                    ShardText.heldAttributeLines(lore).takeIf { it.isNotEmpty() }?.let { attributes[shard] = it }
                }
            }
        }
        into.accept(page, entries, searching, loaded, attributes)
    }

    private fun loreOf(stack: ItemStack): List<String> =
        stack.get(DataComponents.LORE)?.lines()?.map { TextClean.strip(it.string) }.orEmpty()

    private const val READ_INTERVAL_TICKS = 5
}

package net.trilleo.picker.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.trilleo.picker.LocationCatalogue
import net.trilleo.picker.LocationFilter
import net.trilleo.picker.LocationRow
import net.trilleo.picker.PickerConfig
import net.trilleo.repo.LiveItemStacks
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.Islands
import net.trilleo.skyblock.LocationValue
import net.trilleo.skyblock.SkyblockLocation

/**
 * The location picker: the one screen every place in Hex is chosen on.
 *
 * Every island is here and, where the setting takes them, every area on it. What it gives back are the entries of a
 * [LocationValue]. A feature does not open it itself but adds a row with `ConfigCategory.Builder.location`.
 *
 * @param areas whether single areas can be chosen, or whole islands only.
 */
class LocationPickerScreen(
    parent: Screen?,
    subject: Component,
    initial: String,
    several: Boolean,
    optional: Boolean,
    private val areas: Boolean,
    apply: (String) -> Unit,
) : PickerScreen<LocationRow, LocationFilter>(
    parent, Component.translatable("hex.location.title"), subject, LocationValue.entries(initial), several, optional,
    { chosen -> apply(LocationValue.normalize(chosen.joinToString(","))) },
) {

    override var filter: LocationFilter = LocationFilter.ALL

    private lateinit var catalogue: LocationCatalogue
    private val icons = Icons()

    private var data: SkyblockData = SkyblockRepo.data
    private var here: Here = SkyblockLocation.here

    override val searchLabel: Component get() = Component.translatable(if (areas) "hex.location.search" else "hex.location.search_islands")
    override val shortcut: Component get() = Component.translatable("hex.location.here")
    override val shortcutTooltip: Component get() = Component.translatable(if (areas) "hex.location.here.tooltip_area" else "hex.location.here.tooltip")
    override val noneLabel: Component get() = Component.translatable("hex.location.anywhere")

    override fun reload() {
        data = SkyblockRepo.data
        here = SkyblockLocation.here
        catalogue = LocationCatalogue(Islands.all, areas, here, SkyblockLocation.areaTitle, PickerConfig::seenAreas)
    }

    override fun tick() {
        super.tick()
        if (data === SkyblockRepo.data && here == SkyblockLocation.here) return
        val couldBeHere = canUseShortcut()
        reload()
        if (couldBeHere == canUseShortcut()) refresh(keepPlace = true) else rebuildWidgets()
    }

    override fun createList(x: Int, y: Int, width: Int, height: Int): PickList<LocationRow> = Rows(x, y, width, height)

    override fun filters(): List<LocationFilter> = catalogue.filters.filter { several || it != LocationFilter.CHOSEN }

    override fun filterName(filter: LocationFilter): Component = Component.translatable("hex.location.filter.${filter.id}")

    override fun rows(): List<LocationRow> = catalogue.rows(filter, query, PickerConfig.settings.locations, chosen, open)

    override fun valueOf(row: LocationRow): String? = row.value

    override fun same(a: String, b: String): Boolean = LocationValue.same(a, b)

    override fun describe(chosen: List<String>): Component = LocationValue.describe(chosen.joinToString(","))

    override fun remember(chosen: List<String>) = PickerConfig.rememberLocations(chosen)

    override fun hint(): Component = when {
        query.isNotBlank() -> Component.translatable("hex.picker.no_match", query)
        filter == LocationFilter.CHOSEN -> Component.translatable("hex.picker.empty.chosen")
        else -> Component.translatable("hex.picker.empty.recent")
    }

    override fun canUseShortcut(): Boolean = catalogue.current != null

    /** The island the player is on, or with Shift only the area they are in. */
    override fun useShortcut() {
        val value = catalogue.currentArea.takeIf { minecraft.hasShiftDown() } ?: catalogue.current ?: return
        if (!isChosen(value)) choose(value)
        filter = LocationFilter.HERE
        refresh(keepPlace = false)
        reveal(value)
    }

    override fun toggleOpen(row: LocationRow): Boolean {
        if (row !is LocationRow.Whole || row.areas == 0) return false
        if (!open.remove(row.value)) open += row.value
        // Among the results of a search, or on the page of everything, the areas unfold below their island. The other
        // pages list what they are about and nothing else.
        if (filter != LocationFilter.ALL) filter = LocationFilter.ALL
        refresh(keepPlace = true)
        reveal(row.value)
        return true
    }

    private inner class Rows(x: Int, y: Int, width: Int, height: Int) : PickList<LocationRow>(x, y, width, height, ROW_HEIGHT, title) {

        override fun canChoose(row: LocationRow): Boolean = row !is LocationRow.Heading

        override fun beginFrame() = icons.beginFrame()

        override fun press(row: LocationRow, x: Int, doubled: Boolean) {
            val zone = areasText(row)?.let { font.width(it) + GAP * 3 + MARK } ?: 0
            if (x != NO_X && x >= this.width - zone - EDGE && toggleOpen(row)) return
            pressed(row, doubled)
        }

        private fun areasText(row: LocationRow): Component? {
            if (row !is LocationRow.Whole || row.areas == 0) return null
            return Component.translatable(if (row.open) "hex.location.areas.hide" else "hex.location.areas.show", row.areas)
        }

        override fun narrate(row: LocationRow): Component = row.value?.let { Component.literal(LocationValue.title(it)) } ?: Component.empty()

        override fun draw(extractor: GuiGraphicsExtractor, row: LocationRow, left: Int, top: Int, right: Int, hovered: Boolean, mouseX: Int, mouseY: Int) {
            val middle = top + ROW_HEIGHT / 2
            val textY = middle - font.lineHeight / 2
            if (row is LocationRow.Heading) {
                line(extractor, Component.translatable("hex.location.heading.${row.key}"), left + GAP, textY, right - left, HEADING)
                return
            }
            val under = row is LocationRow.Part && row.under
            val indent = left + if (under) INDENT else GAP
            if (!under && LiveItemStacks.ready) icon(row)?.let { extractor.item(it, indent, middle - ICON / 2) }

            var end = right
            if (row.value?.let(::isChosen) == true) extractor.text(font, "✔", end - MARK, textY, GOOD)
            end -= MARK + GAP
            areasText(row)?.let { text ->
                val overIt = hovered && mouseX >= end - font.width(text) - GAP
                extractor.text(font, text, end - font.width(text), textY, if (overIt) TEXT else SUB_TEXT)
                end -= font.width(text) + GAP * 2
            }
            if (row is LocationRow.Whole && row.here || row is LocationRow.Part && row.here) {
                val text = Component.translatable("hex.location.you_are_here")
                extractor.text(font, text, end - font.width(text), textY, GOOD)
                end -= font.width(text) + GAP * 2
            }

            val x = if (under) indent else indent + ICON + GAP
            when (row) {
                is LocationRow.Whole -> line(extractor, Component.literal(row.title), x, textY, end - x, TEXT)
                is LocationRow.Part -> {
                    val name = Component.literal(row.title)
                    line(extractor, name, x, textY, end - x, if (row.small) SMALL else TEXT)
                    val after = x + font.width(name) + GAP * 2
                    if (!under) line(extractor, Component.literal(row.island), after, textY, end - after, SUB_TEXT)
                }

                is LocationRow.Typed -> line(extractor, Component.translatable("hex.location.typed", LocationValue.title(row.value)), x, textY, end - x, TEXT)
                is LocationRow.Heading -> Unit
            }
            if (hovered && row is LocationRow.Typed) extractor.setTooltipForNextFrame(Component.translatable("hex.location.typed.tooltip"), mouseX, mouseY)
        }
    }

    private fun icon(row: LocationRow): ItemStack? {
        val mode = when (row) {
            is LocationRow.Whole -> row.mode
            is LocationRow.Part -> row.mode
            else -> null
        }
        return icons.get(mode.orEmpty()) { ItemStack(SIGNS[mode] ?: if (row is LocationRow.Typed) Items.WRITABLE_BOOK else Items.COMPASS) }
    }

    private companion object {
        const val ROW_HEIGHT = 20
        const val ICON = 16
        const val INDENT = 26
        const val GAP = 4
        const val MARK = 8
        const val EDGE = 12
        const val SMALL = 0xFFC0C0C0.toInt()

        /** What stands for each island, so that a list of names can be told apart at a glance. */
        val SIGNS: Map<String, Item> = mapOf(
            "dynamic" to Items.OAK_SAPLING,
            "hub" to Items.GRASS_BLOCK,
            "farming_1" to Items.WHEAT,
            "garden" to Items.SUNFLOWER,
            "foraging_1" to Items.JUNGLE_LOG,
            "foraging_2" to Items.SEAGRASS,
            "foraging_3" to Items.CACTUS,
            "fishing_1" to Items.LILY_PAD,
            "lotus_atoll" to Items.PINK_PETALS,
            "safari" to Items.LEAD,
            "mining_1" to Items.GOLD_ORE,
            "mining_2" to Items.REDSTONE_ORE,
            "mining_3" to Items.PRISMARINE,
            "crystal_hollows" to Items.AMETHYST_CLUSTER,
            "mineshaft" to Items.PACKED_ICE,
            "combat_1" to Items.COBWEB,
            "combat_3" to Items.END_STONE,
            "crimson_isle" to Items.NETHERRACK,
            "kuudra" to Items.MAGMA_BLOCK,
            "dungeon_hub" to Items.MOSSY_COBBLESTONE,
            "dungeon" to Items.WITHER_SKELETON_SKULL,
            "rift" to Items.MYCELIUM,
            "winter" to Items.SNOW_BLOCK,
            "dark_auction" to Items.EMERALD,
        )
    }
}

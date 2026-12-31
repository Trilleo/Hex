package net.trilleo.picker.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.trilleo.finder.FinderFeature
import net.trilleo.finder.ItemStore
import net.trilleo.finder.PlaceNames
import net.trilleo.finder.StackReader
import net.trilleo.finder.UpgradeNames
import net.trilleo.finder.model.ItemLedger
import net.trilleo.picker.ItemCatalogue
import net.trilleo.picker.ItemFilter
import net.trilleo.picker.ItemRow
import net.trilleo.picker.ItemScope
import net.trilleo.picker.PickerConfig
import net.trilleo.picker.RowKey
import net.trilleo.repo.LiveItemStacks
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.item.ItemIdentity
import net.trilleo.skyblock.item.ItemValue
import net.trilleo.skyblock.item.SkyblockItem

/**
 * The item picker: the one screen every item in Hex is chosen on.
 *
 * Every Skyblock item is here, from the live item data, and with a [scope] that allows it every single copy the player
 * owns, from what the item finder remembers. What it gives back is an [ItemValue]. A feature does not open it itself but
 * adds a row with `ConfigCategory.Builder.item`.
 *
 * @param vanilla whether plain Minecraft items can be chosen as well.
 */
class ItemPickerScreen(
    parent: Screen?,
    subject: Component,
    initial: List<String>,
    several: Boolean,
    optional: Boolean,
    private val scope: ItemScope,
    private val vanilla: Boolean,
    apply: (List<String>) -> Unit,
) : PickerScreen<ItemRow, ItemFilter>(parent, Component.translatable("hex.item.title"), subject, initial, several, optional, apply) {

    override var filter: ItemFilter = if (scope == ItemScope.COPIES) ItemFilter.OWNED else ItemFilter.ALL

    private lateinit var catalogue: ItemCatalogue
    private val icons = Icons()

    // What the catalogue was built from, to notice when it is out of date.
    private var data: SkyblockData = SkyblockRepo.data
    private var ledger: ItemLedger? = null
    private var revision = -1

    private val vanillaItems: List<Pair<String, String>> by lazy {
        if (!vanilla) emptyList() else BuiltInRegistries.ITEM.filter { it !== Items.AIR }
            .map { BuiltInRegistries.ITEM.getKey(it).toString() to Component.translatable(it.descriptionId).string }.sortedBy { it.second }
    }

    override val searchLabel: Component get() = Component.translatable("hex.item.search")
    override val shortcut: Component get() = Component.translatable("hex.item.held")
    override val shortcutTooltip: Component
        get() = Component.translatable(if (scope == ItemScope.KINDS_AND_COPIES) "hex.item.held.tooltip_copy" else "hex.item.held.tooltip")
    override val noneLabel: Component get() = Component.translatable("hex.item.clear")

    override fun reload() {
        data = SkyblockRepo.data
        ledger = ItemStore.ledger
        revision = ItemStore.ledger.revision
        catalogue = ItemCatalogue(data.items, FinderFeature.owned(minecraft), scope, FinderFeature::typeOf, vanillaItems)
    }

    override fun tick() {
        super.tick()
        if (data === SkyblockRepo.data && ledger === ItemStore.ledger && revision == ItemStore.ledger.revision) return
        reload()
        refresh(keepPlace = true)
    }

    override fun createList(x: Int, y: Int, width: Int, height: Int): PickList<ItemRow> = Rows(x, y, width, height)

    override fun filters(): List<ItemFilter> = catalogue.filters.filter { several || it != ItemFilter.CHOSEN }

    override fun filterName(filter: ItemFilter): Component = Component.translatable("hex.item.filter.${filter.id}")

    override fun rows(): List<ItemRow> = catalogue.rows(filter, query, PickerConfig.settings.items, chosen, open)

    override fun keyOf(row: ItemRow): RowKey<ItemFilter>? = row.key

    override fun same(a: String, b: String): Boolean = ItemValue.same(a, b)

    override fun describe(chosen: List<String>): Component = ItemValue.describe(chosen)

    override fun remember(chosen: List<String>) = PickerConfig.rememberItems(chosen)

    override fun hint(): Component = when {
        query.isNotBlank() -> Component.translatable("hex.picker.no_match", query)
        filter == ItemFilter.OWNED -> Component.translatable("hex.item.empty.owned")
        filter == ItemFilter.RECENT -> Component.translatable("hex.picker.empty.recent")
        filter == ItemFilter.CHOSEN -> Component.translatable("hex.picker.empty.chosen")
        else -> Component.translatable("hex.item.empty.no_data")
    }

    // ---- the held item ---------------------------------------------------------------------------------

    private fun held(single: Boolean): String {
        val stack = minecraft.player?.mainHandItem ?: return ItemValue.NONE
        val item = ItemIdentity.of(stack) ?: return ItemValue.NONE
        if (scope == ItemScope.COPIES && item.uuid == null) return ItemValue.NONE
        return ItemValue.of(item, SkyblockItem.displayName(stack), single && scope != ItemScope.KINDS, vanilla)
    }

    override fun canUseShortcut(): Boolean = held(single = true).isNotEmpty()

    /** This one copy, or with Shift every copy of it. */
    override fun useShortcut() {
        val value = held(single = scope == ItemScope.COPIES || !minecraft.hasShiftDown()).ifEmpty { return }
        if (!isChosen(value)) choose(value)
        if (scope == ItemScope.KINDS_AND_COPIES) held(single = false).takeIf { it.isNotEmpty() }?.let { open += RowKey(ItemFilter.ALL, it) }
        // The page of the player's own items has only those of Skyblock.
        show(if (ItemValue.isVanilla(value)) ItemFilter.VANILLA else ItemFilter.OWNED, value)
    }

    override fun canOpen(row: ItemRow): Boolean = row is ItemRow.Kind && scope == ItemScope.KINDS_AND_COPIES && !row.owned?.copies.isNullOrEmpty()

    // ---- lines -----------------------------------------------------------------------------------------

    private inner class Rows(x: Int, y: Int, width: Int, height: Int) : PickList<ItemRow>(x, y, width, height, ROW_HEIGHT, title) {

        override fun canChoose(row: ItemRow): Boolean = row !is ItemRow.Heading

        override fun keyOf(row: ItemRow): Any? = row.key

        override fun beginFrame() = icons.beginFrame()

        override fun press(row: ItemRow, x: Int, doubled: Boolean) {
            if (x != NO_X && x >= this.width - copiesWidth(row) - EDGE && toggleOpen(row)) return
            pressed(row, doubled)
        }

        /** How much of the right end of the line shows and hides the copies, or nothing. */
        private fun copiesWidth(row: ItemRow): Int = copiesText(row)?.let { font.width(it) + GAP * 3 + MARK } ?: 0

        private fun copiesText(row: ItemRow): Component? {
            if (row !is ItemRow.Kind || scope != ItemScope.KINDS_AND_COPIES) return null
            val copies = row.owned?.copies?.size?.takeIf { it > 0 } ?: return null
            return Component.translatable(if (row.open) "hex.item.copies.hide" else "hex.item.copies.show", copies)
        }

        override fun narrate(row: ItemRow): Component = when (row) {
            is ItemRow.Copy -> Component.translatable("hex.picker.row", row.copy.face.name, PlaceNames.of(row.copy.place))
            else -> row.value?.let(ItemValue::name) ?: Component.empty()
        }

        override fun draw(extractor: GuiGraphicsExtractor, row: ItemRow, left: Int, top: Int, right: Int, hovered: Boolean, mouseX: Int, mouseY: Int) {
            val middle = top + ROW_HEIGHT / 2
            if (row is ItemRow.Heading) {
                line(extractor, Component.translatable("hex.item.heading.${row.section.id}"), left + GAP, middle - font.lineHeight / 2, right - left, HEADING)
                return
            }
            val indent = left + if (row is ItemRow.Copy && row.under) INDENT else GAP
            val stack = stackOf(row)
            stack?.let { extractor.item(it, indent, middle - ICON / 2) }

            var end = right
            if (row.value?.let(::isChosen) == true) extractor.text(font, "✔", end - MARK, middle - font.lineHeight / 2, GOOD)
            end -= MARK + GAP
            copiesText(row)?.let { text ->
                val overIt = hovered && mouseX >= end - font.width(text) - GAP
                extractor.text(font, text, end - font.width(text), middle - font.lineHeight / 2, if (overIt) TEXT else SUB_TEXT)
                end -= font.width(text) + GAP * 2
            }
            // Where each one is a copy of its own, the number of copies has said it.
            val owned = (row as? ItemRow.Kind)?.owned
            val count = owned?.count ?: 0
            if (count > 1 && (scope != ItemScope.KINDS_AND_COPIES || owned?.copies?.size?.toLong() != count)) {
                val text = "×" + PlaceNames.number(count)
                extractor.text(font, text, end - font.width(text), middle - font.lineHeight / 2, GOOD)
                end -= font.width(text) + GAP * 2
            }

            val x = indent + ICON + GAP
            line(extractor, nameOf(row, stack), x, middle - font.lineHeight - 1, end - x, TEXT)
            line(extractor, under(row), x, middle + 1, end - x, SUB_TEXT)
            if (hovered && mouseX in indent until end && stack != null && !stack.isEmpty && hasTooltip(row)) {
                extractor.setTooltipForNextFrame(font, stack, mouseX, mouseY)
            }
        }
    }

    private fun hasTooltip(row: ItemRow): Boolean = row is ItemRow.Copy || row is ItemRow.Kind && (row.item != null || row.owned != null)

    private fun stackOf(row: ItemRow): ItemStack? {
        if (!LiveItemStacks.ready) return null
        return when (row) {
            is ItemRow.Copy -> icons.get(row.copy.item) { StackReader.stack(minecraft, row.copy.face) }
            is ItemRow.Kind -> icons.get(row.value) {
                val vanillaItem = if (ItemValue.isVanilla(row.value)) Identifier.tryParse(row.value)?.let(BuiltInRegistries.ITEM::getOptional)?.orElse(null) else null
                when {
                    row.item != null -> LiveItemStacks.of(row.item)
                    row.owned != null -> StackReader.stack(minecraft, row.owned.face)
                    vanillaItem != null -> ItemStack(vanillaItem)
                    else -> ItemStack(if (ItemValue.isUuid(row.value)) Items.NAME_TAG else Items.PAPER)
                }
            }

            else -> icons.get("typed") { ItemStack(Items.WRITABLE_BOOK) }
        }
    }

    /** A copy goes by the name it has, in Hypixel's own colours. */
    private fun nameOf(row: ItemRow, stack: ItemStack?): Component = when (row) {
        is ItemRow.Copy -> stack?.get(DataComponents.CUSTOM_NAME) ?: Component.literal(row.copy.face.name)
        is ItemRow.Typed -> Component.translatable("hex.item.typed", row.value)
        is ItemRow.Kind -> if (row.item == null && row.owned != null) Component.literal(row.owned.face.name) else ItemValue.name(row.value)
        is ItemRow.Heading -> Component.empty()
    }

    private fun under(row: ItemRow): Component = when (row) {
        is ItemRow.Copy -> {
            val upgrades = UpgradeNames.of(row.copy.face.upgrades)
            val place = PlaceNames.of(row.copy.place)
            if (upgrades.string.isEmpty()) place else Component.translatable("hex.picker.row", place, upgrades)
        }

        is ItemRow.Kind -> when {
            ItemValue.isUuid(row.value) -> Component.translatable("hex.item.copy_elsewhere")
            row.item != null && row.item.kind.isNotEmpty() -> Component.translatable("hex.picker.row", row.item.kind, row.value)
            else -> Component.literal(row.value)
        }

        is ItemRow.Typed -> Component.translatable("hex.item.typed.hint")
        is ItemRow.Heading -> Component.empty()
    }

    private companion object {
        const val ROW_HEIGHT = 24
        const val ICON = 16
        const val INDENT = 22
        const val GAP = 4
        const val MARK = 8

        /** The scroll bar and what is left of it. */
        const val EDGE = 12
    }
}

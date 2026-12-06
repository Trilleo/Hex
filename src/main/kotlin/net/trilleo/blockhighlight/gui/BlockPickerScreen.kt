package net.trilleo.blockhighlight.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ContainerObjectSelectionList
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarratableEntry
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.trilleo.blockhighlight.BlockHighlightConfig
import net.trilleo.blockhighlight.BlockIds
import net.trilleo.blockhighlight.model.BlockRule
import java.util.*

/**
 * Chooses which blocks one rule outlines: every block in the registry, searchable by name or id, each row
 * toggling that block in or out of the rule.
 *
 * Edits apply as they are made, like the colour picker's: this screen opens nothing, so there is no child to
 * lose a working copy to, and the outlines in the world behind it update as blocks are ticked.
 *
 * An id the rule holds that this client has no block for — a typo in a hand-edited file, or a block from a mod
 * that is not installed — is still listed under **Selected**, marked unknown, so it can be removed.
 */
class BlockPickerScreen(
    private val parent: Screen?,
    private val rule: BlockRule,
) : Screen(Component.translatable("hex.block_highlights.picker.title")) {

    private var list: PickerList? = null
    private var search: EditBox? = null
    private var filterButton: Button? = null
    private var selectedOnly: Boolean = false

    /** Every block as a row model, built once per screen from the registry. */
    private var choices: List<Choice> = emptyList()

    override fun init() {
        choices = BlockIds.ids().map { id ->
            val block = BlockIds.block(id)
            Choice(id, block?.name?.string ?: id, block?.let { ItemStack(it.asItem()) } ?: ItemStack.EMPTY)
        }
        // Start on the rule's own blocks when it has any: that is what someone opening this usually came to see.
        selectedOnly = rule.blocks.isNotEmpty()

        addRenderableWidget(StringWidget(MARGIN, 8, width - MARGIN * 2, 12, title, font))

        val listTop = TOP + SEARCH_HEIGHT + GAP
        list = addRenderableWidget(PickerList(minecraft, width, height - listTop - FOOTER_HEIGHT, listTop))

        val searchWidth = (width - MARGIN * 2 - FILTER_WIDTH - GAP).coerceAtLeast(60)
        search = addRenderableWidget(
            EditBox(font, MARGIN, TOP, searchWidth, SEARCH_HEIGHT, Component.translatable("hex.block_highlights.picker.search")),
        ).apply {
            setHint(Component.translatable("hex.block_highlights.picker.search"))
            setMaxLength(64)
            setResponder { rebuildList() }
        }
        filterButton = addRenderableWidget(
            Button.builder(filterLabel()) { selectedOnly = !selectedOnly; filterButton?.message = filterLabel(); rebuildList() }
                .bounds(MARGIN + searchWidth + GAP, TOP, FILTER_WIDTH, SEARCH_HEIGHT)
                .build(),
        )

        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.picker.clear")) {
                rule.blocks.clear()
                BlockHighlightConfig.save()
                rebuildList()
            }
                .bounds(MARGIN, height - BUTTON_HEIGHT - GAP, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.picker.clear.tooltip")))
                .build(),
        )
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.picker.done")) { onClose() }
                .bounds(width - MARGIN - BUTTON_WIDTH, height - BUTTON_HEIGHT - GAP, BUTTON_WIDTH, BUTTON_HEIGHT)
                .build(),
        )

        rebuildList()
        setInitialFocus(search!!)
    }

    private fun filterLabel(): Component = if (selectedOnly) {
        Component.translatable("hex.block_highlights.picker.filter.selected", rule.blocks.size)
    } else {
        Component.translatable("hex.block_highlights.picker.filter.all")
    }

    private fun rebuildList() {
        val typed = search?.value.orEmpty().trim().lowercase(Locale.ROOT)
        val pool = if (selectedOnly) {
            val known = choices.associateBy { it.id }
            rule.blocks.map { id -> known[id] ?: Choice(id, id, ItemStack.EMPTY, unknown = true) }
        } else {
            choices
        }
        val shown = if (typed.isEmpty()) pool else pool.filter {
            it.id.contains(typed) || it.name.lowercase(Locale.ROOT).contains(typed)
        }
        filterButton?.message = filterLabel()
        list?.show(shown, Component.translatable(
            if (selectedOnly && rule.blocks.isEmpty()) "hex.block_highlights.picker.none_selected"
            else "hex.block_highlights.picker.no_match",
        ))
    }

    private fun toggle(id: String) {
        if (id in rule.blocks) rule.blocks.remove(id) else rule.blocks.add(id)
        rule.normalizeBlocks()
        // Saved rather than marked dirty: a click is a discrete change, and the scanner re-reads the rule anyway.
        BlockHighlightConfig.save()
        filterButton?.message = filterLabel()
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        BlockHighlightConfig.save()
    }

    /** One block offered: its id, its name in the player's language, and the item that draws its icon. */
    private class Choice(val id: String, val name: String, val icon: ItemStack, val unknown: Boolean = false)

    private inner class PickerList(minecraft: Minecraft, width: Int, height: Int, top: Int) :
        ContainerObjectSelectionList<PickerList.Row>(minecraft, width, height, top, ROW_HEIGHT) {

        override fun getRowWidth(): Int = width - 24

        override fun scrollBarX(): Int = x + width - 8

        fun show(shown: List<Choice>, emptyHint: Component) {
            clearEntries()
            if (shown.isEmpty()) addEntry(HintRow(emptyHint)) else shown.forEach { addEntry(ChoiceRow(it)) }
            setScrollAmount(0.0)
        }

        abstract inner class Row : ContainerObjectSelectionList.Entry<Row>()

        /**
         * The whole row is one button that toggles the block, with the icon and text drawn over it — the same
         * arrangement the sound picker's rows use, for its click routing and keyboard focus.
         */
        inner class ChoiceRow(private val choice: Choice) : Row() {
            private val button: Button = Button.builder(Component.empty()) { toggle(choice.id) }
                .bounds(0, 0, 10, WIDGET_HEIGHT)
                .build()

            override fun children(): List<AbstractWidget> = listOf(button)

            override fun narratables(): List<NarratableEntry> = listOf(button)

            override fun extractContent(
                extractor: GuiGraphicsExtractor,
                mouseX: Int,
                mouseY: Int,
                hovered: Boolean,
                delta: Float,
            ) {
                button.x = contentX
                button.y = contentYMiddle - WIDGET_HEIGHT / 2
                button.width = contentWidth
                button.extractRenderState(extractor, mouseX, mouseY, delta)

                val font = Minecraft.getInstance().font
                val chosen = choice.id in rule.blocks
                var x = contentX + 4
                if (!choice.icon.isEmpty) extractor.item(choice.icon, x, contentYMiddle - 8)
                x += 16 + 6

                val tick = if (chosen) "✔ " else ""
                // literal: the name is already translated by the game, and the id is not language.
                extractor.text(font, tick + choice.name, x, contentYMiddle - font.lineHeight / 2,
                    if (chosen) CHOSEN_COLOR else NAME_COLOR)
                val sub = if (choice.unknown) {
                    Component.translatable("hex.block_highlights.picker.unknown").string
                } else {
                    choice.id
                }
                val subX = contentRight - 6 - font.width(sub)
                extractor.text(font, sub, subX, contentYMiddle - font.lineHeight / 2,
                    if (choice.unknown) ERROR_COLOR else SUB_COLOR)
            }
        }

        inner class HintRow(private val text: Component) : Row() {
            override fun children(): List<AbstractWidget> = emptyList()

            override fun narratables(): List<NarratableEntry> = emptyList()

            override fun extractContent(
                extractor: GuiGraphicsExtractor,
                mouseX: Int,
                mouseY: Int,
                hovered: Boolean,
                delta: Float,
            ) {
                val font = Minecraft.getInstance().font
                val x = contentX + (contentWidth - font.width(text)) / 2
                extractor.text(font, text, x, contentYMiddle - font.lineHeight / 2, SUB_COLOR)
            }
        }
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 24
        const val SEARCH_HEIGHT = 20
        const val FILTER_WIDTH = 110
        const val FOOTER_HEIGHT = 34
        const val BUTTON_WIDTH = 90
        const val BUTTON_HEIGHT = 20
        const val GAP = 6
        const val ROW_HEIGHT = 22
        const val WIDGET_HEIGHT = 20

        const val NAME_COLOR = 0xFFFFFFFF.toInt()
        const val CHOSEN_COLOR = 0xFF80E080.toInt()
        const val SUB_COLOR = 0xFF909090.toInt()
        const val ERROR_COLOR = 0xFFFF6060.toInt()
    }
}

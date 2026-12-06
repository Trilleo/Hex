package net.trilleo.blockhighlight.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ContainerObjectSelectionList
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarratableEntry
import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockHighlightConfig
import net.trilleo.blockhighlight.BlockHighlightRenderer
import net.trilleo.blockhighlight.BlockScanner
import net.trilleo.blockhighlight.model.BlockRule
import java.util.*

/**
 * The scrolling list of block rules in [BlockRulesScreen], built the way
 * [net.trilleo.highlight.gui.HighlightList] is. Each row shows its colour and how many matching blocks are in
 * range right now, which is how a player checks a rule works without walking the island looking for one.
 */
class BlockRuleList(
    minecraft: Minecraft,
    width: Int,
    height: Int,
    top: Int,
    private val screen: BlockRulesScreen,
) : ContainerObjectSelectionList<BlockRuleList.Row>(minecraft, width, height, top, ROW_HEIGHT) {

    override fun getRowWidth(): Int = width - 24

    override fun scrollBarX(): Int = x + width - 8

    fun show(rules: List<BlockRule>, emptyHint: Component) {
        val scroll = scrollAmount()
        clearEntries()
        if (rules.isEmpty()) addEntry(HintRow(emptyHint)) else rules.forEach { addEntry(RuleRow(it, screen)) }
        setScrollAmount(scroll)
    }

    fun scrollToBottom() {
        setScrollAmount(maxScrollAmount().toDouble())
    }

    abstract class Row : ContainerObjectSelectionList.Entry<Row>() {
        protected abstract val widgets: List<AbstractWidget>

        override fun children(): List<AbstractWidget> = widgets

        override fun narratables(): List<NarratableEntry> = widgets

        protected fun place(widget: AbstractWidget, x: Int, width: Int) {
            widget.x = x
            widget.y = contentYMiddle - WIDGET_HEIGHT / 2
            widget.width = width
        }

        protected fun draw(widget: AbstractWidget, extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) =
            widget.extractRenderState(extractor, mouseX, mouseY, delta)
    }

    private class RuleRow(private val rule: BlockRule, private val screen: BlockRulesScreen) : Row() {

        private val toggleButton: Button = Button.builder(toggleLabel(rule.enabled)) {
            rule.enabled = !rule.enabled
            BlockHighlightConfig.save()
        }.bounds(0, 0, TOGGLE_WIDTH, WIDGET_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.toggle.tooltip")))
            .build()

        private val editButton: Button = Button.builder(Component.translatable("hex.block_highlights.edit")) {
            Minecraft.getInstance().gui.setScreen(BlockRuleEditScreen(screen, rule))
        }.bounds(0, 0, EDIT_WIDTH, WIDGET_HEIGHT).build()

        private val deleteButton: Button = Button.builder(Component.literal("✕")) {
            BlockHighlightConfig.settings.rules.remove(rule)
            BlockHighlightConfig.save()
            screen.refreshRows()
        }.bounds(0, 0, DELETE_WIDTH, WIDGET_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.delete.tooltip")))
            .build()

        override val widgets: List<AbstractWidget> = listOf(toggleButton, editButton, deleteButton)

        override fun extractContent(
            extractor: GuiGraphicsExtractor,
            mouseX: Int,
            mouseY: Int,
            hovered: Boolean,
            delta: Float,
        ) {
            val font = Minecraft.getInstance().font
            toggleButton.message = toggleLabel(rule.enabled)

            var x = contentX
            place(toggleButton, x, TOGGLE_WIDTH)
            draw(toggleButton, extractor, mouseX, mouseY, delta)
            x += TOGGLE_WIDTH + GAP

            // The rule's colour as a small swatch, re-read every frame so a chroma rule visibly flows here too.
            val swatchY = contentYMiddle - SWATCH / 2
            extractor.fill(x, swatchY, x + SWATCH, swatchY + SWATCH, 0xFF000000.toInt())
            extractor.fill(x + 1, swatchY + 1, x + SWATCH - 1, swatchY + SWATCH - 1,
                BlockHighlightRenderer.colorOf(rule) or 0xFF000000.toInt())
            x += SWATCH + GAP

            val textRight = contentRight - DELETE_WIDTH - GAP - EDIT_WIDTH - GAP - COUNT_WIDTH - GAP
            val available = (textRight - x).coerceAtLeast(40)
            val nameColor = if (rule.enabled) NAME_COLOR else DISABLED_COLOR
            extractor.text(font, truncate(rule.name, available), x, contentYMiddle - font.lineHeight - 1, nameColor)
            extractor.text(font, truncate(rule.summary(), available), x, contentYMiddle + 1, SUB_COLOR)

            val count = BlockScanner.countFor(rule)
            if (count > 0) {
                val text = String.format(Locale.ROOT, "×%d", count)
                extractor.text(font, text, textRight + GAP, contentYMiddle - font.lineHeight / 2, COUNT_COLOR)
            }

            place(editButton, contentRight - DELETE_WIDTH - GAP - EDIT_WIDTH, EDIT_WIDTH)
            draw(editButton, extractor, mouseX, mouseY, delta)
            place(deleteButton, contentRight - DELETE_WIDTH, DELETE_WIDTH)
            draw(deleteButton, extractor, mouseX, mouseY, delta)
        }

        private fun truncate(text: String, available: Int): String {
            val font = Minecraft.getInstance().font
            if (font.width(text) <= available) return text
            return font.plainSubstrByWidth(text, available - font.width("…")) + "…"
        }

        private companion object {
            fun toggleLabel(enabled: Boolean): Component = Component.literal(if (enabled) "✔" else "✖")
        }
    }

    private class HintRow(private val text: Component) : Row() {
        override val widgets: List<AbstractWidget> = emptyList()

        override fun extractContent(
            extractor: GuiGraphicsExtractor,
            mouseX: Int,
            mouseY: Int,
            hovered: Boolean,
            delta: Float,
        ) {
            val font = Minecraft.getInstance().font
            val x = contentX + (contentWidth - font.width(text)) / 2
            extractor.text(font, text, x, contentYMiddle - font.lineHeight / 2, HINT_COLOR)
        }
    }

    companion object {
        const val ROW_HEIGHT = 26
        private const val WIDGET_HEIGHT = 20
        private const val TOGGLE_WIDTH = 22
        private const val EDIT_WIDTH = 44
        private const val DELETE_WIDTH = 22
        private const val COUNT_WIDTH = 34
        private const val SWATCH = 10
        private const val GAP = 6

        private const val NAME_COLOR = 0xFFFFFFFF.toInt()
        private const val DISABLED_COLOR = 0xFF808080.toInt()
        private const val SUB_COLOR = 0xFF909090.toInt()
        private const val COUNT_COLOR = 0xFF80E080.toInt()
        private const val HINT_COLOR = 0xFFA0A0A0.toInt()
    }
}

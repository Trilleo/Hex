package net.trilleo.ring.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ContainerObjectSelectionList
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarratableEntry
import net.minecraft.network.chat.Component
import net.trilleo.ring.RingConfig
import net.trilleo.ring.RingFeature
import net.trilleo.ring.RingState
import net.trilleo.ring.model.CommandRing

/** The scrolling list of command rings in [RingsScreen], built like the block protection list. */
class RingList(
    minecraft: Minecraft,
    width: Int,
    height: Int,
    top: Int,
    private val screen: RingsScreen,
) : ContainerObjectSelectionList<RingList.Row>(minecraft, width, height, top, ROW_HEIGHT) {

    override fun getRowWidth(): Int = width - 24

    override fun scrollBarX(): Int = x + width - 8

    fun show(rings: List<CommandRing>, emptyHint: Component) {
        val scroll = scrollAmount()
        clearEntries()
        if (rings.isEmpty()) addEntry(HintRow(emptyHint)) else rings.forEach { addEntry(RingRow(it, screen)) }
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

    private class RingRow(private val ring: CommandRing, private val screen: RingsScreen) : Row() {

        private val toggleButton: Button = Button.builder(toggleLabel(ring.enabled)) {
            ring.enabled = !ring.enabled
            RingConfig.save()
        }.bounds(0, 0, TOGGLE_WIDTH, WIDGET_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hex.ring.toggle.tooltip")))
            .build()

        private val editButton: Button = Button.builder(Component.translatable("hex.ring.edit")) {
            Minecraft.getInstance().gui.setScreen(RingEditScreen(screen, ring))
        }.bounds(0, 0, EDIT_WIDTH, WIDGET_HEIGHT).build()

        private val deleteButton: Button = Button.builder(Component.literal("✕")) {
            RingState.close(Minecraft.getInstance())
            RingConfig.settings.rings.remove(ring)
            RingConfig.save()
            screen.refreshRows()
        }.bounds(0, 0, DELETE_WIDTH, WIDGET_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hex.ring.delete.tooltip")))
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
            toggleButton.message = toggleLabel(ring.enabled)

            var x = contentX
            place(toggleButton, x, TOGGLE_WIDTH)
            draw(toggleButton, extractor, mouseX, mouseY, delta)
            x += TOGGLE_WIDTH + GAP

            val textRight = contentRight - DELETE_WIDTH - GAP - EDIT_WIDTH - GAP
            val available = (textRight - x).coerceAtLeast(40)
            val nameColor = if (ring.enabled) NAME_COLOR else DISABLED_COLOR
            val summary = Component.translatable("hex.ring.summary", RingFeature.keyLabel(ring), ring.slices.size).string
            extractor.text(font, truncate(ring.name, available), x, contentYMiddle - font.lineHeight - 1, nameColor)
            extractor.text(font, truncate(summary, available), x, contentYMiddle + 1, SUB_COLOR)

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
        private const val GAP = 6

        private const val NAME_COLOR = 0xFFFFFFFF.toInt()
        private const val DISABLED_COLOR = 0xFF808080.toInt()
        private const val SUB_COLOR = 0xFF909090.toInt()
        private const val HINT_COLOR = 0xFFA0A0A0.toInt()
    }
}

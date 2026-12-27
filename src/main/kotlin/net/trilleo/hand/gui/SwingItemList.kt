package net.trilleo.hand.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.*
import net.minecraft.client.gui.narration.NarratableEntry
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.trilleo.hand.SwingItemsConfig
import net.trilleo.picker.gui.ItemIcons
import net.trilleo.skyblock.item.ItemValue

/**
 * The scrolling list of items in [SwingItemsScreen].
 *
 * Built on [ContainerObjectSelectionList] the same way [net.trilleo.config.gui.ConfigEntryList] is, rather
 * than on the older paged layout in [net.trilleo.keybind.gui.KeybindScreen]: the list widget supplies real
 * scrolling, the scrollbar, keyboard navigation and mouse routing, and its `extractContent` hook is what this
 * Minecraft build offers in place of a `render(GuiGraphics)` override.
 *
 * Rows only show and remove. What is in the list is chosen on [net.trilleo.picker.gui.ItemPickerScreen].
 */
class SwingItemList(
    minecraft: Minecraft,
    width: Int,
    height: Int,
    top: Int,
    private val screen: SwingItemsScreen,
) : ContainerObjectSelectionList<SwingItemList.Row>(minecraft, width, height, top, ROW_HEIGHT) {

    override fun getRowWidth(): Int = width - 24

    override fun scrollBarX(): Int = x + width - 8

    /** Replaces the visible rows from the live config, or shows the empty-list hint. */
    fun show(items: List<String>) {
        val scroll = scrollAmount()
        clearEntries()
        if (items.isEmpty()) {
            addEntry(HintRow(Component.translatable("hex.swing_items.empty")))
        } else {
            items.forEach { addEntry(ItemRow(it, screen)) }
        }
        // Preserve the scroll position: this is called after every add and delete, and snapping to the top
        // each time would throw away the player's place in a long list.
        setScrollAmount(scroll)
    }

    // ---- rows ----------------------------------------------------------------------------------------

    abstract class Row : ContainerObjectSelectionList.Entry<Row>() {
        protected abstract val widgets: List<AbstractWidget>

        override fun children(): List<AbstractWidget> = widgets

        override fun narratables(): List<NarratableEntry> = widgets

        protected fun widgetY(): Int = contentYMiddle - WIDGET_HEIGHT / 2

        protected fun place(widget: AbstractWidget, x: Int, width: Int) {
            widget.x = x
            widget.y = widgetY()
            widget.width = width
        }

        protected fun draw(
            widget: AbstractWidget,
            extractor: GuiGraphicsExtractor,
            mouseX: Int,
            mouseY: Int,
            delta: Float,
        ) = widget.extractRenderState(extractor, mouseX, mouseY, delta)
    }

    /** One item: what it looks like, what it is called, whether it is one copy or every copy, and a delete button. */
    private class ItemRow(private val value: String, private val screen: SwingItemsScreen) : Row() {

        private val icon: ItemStack = ItemIcons.of(value)
        private val name: Component = ItemValue.name(value)
        private val meaning: Component =
            if (ItemValue.isUuid(value)) Component.translatable("hex.swing_items.one_copy") else Component.translatable("hex.swing_items.every_copy", value)

        private val deleteButton: Button = Button.builder(Component.literal("✕")) {
            SwingItemsConfig.settings.items.remove(value)
            SwingItemsConfig.save()
            screen.refreshRows()
        }.bounds(0, 0, DELETE_WIDTH, WIDGET_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hex.swing_items.delete.tooltip")))
            .build()

        override val widgets: List<AbstractWidget> = listOf(deleteButton)

        override fun extractContent(
            extractor: GuiGraphicsExtractor,
            mouseX: Int,
            mouseY: Int,
            hovered: Boolean,
            delta: Float,
        ) {
            val font = Minecraft.getInstance().font
            if (!icon.isEmpty) extractor.item(icon, contentX, contentYMiddle - ICON / 2)
            val x = contentX + ICON + GAP
            extractor.text(font, name, x, contentYMiddle - font.lineHeight - 1, NAME_COLOR)
            extractor.text(font, meaning, x, contentYMiddle + 1, HINT_COLOR)

            place(deleteButton, contentRight - DELETE_WIDTH, DELETE_WIDTH)
            draw(deleteButton, extractor, mouseX, mouseY, delta)
        }
    }

    /** Shown in place of rows when the list is empty, so the screen explains itself rather than sitting bare. */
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
        const val ROW_HEIGHT = 24
        private const val WIDGET_HEIGHT = 20
        private const val DELETE_WIDTH = 22
        private const val ICON = 16
        private const val GAP = 6

        private const val NAME_COLOR = 0xFFFFFFFF.toInt()
        private const val HINT_COLOR = 0xFFA0A0A0.toInt()
    }
}

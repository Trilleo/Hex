package net.trilleo.finder.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ContainerObjectSelectionList
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarratableEntry
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.trilleo.finder.Carried
import net.trilleo.finder.PlaceNames
import net.trilleo.finder.SackWithdrawal
import net.trilleo.finder.StackReader
import net.trilleo.finder.model.Found
import net.trilleo.finder.model.PlaceKind

/** The results of [ItemFinderScreen]: what it is, where it is, how many, and a button that goes there. */
class ItemFinderList(minecraft: Minecraft, width: Int, height: Int, top: Int, private val screen: ItemFinderScreen) :
    ContainerObjectSelectionList<ItemFinderList.Row>(minecraft, width, height, top, ROW_HEIGHT) {

    private var results: List<Found> = emptyList()

    /** Item stacks by how they were saved, since turning one back into a stack is too slow for every keystroke. */
    private val stacks = HashMap<String, ItemStack>()

    override fun getRowWidth(): Int = width - 24

    override fun scrollBarX(): Int = x + width - 8

    fun show(found: List<Found>, emptyHint: Component) {
        val same = found.size == results.size && found.zip(results).all { (a, b) -> a.place.key == b.place.key && a.face.sameAs == b.face.sameAs }
        val scroll = scrollAmount()
        results = found
        clearEntries()
        if (found.isEmpty()) emptyHint.string.split('\n').forEach { addEntry(TextRow(Component.literal(it))) }
        found.take(MOST_ROWS).forEach { addEntry(ItemRow(it, stackOf(it), screen)) }
        if (found.size > MOST_ROWS) addEntry(TextRow(Component.translatable("hex.find.more", found.size - MOST_ROWS)))
        // The same list with new amounts stays where it was, and a new search starts at the top.
        setScrollAmount(if (same) scroll else 0.0)
    }

    private fun stackOf(found: Found): ItemStack =
        stacks.getOrPut(found.face.look) { StackReader.stack(Minecraft.getInstance(), found.face) }

    fun first(): Found? = results.firstOrNull()

    fun summary(): Component =
        Component.translatable("hex.find.summary", results.size, results.distinctBy { it.place.key }.size)

    fun rightClick(x: Double, y: Double): Boolean = isMouseOver(x, y) && getEntryAtPosition(x, y)?.rightClick(x, y) == true

    abstract class Row : ContainerObjectSelectionList.Entry<Row>() {
        protected abstract val widgets: List<AbstractWidget>

        override fun children(): List<AbstractWidget> = widgets

        override fun narratables(): List<NarratableEntry> = widgets

        open fun rightClick(x: Double, y: Double): Boolean = false
    }

    private class ItemRow(private val found: Found, private val stack: ItemStack, private val screen: ItemFinderScreen) : Row() {
        private val kind = found.place.key.kind
        private val sackId = SackWithdrawal.idOf(found)

        private val go: Button = Button.builder(Component.translatable(if (kind.onIsland) "hex.find.show" else "hex.find.open")) { screen.go(found) }
            .bounds(0, 0, GO_WIDTH, WIDGET_HEIGHT).tooltip(Tooltip.create(goTooltip())).build()

        private val take: Button? = sackId?.let { id ->
            Button.builder(Component.translatable("hex.find.take")) { SackWithdrawal.take(found, amount(id)) }
                .bounds(0, 0, TAKE_WIDTH, WIDGET_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.find.take.tooltip", Carried.stackSize(stack)))).build()
        }

        private val name: Button? = if (kind != PlaceKind.CHEST) null else
            Button.builder(Component.literal("✎")) { screen.rename(found) }
                .bounds(0, 0, NAME_WIDTH, WIDGET_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.find.name.tooltip"))).build()

        /** From the right edge inwards. */
        override val widgets: List<AbstractWidget> = listOfNotNull(go, take, name)

        /** Its name in Hypixel's own colours where those were kept. */
        private val title: Component = Component.empty().append(
            if (found.face.lore.isEmpty()) Component.literal(found.face.name)
            else stack.get(DataComponents.CUSTOM_NAME) ?: Component.literal(found.face.name),
        ).apply { if (found.face.detail.isNotEmpty()) append(" (${found.face.detail})") }

        private val where: Component = when {
            kind == PlaceKind.INVENTORY -> PlaceNames.of(found.place)
            found.place.unsure -> Component.translatable("hex.find.row.unsure", PlaceNames.of(found.place))
            else -> Component.translatable("hex.find.row", PlaceNames.of(found.place), age())
        }

        private fun age(): Component = PlaceNames.age(System.currentTimeMillis() - found.place.knownAt)

        private fun goTooltip(): Component = when {
            kind.onIsland -> Component.translatable("hex.find.show.tooltip", PlaceNames.of(found.place))
            kind == PlaceKind.INVENTORY -> Component.translatable("hex.find.open.inventory.tooltip")
            found.place.unsure -> Component.translatable("hex.find.open.unsure.tooltip", PlaceNames.of(found.place))
            else -> Component.translatable("hex.find.open.tooltip", PlaceNames.of(found.place))
        }

        /** A stack, or with Shift as many as fit, and never more than there are unless that is not certain. */
        private fun amount(id: String): Int {
            val client = Minecraft.getInstance()
            val wanted = if (client.hasShiftDown()) Carried.room(client, stack, id) else Carried.stackSize(stack)
            return if (found.place.unsure) wanted else minOf(wanted.toLong(), found.count).toInt()
        }

        override fun rightClick(x: Double, y: Double): Boolean {
            if (take?.isMouseOver(x, y) != true) return false
            screen.chooseAmount(found)
            return true
        }

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            var right = contentRight
            for (widget in widgets) {
                right -= widget.width
                widget.x = right
                widget.y = contentYMiddle - WIDGET_HEIGHT / 2
                widget.extractRenderState(extractor, mouseX, mouseY, delta)
                right -= GAP
            }

            val top = contentYMiddle - font.lineHeight - 1
            val bottom = contentYMiddle + 1
            extractor.item(stack, contentX, contentYMiddle - ICON / 2)

            val unsure = found.place.unsure
            val count = if (found.count == 1L && found.places == 1 && !unsure) "" else (if (unsure) "~" else "×") + PlaceNames.number(found.count)
            val total = if (found.places == 1) null else Component.translatable("hex.find.row.total", PlaceNames.number(found.total))
            val countWidth = maxOf(font.width(count), total?.let(font::width) ?: 0)
            extractor.text(font, count, right - font.width(count), top, if (unsure) UNSURE_COLOR else COUNT_COLOR)
            total?.let { extractor.text(font, it, right - font.width(it), bottom, SUB_COLOR) }

            val x = contentX + ICON + GAP
            val room = (right - countWidth - GAP - x).coerceAtLeast(MIN_TEXT)
            font.split(title, room).firstOrNull()?.let { extractor.text(font, it, x, top, NAME_COLOR) }
            font.split(where, room).firstOrNull()?.let {
                extractor.text(font, it, x, bottom, if (unsure) UNSURE_COLOR else SUB_COLOR)
            }

            // A sack's items are only known by name, which the row says already.
            val overText = mouseX in contentX until x + room && mouseY in contentY until contentBottom
            if (hovered && overText && found.face.lore.isNotEmpty()) extractor.setTooltipForNextFrame(font, stack, mouseX, mouseY)
        }
    }

    private class TextRow(private val text: Component) : Row() {
        override val widgets: List<AbstractWidget> = emptyList()

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            extractor.centeredText(font, text, contentX + contentWidth / 2, contentYMiddle - font.lineHeight / 2, SUB_COLOR)
        }
    }

    private companion object {
        const val ROW_HEIGHT = 26

        /** More than anyone scrolls through, and few enough to rebuild on every keystroke. */
        const val MOST_ROWS = 300
        const val WIDGET_HEIGHT = 20
        const val GO_WIDTH = 44
        const val TAKE_WIDTH = 40
        const val NAME_WIDTH = 20
        const val ICON = 16
        const val GAP = 4
        const val MIN_TEXT = 40

        const val NAME_COLOR = 0xFFFFFFFF.toInt()
        const val SUB_COLOR = 0xFF909090.toInt()
        const val UNSURE_COLOR = 0xFFE0B050.toInt()
        const val COUNT_COLOR = 0xFF80E080.toInt()
    }
}

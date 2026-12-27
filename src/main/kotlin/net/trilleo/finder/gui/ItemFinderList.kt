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
import net.trilleo.picker.gui.Icons
import net.trilleo.repo.LiveItem
import net.trilleo.repo.LiveItemStacks

/**
 * The results of [ItemFinderScreen]: what it is, where it is, how many, and a button that goes there. Below them, the items
 * that are nowhere, with a button for how to get them.
 */
class ItemFinderList(minecraft: Minecraft, width: Int, height: Int, top: Int, private val screen: ItemFinderScreen) :
    ContainerObjectSelectionList<ItemFinderList.Row>(minecraft, width, height, top, ROW_HEIGHT) {

    private var results: List<Found> = emptyList()
    private var others: List<LiveItem> = emptyList()
    private val moreOthers: Boolean get() = others.size >= ItemFinderScreen.MOST_OTHERS

    /** By how they were saved, or by item for those the player has none of. */
    private val icons = Icons()

    override fun getRowWidth(): Int = width - 24

    override fun scrollBarX(): Int = x + width - 8

    fun show(found: List<Found>, notOwned: List<LiveItem>, emptyHint: Component) {
        val same = notOwned == others && found.size == results.size && found.zip(results).all { (a, b) -> a.place.key == b.place.key && a.face.sameAs == b.face.sameAs }
        val scroll = scrollAmount()
        results = found
        others = notOwned
        clearEntries()
        if (found.isEmpty() && notOwned.isEmpty()) emptyHint.string.split('\n').forEach { addEntry(TextRow(Component.literal(it))) }
        found.take(MOST_ROWS).forEach { addEntry(ItemRow(it, icons, screen)) }
        if (found.size > MOST_ROWS) addEntry(TextRow(Component.translatable("hex.find.more", found.size - MOST_ROWS)))
        if (found.isNotEmpty() && notOwned.isNotEmpty()) addEntry(TextRow(Component.translatable("hex.find.not_owned")))
        notOwned.forEach { item -> addEntry(OtherRow(item, icons, screen)) }
        if (moreOthers) addEntry(TextRow(Component.translatable("hex.find.not_owned.more")))
        // The same list with new amounts stays where it was, and a new search starts at the top.
        setScrollAmount(if (same) scroll else 0.0)
    }

    override fun extractWidgetRenderState(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        icons.beginFrame()
        super.extractWidgetRenderState(extractor, mouseX, mouseY, delta)
    }

    /** Goes to the first result, or shows how to get it when it is not to be had yet. */
    fun enter() {
        results.firstOrNull()?.let { return screen.go(it) }
        others.firstOrNull()?.let(screen::lookUp)
    }

    fun summary(): Component =
        if (results.isEmpty() && others.isNotEmpty()) Component.translatable("hex.find.summary.not_owned", if (moreOthers) "${others.size}+" else others.size)
        else Component.translatable("hex.find.summary", results.size, results.distinctBy { it.place.key }.size)

    fun rightClick(x: Double, y: Double): Boolean = isMouseOver(x, y) && getEntryAtPosition(x, y)?.rightClick(x, y) == true

    /**
     * There are hundreds of these after every letter that is typed, and a dozen are ever looked at. So a row makes its
     * buttons, tooltips and names when it is first drawn and not before.
     */
    abstract class Row : ContainerObjectSelectionList.Entry<Row>() {
        protected abstract val widgets: List<AbstractWidget>

        override fun children(): List<AbstractWidget> = widgets

        override fun narratables(): List<NarratableEntry> = widgets

        open fun rightClick(x: Double, y: Double): Boolean = false
    }

    private class ItemRow(private val found: Found, private val icons: Icons, private val screen: ItemFinderScreen) : Row() {
        private val kind = found.place.key.kind

        private fun makeStack(): ItemStack = StackReader.stack(Minecraft.getInstance(), found.face)
        private fun stackNow(): ItemStack = icons.now(found.face.look, ::makeStack)

        private val go: Button by lazy { goButton() }
        private val take: Button? by lazy { SackWithdrawal.idOf(found)?.let(::takeButton) }
        private val name: Button? by lazy { if (kind == PlaceKind.CHEST) nameButton() else null }
        private val craft: Button? by lazy { found.type?.takeIf(screen::hasRecipe)?.let(::craftButton) }

        /** From the right edge inwards. */
        override val widgets: List<AbstractWidget> by lazy { listOfNotNull(go, craft, take, name) }

        private fun goButton(): Button = Button.builder(Component.translatable(if (kind.onIsland) "hex.find.show" else "hex.find.open")) { screen.go(found) }
            .bounds(0, 0, GO_WIDTH, WIDGET_HEIGHT).tooltip(Tooltip.create(goTooltip())).build()

        private fun takeButton(id: String): Button =
            Button.builder(Component.translatable("hex.find.take")) { SackWithdrawal.take(found, amount(id)) }
                .bounds(0, 0, TAKE_WIDTH, WIDGET_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.find.take.tooltip", Carried.stackSize(stackNow())))).build()

        private fun nameButton(): Button =
            Button.builder(Component.literal("✎")) { screen.rename(found) }
                .bounds(0, 0, NAME_WIDTH, WIDGET_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.find.name.tooltip"))).build()

        private fun craftButton(type: String): Button =
            Button.builder(Component.literal("⚒")) { screen.craft(type) }
                .bounds(0, 0, NAME_WIDTH, WIDGET_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.find.recipe.tooltip"))).build()

        /** Its name in Hypixel's own colours where those were kept, and in plain ones until the stack is there. */
        private var title: Component = titled(Component.literal(found.face.name))
        private var titleOf: ItemStack? = null

        private fun titled(name: Component): Component =
            Component.empty().append(name).apply { if (found.face.detail.isNotEmpty()) append(" (${found.face.detail})") }

        private val where: Component by lazy {
            when {
                kind == PlaceKind.INVENTORY -> PlaceNames.of(found.place)
                found.place.unsure -> Component.translatable("hex.find.row.unsure", PlaceNames.of(found.place))
                else -> Component.translatable("hex.find.row", PlaceNames.of(found.place), age())
            }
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
            val wanted = if (client.hasShiftDown()) Carried.room(client, stackNow(), id) else Carried.stackSize(stackNow())
            return if (found.place.unsure) wanted else minOf(wanted.toLong(), found.count).toInt()
        }

        override fun rightClick(x: Double, y: Double): Boolean {
            if (take?.isMouseOver(x, y) != true) return false
            screen.chooseAmount(found)
            return true
        }

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            val stack = icons.get(found.face.look, ::makeStack)
            if (stack != null && titleOf !== stack && found.face.lore.isNotEmpty()) {
                stack.get(DataComponents.CUSTOM_NAME)?.let { title = titled(it) }
                titleOf = stack
            }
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
            stack?.let { extractor.item(it, contentX, contentYMiddle - ICON / 2) }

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
            if (hovered && overText && stack != null && found.face.lore.isNotEmpty()) extractor.setTooltipForNextFrame(font, stack, mouseX, mouseY)
        }
    }

    /** An item the player has none of. */
    private class OtherRow(private val item: LiveItem, private val icons: Icons, private val screen: ItemFinderScreen) : Row() {
        private val button: Button? by lazy { makeButton() }

        /** Without a recipe the wiki is the best there is. */
        private fun makeButton(): Button? = when {
            screen.hasRecipe(item.id) -> Button.builder(Component.translatable("hex.find.recipe")) { screen.lookUp(item) }
                .tooltip(Tooltip.create(Component.translatable("hex.find.recipe.tooltip")))

            item.wiki != null -> Button.builder(Component.translatable("hex.find.wiki")) { screen.lookUp(item) }
                .tooltip(Tooltip.create(Component.literal(item.wiki)))

            else -> null
        }?.bounds(0, 0, GO_WIDTH, WIDGET_HEIGHT)?.build()

        override val widgets: List<AbstractWidget> by lazy { listOfNotNull(button) }

        private val name: Component by lazy { LiveItemStacks.name(item) }
        private val under: Component by lazy {
            when {
                screen.hasRecipe(item.id) -> Component.literal(item.kind)
                item.kind.isEmpty() -> Component.translatable("hex.find.no_recipe")
                else -> Component.translatable("hex.find.row", item.kind, Component.translatable("hex.find.no_recipe"))
            }
        }

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            button?.let {
                it.x = contentRight - it.width
                it.y = contentYMiddle - WIDGET_HEIGHT / 2
                it.extractRenderState(extractor, mouseX, mouseY, delta)
            }
            val stack = icons.get(item) { LiveItemStacks.of(item) }
            stack?.let { extractor.item(it, contentX, contentYMiddle - ICON / 2) }

            val x = contentX + ICON + GAP
            val room = ((button?.x ?: contentRight) - GAP - x).coerceAtLeast(MIN_TEXT)
            font.split(name, room).firstOrNull()?.let { extractor.text(font, it, x, contentYMiddle - font.lineHeight - 1, NAME_COLOR) }
            font.split(under, room).firstOrNull()?.let { extractor.text(font, it, x, contentYMiddle + 1, SUB_COLOR) }
            val overText = mouseX in contentX until x + room && mouseY in contentY until contentBottom
            if (hovered && overText && stack != null) extractor.setTooltipForNextFrame(font, stack, mouseX, mouseY)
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

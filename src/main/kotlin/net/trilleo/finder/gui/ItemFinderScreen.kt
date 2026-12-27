package net.trilleo.finder.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.trilleo.config.HexConfigScreens
import net.trilleo.finder.FinderConfig
import net.trilleo.finder.FinderFeature
import net.trilleo.finder.Guide
import net.trilleo.finder.ItemStore
import net.trilleo.finder.PlaceNames
import net.trilleo.finder.SackWithdrawal
import net.trilleo.finder.model.FinderIndex
import net.trilleo.finder.model.Found
import net.trilleo.finder.model.ItemLedger
import net.trilleo.finder.model.PlaceGroup
import net.trilleo.repo.LiveItem
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import java.net.URI

/**
 * The search over everything the player owns, and below that over every other item there is, laid out like the notebook:
 * search box on top, filters on the left, the results in the middle.
 *
 * Made for typing a name and pressing Enter, which goes to the first result.
 */
class ItemFinderScreen(private val parent: Screen?, private var query: String) : Screen(Component.translatable("hex.find.title")) {

    /** What the buttons on the left narrow it down to. Exactly one of the two is set, or neither for everything. */
    private data class Filter(val group: PlaceGroup? = null, val notOwned: Boolean = false)

    private var filter = Filter()
    private var data: SkyblockData = SkyblockRepo.data
    private lateinit var index: FinderIndex
    private lateinit var list: ItemFinderList
    private lateinit var search: EditBox
    private val filters = ArrayList<Pair<Button, Filter>>()

    // What the index was built from, to notice when it is out of date.
    private var ledger: ItemLedger? = null
    private var revision = -1
    private var inventoryChanges = -1

    /** Whether something was typed since the results were last worked out. */
    private var stale = false
    private var untilRecheck = 0

    override fun init() {
        filters.clear()
        list = ItemFinderList(minecraft, width - SIDEBAR_WIDTH, height - HEADER_HEIGHT - FOOTER_HEIGHT, HEADER_HEIGHT, this)
        list.setX(SIDEBAR_WIDTH)
        addWidget(list)

        val searchWidth = minOf(SEARCH_WIDTH, width / 2)
        search = EditBox(font, width - searchWidth - MARGIN, MARGIN + 1, searchWidth, 18, SEARCH_LABEL).apply {
            setHint(SEARCH_LABEL)
            setMaxLength(100)
            value = query
            setResponder { text ->
                query = text
                stale = true
            }
        }
        addRenderableWidget(search)
        setInitialFocus(search)

        reindex()
        var y = HEADER_HEIGHT + MARGIN
        val values = listOf(Filter(), Filter(notOwned = true)) + index.groups.map { Filter(it) }
        for (value in values) {
            if (y + TAB_HEIGHT > height - FOOTER_HEIGHT) break
            val label = when {
                value.notOwned -> Component.translatable("hex.find.group.not_owned")
                else -> value.group?.let(PlaceNames::group) ?: Component.translatable("hex.find.group.all")
            }
            val button = Button.builder(label) {
                filter = value
                refreshRows()
            }.bounds(MARGIN, y, SIDEBAR_WIDTH - MARGIN * 2, TAB_HEIGHT).build()
            filters += button to value
            addRenderableWidget(button)
            y += TAB_HEIGHT + TAB_GAP
        }
        if (filter !in values) filter = Filter()

        val footerY = height - FOOTER_HEIGHT + (FOOTER_HEIGHT - BUTTON_HEIGHT) / 2
        addRenderableWidget(
            Button.builder(Component.translatable("gui.done")) { onClose() }
                .bounds(width - MARGIN - BUTTON_WIDTH, footerY, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )
        addRenderableWidget(
            Button.builder(Component.translatable("hex.find.settings")) {
                minecraft.gui.setScreen(HexConfigScreens.create(this, "item_finder"))
            }
                .bounds(width - MARGIN * 2 - BUTTON_WIDTH * 2, footerY, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )
        refreshRows()
    }

    private fun reindex() {
        data = SkyblockRepo.data
        ledger = ItemStore.ledger
        revision = ItemStore.ledger.revision
        inventoryChanges = minecraft.player?.inventory?.timesChanged ?: -1
        index = FinderFeature.index(minecraft)
    }

    /**
     * Searches once per frame at most. A pasted name, or a held backspace, is many changes to the text of which only the
     * last is ever seen.
     */
    private fun settle() {
        if (stale) refreshRows()
    }

    private fun refreshRows() {
        stale = false
        filters.forEach { (button, value) -> button.active = value != filter }
        val owned = if (filter.notOwned) emptyList() else index.search(query, filter.group)
        list.show(owned, if (filter.group == null) others() else emptyList(), emptyHint())
    }

    /** The items [query] finds that the player has none of. */
    private fun others(): List<LiveItem> =
        data.items.search(query, MOST_OTHERS) { it.id !in index.byType }

    private fun emptyHint(): Component = when {
        filter.notOwned && data.items.size == 0 -> Component.translatable("hex.craft.empty.no_data")
        filter.notOwned && query.isBlank() -> Component.translatable("hex.find.empty.type")
        filter.notOwned -> Component.translatable("hex.find.empty.no_match", query)
        !FinderConfig.settings.enabled -> Component.translatable("hex.find.empty.off")
        !index.isEmpty -> Component.translatable("hex.find.empty.no_match", query)
        !ItemStore.ready -> Component.translatable("hex.find.empty.no_profile")
        else -> Component.translatable("hex.find.empty.nothing")
    }

    override fun tick() {
        super.tick()
        // Taking something out of a sack changes both without the screen being left. So does farming with it open, many
        // times a second, which is more often than anyone reads the numbers.
        if (--untilRecheck > 0) return
        untilRecheck = RECHECK_TICKS
        val changes = minecraft.player?.inventory?.timesChanged ?: -1
        if (data === SkyblockRepo.data && ledger === ItemStore.ledger && revision == ItemStore.ledger.revision && changes == inventoryChanges) return
        val groups = index.groups
        reindex()
        if (index.groups == groups) refreshRows() else rebuildWidgets()
    }

    // ---- what a row does -------------------------------------------------------------------------------

    fun go(found: Found) = Guide.start(minecraft, found.place, found.face)

    /** Whether there is anything to say about how to get [type]. */
    fun hasRecipe(type: String?): Boolean = type != null && data.book.of(type).isNotEmpty()

    fun craft(type: String) = minecraft.gui.setScreen(CraftScreen(this, type))

    /** Shows how to get [item], or where that may be written when there is no recipe. */
    fun lookUp(item: LiveItem) {
        if (hasRecipe(item.id)) return craft(item.id)
        item.wiki?.let { ConfirmLinkScreen.confirmLinkNow(this, URI.create(it)) }
    }

    fun rename(found: Found) = minecraft.gui.setScreen(ChestNameScreen(this, found.place))

    fun chooseAmount(found: Found) = minecraft.gui.setScreen(SackTakeScreen(this, found))

    override fun keyPressed(event: KeyEvent): Boolean {
        if (event.isConfirmation && search.isFocused) {
            settle()
            list.enter()
            return true
        }
        return super.keyPressed(event)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubled: Boolean): Boolean {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && list.rightClick(event.x(), event.y())) return true
        return super.mouseClicked(event, doubled)
    }

    // ---- chrome ----------------------------------------------------------------------------------------

    override fun extractBackground(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(extractor, mouseX, mouseY, delta)
        extractor.fill(0, 0, width, HEADER_HEIGHT, PANEL_COLOR)
        extractor.fill(0, HEADER_HEIGHT, SIDEBAR_WIDTH, height - FOOTER_HEIGHT, SIDEBAR_COLOR)
        extractor.fill(0, height - FOOTER_HEIGHT, width, height, PANEL_COLOR)
        extractor.horizontalLine(0, width, HEADER_HEIGHT - 1, DIVIDER_COLOR)
        extractor.horizontalLine(0, width, height - FOOTER_HEIGHT, DIVIDER_COLOR)
        extractor.verticalLine(SIDEBAR_WIDTH - 1, HEADER_HEIGHT, height - FOOTER_HEIGHT, DIVIDER_COLOR)
        extractor.text(font, title, MARGIN, MARGIN + 6, TITLE_COLOR)

        val room = width - MARGIN * 4 - BUTTON_WIDTH * 2
        val status = SackWithdrawal.status ?: list.summary()
        val line = font.split(status, room).firstOrNull() ?: return
        extractor.text(font, line, MARGIN, height - FOOTER_HEIGHT / 2 - font.lineHeight / 2, STATUS_COLOR)
    }

    override fun extractRenderState(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        settle()
        // It clips and scrolls itself, so it is drawn here, beneath the other widgets.
        list.extractWidgetRenderState(extractor, mouseX, mouseY, delta)
        super.extractRenderState(extractor, mouseX, mouseY, delta)
    }

    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun isPauseScreen(): Boolean = false

    companion object {
        /** The items the player doesn't have are a longer list than anyone reads, so typing more is the way to them. */
        const val MOST_OTHERS: Int = 100

        private const val SIDEBAR_WIDTH = 100
        private const val HEADER_HEIGHT = 32
        private const val FOOTER_HEIGHT = 32
        private const val MARGIN = 6
        private const val TAB_HEIGHT = 20
        private const val TAB_GAP = 2
        private const val SEARCH_WIDTH = 220
        private const val BUTTON_WIDTH = 70
        private const val BUTTON_HEIGHT = 20
        private const val RECHECK_TICKS = 5

        private val SEARCH_LABEL: Component = Component.translatable("hex.find.search")

        private const val PANEL_COLOR = 0xC0101010.toInt()
        private const val SIDEBAR_COLOR = 0x80101010.toInt()
        private const val DIVIDER_COLOR = 0xFF404040.toInt()
        private const val TITLE_COLOR = 0xFFFFFFFF.toInt()
        private const val STATUS_COLOR = 0xFFA0A0A0.toInt()
    }
}

package net.trilleo.finder.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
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

/**
 * The search over everything the player owns, laid out like the notebook: search box on top, filters on the left, the
 * results in the middle.
 *
 * Made for typing a name and pressing Enter, which goes to the first result.
 */
class ItemFinderScreen(private val parent: Screen?, private var query: String) : Screen(Component.translatable("hex.find.title")) {

    private var group: PlaceGroup? = null
    private lateinit var index: FinderIndex
    private lateinit var list: ItemFinderList
    private lateinit var search: EditBox
    private val filters = ArrayList<Pair<Button, PlaceGroup?>>()

    // What the index was built from, to notice when it is out of date.
    private var ledger: ItemLedger? = null
    private var revision = -1
    private var inventoryChanges = -1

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
                refreshRows()
            }
        }
        addRenderableWidget(search)
        setInitialFocus(search)

        reindex()
        var y = HEADER_HEIGHT + MARGIN
        for (value in listOf(null) + index.groups) {
            if (y + TAB_HEIGHT > height - FOOTER_HEIGHT) break
            val label = value?.let(PlaceNames::group) ?: Component.translatable("hex.find.group.all")
            val button = Button.builder(label) {
                group = value
                refreshRows()
            }.bounds(MARGIN, y, SIDEBAR_WIDTH - MARGIN * 2, TAB_HEIGHT).build()
            filters += button to value
            addRenderableWidget(button)
            y += TAB_HEIGHT + TAB_GAP
        }
        if (group !in index.groups) group = null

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
        ledger = ItemStore.ledger
        revision = ItemStore.ledger.revision
        inventoryChanges = minecraft.player?.inventory?.timesChanged ?: -1
        index = FinderFeature.index(minecraft)
    }

    private fun refreshRows() {
        filters.forEach { (button, value) -> button.active = value != group }
        list.show(index.search(query, group), emptyHint())
    }

    private fun emptyHint(): Component = when {
        !FinderConfig.settings.enabled -> Component.translatable("hex.find.empty.off")
        !index.isEmpty -> Component.translatable("hex.find.empty.no_match", query)
        !ItemStore.ready -> Component.translatable("hex.find.empty.no_profile")
        else -> Component.translatable("hex.find.empty.nothing")
    }

    override fun tick() {
        super.tick()
        // Taking something out of a sack changes both without the screen being left.
        val changes = minecraft.player?.inventory?.timesChanged ?: -1
        if (ledger === ItemStore.ledger && revision == ItemStore.ledger.revision && changes == inventoryChanges) return
        val groups = index.groups
        reindex()
        if (index.groups == groups) refreshRows() else rebuildWidgets()
    }

    // ---- what a row does -------------------------------------------------------------------------------

    fun go(found: Found) = Guide.start(minecraft, found.place, found.face)

    fun rename(found: Found) = minecraft.gui.setScreen(ChestNameScreen(this, found.place))

    fun chooseAmount(found: Found) = minecraft.gui.setScreen(SackTakeScreen(this, found))

    override fun keyPressed(event: KeyEvent): Boolean {
        if (event.isConfirmation && search.isFocused) {
            list.first()?.let(::go)
            return true
        }
        return super.keyPressed(event)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubled: Boolean): Boolean {
        if (event.button() == RIGHT_BUTTON && list.rightClick(event.x(), event.y())) return true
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
        // It clips and scrolls itself, so it is drawn here, beneath the other widgets.
        list.extractWidgetRenderState(extractor, mouseX, mouseY, delta)
        super.extractRenderState(extractor, mouseX, mouseY, delta)
    }

    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun isPauseScreen(): Boolean = false

    private companion object {
        const val SIDEBAR_WIDTH = 100
        const val HEADER_HEIGHT = 32
        const val FOOTER_HEIGHT = 32
        const val MARGIN = 6
        const val TAB_HEIGHT = 20
        const val TAB_GAP = 2
        const val SEARCH_WIDTH = 220
        const val BUTTON_WIDTH = 70
        const val BUTTON_HEIGHT = 20
        const val RIGHT_BUTTON = 1

        val SEARCH_LABEL: Component = Component.translatable("hex.find.search")

        const val PANEL_COLOR = 0xC0101010.toInt()
        const val SIDEBAR_COLOR = 0x80101010.toInt()
        const val DIVIDER_COLOR = 0xFF404040.toInt()
        const val TITLE_COLOR = 0xFFFFFFFF.toInt()
        const val STATUS_COLOR = 0xFFA0A0A0.toInt()
    }
}

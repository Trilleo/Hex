package net.trilleo.finder.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.item.ItemStack
import net.trilleo.finder.FinderFeature
import net.trilleo.finder.Guide
import net.trilleo.finder.ItemStore
import net.trilleo.finder.PlaceNames
import net.trilleo.finder.SackWithdrawal
import net.trilleo.finder.craft.CraftNames
import net.trilleo.finder.craft.CraftPlan
import net.trilleo.finder.craft.Share
import net.trilleo.finder.craft.Stock
import net.trilleo.finder.model.ItemLedger
import net.trilleo.finder.model.SackText
import net.trilleo.repo.Ingredient
import net.trilleo.repo.LiveItem
import net.trilleo.repo.LiveRecipe
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.Sidebar
import net.trilleo.util.Notify
import java.net.URI

/**
 * How to get one item: the recipe on the left, and on the right everything it takes, how much of it the player has and
 * where.
 *
 * Clicking an ingredient opens the same screen for it, and Escape comes back.
 */
class CraftScreen(private val parent: Screen?, private val type: String, private var amount: Long = 1) :
    Screen(Component.translatable("hex.craft.title")) {

    private val item: LiveItem? get() = data.items[type]
    private var data: SkyblockData = SkyblockRepo.data
    private lateinit var stock: Stock
    lateinit var plan: CraftPlan
        private set

    private lateinit var list: CraftList
    private lateinit var amountBox: EditBox
    private lateinit var viewButton: Button

    /** The parts of the tree that are folded out, by [net.trilleo.finder.craft.CraftNode.path]. */
    private val unfolded = HashSet<String>()

    private val stacks = HashMap<String, ItemStack>()

    // What the plan was made from, to notice when it is out of date.
    private var ledger: ItemLedger? = null
    private var revision = -1
    private var inventoryChanges = -1

    override fun init() {
        last = Last(type, amount)
        restock()
        list = CraftList(minecraft, width - SIDEBAR_WIDTH, height - HEADER_HEIGHT - FOOTER_HEIGHT, HEADER_HEIGHT, this)
        list.setX(SIDEBAR_WIDTH)
        addWidget(list)

        val boxX = width - MARGIN - STEP_WIDTH - GAP - AMOUNT_WIDTH
        amountBox = EditBox(font, boxX, MARGIN + 1, AMOUNT_WIDTH, 18, AMOUNT_LABEL).apply {
            setMaxLength(7)
            value = amount.toString()
            setTooltip(Tooltip.create(AMOUNT_LABEL))
            setResponder { text -> SackText.number(text)?.toLong()?.takeIf { it in 1..MOST }?.let(::change) }
        }
        addRenderableWidget(amountBox)
        addRenderableWidget(Button.builder(Component.literal("−")) { step(-1) }.bounds(boxX - GAP - STEP_WIDTH, MARGIN, STEP_WIDTH, BUTTON_HEIGHT).build())
        addRenderableWidget(Button.builder(Component.literal("+")) { step(1) }.bounds(boxX + AMOUNT_WIDTH + GAP, MARGIN, STEP_WIDTH, BUTTON_HEIGHT).build())

        if (recipes.size > 1) {
            val y = gridY + SLOT + (SLOT - ARROW_HEIGHT) / 2
            addRenderableWidget(Button.builder(Component.literal("<")) { choose(-1) }.bounds(MARGIN, y, ARROW_WIDTH, ARROW_HEIGHT).build())
            addRenderableWidget(
                Button.builder(Component.literal(">")) { choose(1) }
                    .bounds(SIDEBAR_WIDTH - MARGIN - ARROW_WIDTH, y, ARROW_WIDTH, ARROW_HEIGHT).build(),
            )
        }

        val footerY = height - FOOTER_HEIGHT + (FOOTER_HEIGHT - BUTTON_HEIGHT) / 2
        var x = width
        fun footer(label: Component, press: () -> Unit): Button {
            x -= MARGIN + BUTTON_WIDTH
            return addRenderableWidget(Button.builder(label) { press() }.bounds(x, footerY, BUTTON_WIDTH, BUTTON_HEIGHT).build())
        }
        footer(Component.translatable("gui.back")) { onClose() }
        val menu = plan.root.recipe?.menu
        val wiki = item?.wiki
        when {
            menu != null -> footer(Component.translatable("hex.craft.menu")) { openMenu(menu) }
                .setTooltip(Tooltip.create(Component.translatable("hex.craft.menu.tooltip", menu)))

            wiki != null -> footer(Component.translatable("hex.find.wiki")) { ConfirmLinkScreen.confirmLinkNow(this, URI.create(wiki)) }
        }
        viewButton = footer(Component.empty()) {
            totals = !totals
            refresh()
        }
        refresh()
    }

    // ---- the plan --------------------------------------------------------------------------------------

    val recipes: List<LiveRecipe> get() = data.book.of(type)

    private fun restock() {
        data = SkyblockRepo.data
        ledger = ItemStore.ledger
        revision = ItemStore.ledger.revision
        inventoryChanges = minecraft.player?.inventory?.timesChanged ?: -1
        stock = Stock(FinderFeature.index(minecraft).byType)
        replan()
    }

    private fun replan() {
        plan = CraftPlan(data.book, stock, type, amount, choices)
    }

    private fun refresh() {
        viewButton.message = Component.translatable(if (totals) "hex.craft.view.steps" else "hex.craft.view.totals")
        if (totals) list.showTotals(plan) else list.showSteps(plan, unfolded)
    }

    private fun change(to: Long) {
        if (to == amount) return
        amount = to
        last = Last(type, amount)
        replan()
        refresh()
    }

    /** One craft more or less, which is not always one item. */
    private fun step(by: Int) {
        val size = plan.root.recipe?.count ?: 1
        val crafts = (amount + size - 1) / size
        amountBox.value = ((crafts + by) * size).coerceIn(1, MOST).toString()
    }

    private fun choose(by: Int) {
        choices[type] = Math.floorMod((choices[type] ?: 0) + by, recipes.size)
        replan()
        rebuildWidgets()
    }

    fun fold(path: String) {
        if (!unfolded.remove(path)) unfolded += path
        refresh()
    }

    override fun tick() {
        super.tick()
        list.tick()
        val changes = minecraft.player?.inventory?.timesChanged ?: -1
        if (data !== SkyblockRepo.data) {
            stacks.clear()
            restock()
            return rebuildWidgets()
        }
        if (ledger === ItemStore.ledger && revision == ItemStore.ledger.revision && changes == inventoryChanges) return
        restock()
        refresh()
    }

    // ---- what can be done from here --------------------------------------------------------------------

    fun stackOf(type: String): ItemStack = stacks.getOrPut(type) { CraftNames.stack(type) }

    fun leadsOn(type: String): Boolean = type != this.type && (data.book.of(type).isNotEmpty() || data.items[type]?.wiki != null)

    /** Shows how to get [type], as many of it as are needed here. */
    fun open(type: String, amount: Long) {
        if (leadsOn(type)) minecraft.gui.setScreen(CraftScreen(this, type, amount.coerceIn(1, MOST)))
    }

    /** Who sells [type], if somebody does. */
    fun seller(type: String): String? = data.book.of(type).firstOrNull { it.kind == LiveRecipe.Kind.SHOP }?.seller

    fun go(share: Share) = Guide.start(minecraft, share.found.place, share.found.face)

    private fun openMenu(id: String) {
        minecraft.gui.setScreen(null)
        if (!Sidebar.onSkyblock) {
            Notify.chat(minecraft, Component.translatable("hex.find.go.not_skyblock"), ChatFormatting.RED)
            return
        }
        minecraft.player?.connection?.sendCommand("viewrecipe $id")
    }

    override fun mouseClicked(event: MouseButtonEvent, doubled: Boolean): Boolean {
        val slot = slotAt(event.x(), event.y())
        if (slot != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            plan.root.children.firstOrNull { it.type == slot.id }?.let { open(it.type, it.wanted) }
            return true
        }
        return super.mouseClicked(event, doubled)
    }

    // ---- the recipe ------------------------------------------------------------------------------------

    private val gridX = (SIDEBAR_WIDTH - SLOT * 3) / 2
    private val gridY = HEADER_HEIGHT + MARGIN + LINE * 2 + 2

    private fun slotAt(x: Double, y: Double): Ingredient? {
        val column = Math.floorDiv(x.toInt() - gridX, SLOT)
        val row = Math.floorDiv(y.toInt() - gridY, SLOT)
        if (column !in 0..2 || row !in 0..2) return null
        return plan.root.recipe?.slots?.getOrNull(row * 3 + column)
    }

    private fun drawRecipe(extractor: GuiGraphicsExtractor) {
        val recipe = plan.root.recipe ?: return
        val room = SIDEBAR_WIDTH - MARGIN * 2
        var kind = CraftNames.kind(recipe)
        if (recipes.size > 1) kind = Component.translatable("hex.craft.kind.choice", kind, recipes.indexOf(recipe) + 1, recipes.size)
        lines(extractor, kind, HEADER_HEIGHT + MARGIN, 2, TITLE_COLOR, room)

        for (at in 0 until 9) {
            val x = gridX + at % 3 * SLOT
            val y = gridY + at / 3 * SLOT
            val slot = recipe.slots.getOrNull(at)
            // Only a crafting table has a grid whose empty slots mean something.
            if (slot == null && recipe.kind != LiveRecipe.Kind.CRAFT) continue
            extractor.fill(x, y, x + SLOT - 1, y + SLOT - 1, SLOT_COLOR)
            if (slot == null) continue
            extractor.item(stackOf(slot.id), x + 1, y + 1)
            if (slot.amount > 1) drawAmount(extractor, CraftNames.brief(slot.amount), x + SLOT - 1, y + SLOT - 1)
        }

        val rows = if (recipe.kind == LiveRecipe.Kind.CRAFT || recipes.size > 1) 3 else (recipe.slots.size + 2) / 3
        var y = gridY + SLOT * rows.coerceAtMost(3) + 4
        if (recipe.count > 1) y = lines(extractor, Component.translatable("hex.craft.makes", recipe.count), y, 1, STATUS_COLOR, room)
        val needs = item?.needs.orEmpty()
        if (needs.isNotEmpty() && recipe.kind.makes) lines(extractor, Component.translatable("hex.craft.needs", needs), y, 4, STATUS_COLOR, room)
    }

    /** In the corner that ends at [right] and [bottom], where a stack has its count, and small enough to stay in its slot. */
    private fun drawAmount(extractor: GuiGraphicsExtractor, amount: String, right: Int, bottom: Int) {
        val scale = minOf(1f, (SLOT - 2f) / font.width(amount))
        extractor.pose().pushMatrix()
        extractor.pose().translate(right - font.width(amount) * scale, bottom - font.lineHeight * scale + 1)
        extractor.pose().scale(scale)
        extractor.text(font, amount, 0, 0, TITLE_COLOR)
        extractor.pose().popMatrix()
    }

    private fun lines(extractor: GuiGraphicsExtractor, text: Component, top: Int, most: Int, color: Int, room: Int): Int {
        var y = top
        font.split(text, room).take(most).forEach { line: FormattedCharSequence ->
            extractor.text(font, line, MARGIN, y, color)
            y += LINE
        }
        return y
    }

    // ---- chrome ----------------------------------------------------------------------------------------

    private fun status(): Component = SackWithdrawal.status ?: when {
        plan.root.recipe == null -> Component.empty()
        plan.inReach && plan.root.recipe?.kind == LiveRecipe.Kind.CRAFT -> Component.translatable("hex.craft.status.in_reach")
        plan.ready -> Component.translatable("hex.craft.status.ready")
        plan.missing.isEmpty() -> Component.translatable("hex.craft.status.craftable")
        else -> Component.translatable("hex.craft.status.missing", plan.missing.size)
    }

    /** Why there is nothing to show, for an item without a recipe. */
    fun emptyHint(): Component =
        Component.translatable(if (data.book.size == 0) "hex.craft.empty.no_data" else "hex.craft.empty.no_recipe")

    override fun extractBackground(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(extractor, mouseX, mouseY, delta)
        extractor.fill(0, 0, width, HEADER_HEIGHT, PANEL_COLOR)
        extractor.fill(0, HEADER_HEIGHT, SIDEBAR_WIDTH, height - FOOTER_HEIGHT, SIDEBAR_COLOR)
        extractor.fill(0, height - FOOTER_HEIGHT, width, height, PANEL_COLOR)
        extractor.horizontalLine(0, width, HEADER_HEIGHT - 1, DIVIDER_COLOR)
        extractor.horizontalLine(0, width, height - FOOTER_HEIGHT, DIVIDER_COLOR)
        extractor.verticalLine(SIDEBAR_WIDTH - 1, HEADER_HEIGHT, height - FOOTER_HEIGHT, DIVIDER_COLOR)

        extractor.item(stackOf(type), MARGIN, MARGIN + 2)
        val nameX = MARGIN + 16 + 4
        val nameRoom = width - MARGIN - STEP_WIDTH * 2 - AMOUNT_WIDTH - GAP * 4 - nameX
        font.split(CraftNames.name(type), nameRoom).firstOrNull()?.let { extractor.text(font, it, nameX, MARGIN + 1, TITLE_COLOR) }
        val owned = stock.count(type)
        val under = if (owned > 0) Component.translatable("hex.craft.owned", PlaceNames.number(owned)) else Component.literal(item?.kind.orEmpty())
        font.split(under, nameRoom).firstOrNull()?.let { extractor.text(font, it, nameX, MARGIN + 1 + LINE, STATUS_COLOR) }

        drawRecipe(extractor)
        val room = width - (MARGIN + BUTTON_WIDTH) * 3 - MARGIN * 2
        val text = font.split(status(), room).take(2)
        var y = height - FOOTER_HEIGHT / 2 - text.size * LINE / 2
        text.forEach {
            extractor.text(font, it, MARGIN, y, STATUS_COLOR)
            y += LINE
        }
    }

    override fun extractRenderState(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        // It clips and scrolls itself, so it is drawn here, beneath the other widgets.
        list.extractWidgetRenderState(extractor, mouseX, mouseY, delta)
        super.extractRenderState(extractor, mouseX, mouseY, delta)
        slotAt(mouseX.toDouble(), mouseY.toDouble())?.let { showItem(extractor, it.id, emptyList(), mouseX, mouseY) }
        if (mouseX in MARGIN until MARGIN + 16 && mouseY in MARGIN + 2 until MARGIN + 18) {
            extractor.setTooltipForNextFrame(font, stackOf(type), mouseX, mouseY)
        }
    }

    /** The item's own tooltip with [notes] below it, and whether a click leads on. */
    fun showItem(extractor: GuiGraphicsExtractor, type: String, notes: List<Component>, mouseX: Int, mouseY: Int) {
        val lines = ArrayList(getTooltipFromItem(minecraft, stackOf(type)))
        val hint = if (leadsOn(type)) listOf(Component.translatable("hex.craft.hint").withStyle(ChatFormatting.YELLOW)) else emptyList()
        if (notes.isNotEmpty() || hint.isNotEmpty()) lines += Component.empty()
        lines += notes
        lines += hint
        extractor.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY)
    }

    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun isPauseScreen(): Boolean = false

    /** The craft that was looked at last. */
    class Last(val type: String, val amount: Long)

    companion object {
        /** Going to fetch something closes the screen, so this is how to get back to it. */
        var last: Last? = null
            private set

        /** The recipes the player picked over the ones offered, until the game is closed. */
        private val choices = HashMap<String, Int>()

        /** Whether everything is added up rather than shown step by step. The same for every item. */
        private var totals = false

        private const val MOST = 99_999L

        private const val SIDEBAR_WIDTH = 100
        private const val HEADER_HEIGHT = 32
        private const val FOOTER_HEIGHT = 32
        private const val MARGIN = 6
        private const val GAP = 2
        private const val LINE = 10
        private const val SLOT = 19
        private const val STEP_WIDTH = 20
        private const val AMOUNT_WIDTH = 44
        private const val ARROW_WIDTH = 12
        private const val ARROW_HEIGHT = 16
        private const val BUTTON_WIDTH = 70
        private const val BUTTON_HEIGHT = 20

        private val AMOUNT_LABEL: Component = Component.translatable("hex.craft.amount")

        private const val PANEL_COLOR = 0xC0101010.toInt()
        private const val SIDEBAR_COLOR = 0x80101010.toInt()
        private const val SLOT_COLOR = 0x60FFFFFF
        private const val DIVIDER_COLOR = 0xFF404040.toInt()
        private const val TITLE_COLOR = 0xFFFFFFFF.toInt()
        private const val STATUS_COLOR = 0xFFA0A0A0.toInt()
    }
}

package net.trilleo.finder.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ContainerObjectSelectionList
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarratableEntry
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.trilleo.finder.Carried
import net.trilleo.finder.PlaceNames
import net.trilleo.finder.SackWithdrawal
import net.trilleo.finder.UpgradeNames
import net.trilleo.finder.craft.CraftNames
import net.trilleo.finder.craft.CraftNode
import net.trilleo.finder.craft.CraftPlan
import net.trilleo.finder.craft.Share
import net.trilleo.finder.model.PlaceKind

/**
 * What a craft takes, in one of two ways: step by step, each part above what it is made of, or added up into what is
 * missing, what has to be paid and what is there already.
 */
class CraftList(minecraft: Minecraft, width: Int, height: Int, top: Int, private val screen: CraftScreen) :
    ContainerObjectSelectionList<CraftList.Row>(minecraft, width, height, top, ROW_HEIGHT) {

    override fun getRowWidth(): Int = width - 24

    override fun scrollBarX(): Int = x + width - 8

    fun tick() = children().forEach { it.tick() }

    /** The rows for a new state of the same craft, without losing the place in it. */
    private fun rows(add: () -> Unit) {
        val scroll = scrollAmount()
        clearEntries()
        add()
        if (children().isEmpty()) screen.emptyHint().string.split('\n').forEach { addEntry(TextRow(Component.literal(it))) }
        setScrollAmount(scroll)
    }

    fun showSteps(plan: CraftPlan, unfolded: Set<String>) = rows {
        fun add(node: CraftNode) {
            val open = node.path in unfolded
            addEntry(ItemRow(screen, line(node, open)))
            if (open) node.children.forEach(::add)
        }
        plan.root.children.forEach(::add)
    }

    fun showTotals(plan: CraftPlan) = rows {
        fun section(key: String, lines: List<Line>) {
            if (lines.isEmpty()) return
            addEntry(TextRow(Component.translatable("hex.craft.section.$key")))
            lines.forEach { addEntry(ItemRow(screen, it)) }
        }
        section("missing", plan.missing.map { Line(it.type, it.amount, "×${PlaceNames.number(it.amount)}", MISSING_COLOR, sold(it.type)) })
        section("costs", plan.costs.map { Line(it.type, it.amount, PlaceNames.number(it.amount), COST_COLOR) })
        section("gathered", plan.gathered.map {
            Line(it.type, it.count, "×${PlaceNames.number(it.count)}", HELD_COLOR, places(it.shares), shares = it.shares, caution = it.caution)
        })
    }

    private fun line(node: CraftNode, open: Boolean): Line {
        val state = node.state
        val count = when (state) {
            CraftNode.State.COST -> PlaceNames.number(node.need)
            else -> "${PlaceNames.number(node.have + node.spare)}/${PlaceNames.number(node.need)}"
        }
        val toCraft = PlaceNames.number(node.toCraft)
        val what: Component = when {
            state == CraftNode.State.COST -> Component.empty()
            state == CraftNode.State.HELD && node.shares.isEmpty() -> Component.translatable("hex.craft.row.spare")
            state == CraftNode.State.HELD -> places(node.shares)
            state == CraftNode.State.CRAFTABLE -> Component.translatable("hex.craft.row.craftable", toCraft)
            node.crafts > 0 -> Component.translatable("hex.craft.row.parts", toCraft)
            else -> sold(node.type) ?: Component.translatable("hex.craft.row.missing", PlaceNames.number(node.missing))
        }
        return Line(
            node.type, node.wanted, count, COLORS.getValue(state), what,
            depth = minOf(node.depth - 1, DEEPEST), fold = if (node.children.isEmpty()) null else Fold(node.path, open),
            shares = node.shares, caution = node.caution,
        )
    }

    private fun sold(type: String): Component? = screen.seller(type)?.let { Component.translatable("hex.craft.row.sold", it) }

    /** `Mining Sack ×64, Ender Chest, page 3 ×12` */
    private fun places(shares: List<Share>): Component {
        val line = Component.empty()
        shares.groupBy { it.found.place.key }.values.forEachIndexed { i, same ->
            if (i > 0) line.append(Component.translatable("hex.find.list.separator"))
            line.append(PlaceNames.of(same.first().found.place))
            if (shares.size > 1) line.append(" ×${PlaceNames.number(same.sumOf { it.count })}")
        }
        return line
    }

    class Fold(val path: String, val open: Boolean)

    /**
     * What one row says.
     *
     * @property wanted how many to show the recipe for, once it is clicked.
     */
    class Line(
        val type: String,
        val wanted: Long,
        val count: String,
        val color: Int,
        val what: Component? = null,
        val depth: Int = 0,
        val fold: Fold? = null,
        val shares: List<Share> = emptyList(),
        val caution: CraftNode.Caution = CraftNode.Caution.NONE,
    )

    abstract class Row : ContainerObjectSelectionList.Entry<Row>() {
        protected abstract val widgets: List<AbstractWidget>

        override fun children(): List<AbstractWidget> = widgets

        override fun narratables(): List<NarratableEntry> = widgets

        open fun tick() {}
    }

    private class ItemRow(private val screen: CraftScreen, private val line: Line) : Row() {
        private val stack = screen.stackOf(line.type)
        private val name = CraftNames.name(line.type)

        private val fold: Button? = line.fold?.let { fold ->
            Button.builder(Component.literal(if (fold.open) "−" else "+")) { screen.fold(fold.path) }.bounds(0, 0, FOLD_SIZE, FOLD_SIZE).build()
        }

        /** What is quickest to fetch of what the player doesn't have on them. */
        private val next: Share? = line.shares.firstOrNull { it.found.place.key.kind != PlaceKind.INVENTORY }
        private val sackId: String? = next?.found?.let(SackWithdrawal::idOf)

        private val fetch: Button? = next?.let { share ->
            val place = share.found.place
            val onIsland = place.key.kind.onIsland
            val label = if (sackId != null) "hex.find.take" else if (onIsland) "hex.find.show" else "hex.find.open"
            val tooltip = when {
                sackId != null -> Component.translatable("hex.craft.take.tooltip", PlaceNames.number(share.count))
                onIsland -> Component.translatable("hex.find.show.tooltip", PlaceNames.of(place))
                else -> Component.translatable("hex.find.open.tooltip", PlaceNames.of(place))
            }
            Button.builder(Component.translatable(label)) { if (sackId != null) take(share, sackId) else screen.go(share) }
                .bounds(0, 0, FETCH_WIDTH, WIDGET_HEIGHT).tooltip(Tooltip.create(tooltip)).build()
        }

        /** Exactly what is needed, or as much of it as fits. */
        private fun take(share: Share, id: String) {
            val room = Carried.room(Minecraft.getInstance(), stack, id)
            SackWithdrawal.take(share.found, minOf(share.count, room.toLong()).toInt())
        }

        override fun tick() {
            // One press asks for all of it, so a second one while Hypixel answers would take it twice.
            if (sackId != null) fetch?.active = !SackWithdrawal.isWaiting(sackId)
        }

        override val widgets: List<AbstractWidget> = listOfNotNull(fold, fetch)

        // Where the text is, as of the last frame.
        private var textLeft = 0
        private var textRight = 0

        private fun overText(x: Double, y: Double): Boolean = x >= textLeft && x < textRight && y >= contentY && y < contentBottom

        override fun mouseClicked(event: MouseButtonEvent, doubled: Boolean): Boolean {
            if (super.mouseClicked(event, doubled)) return true
            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !overText(event.x(), event.y()) || !screen.leadsOn(line.type)) return false
            screen.open(line.type, line.wanted)
            return true
        }

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            var right = contentRight
            fetch?.let {
                right -= it.width
                it.x = right
                it.y = contentYMiddle - it.height / 2
                it.extractRenderState(extractor, mouseX, mouseY, delta)
                right -= GAP
            }
            var x = contentX + line.depth * INDENT
            fold?.let {
                it.x = x
                it.y = contentYMiddle - it.height / 2
                it.extractRenderState(extractor, mouseX, mouseY, delta)
            }
            x += FOLD_SIZE + 2
            textLeft = x
            extractor.item(stack, x, contentYMiddle - ICON / 2)
            x += ICON + GAP

            val top = contentYMiddle - font.lineHeight - 1
            val bottom = contentYMiddle + 1
            val careful = line.caution != CraftNode.Caution.NONE
            val countWidth = font.width(line.count)
            extractor.text(font, line.count, right - countWidth, top, line.color)
            if (careful) extractor.text(font, "⚠", right - font.width("⚠"), bottom, CAUTION_COLOR)
            textRight = right

            val room = (right - countWidth - GAP - x).coerceAtLeast(MIN_TEXT)
            font.split(name, room).firstOrNull()?.let { extractor.text(font, it, x, if (line.what == null) contentYMiddle - 4 else top, NAME_COLOR) }
            val underRoom = (right - x - if (careful) font.width("⚠") + GAP else 0).coerceAtLeast(MIN_TEXT)
            line.what?.let { font.split(it, underRoom).firstOrNull() }?.let { extractor.text(font, it, x, bottom, SUB_COLOR) }

            if (hovered && overText(mouseX.toDouble(), mouseY.toDouble())) screen.showItem(extractor, line.type, notes(), mouseX, mouseY)
        }

        /** Every copy it would use and what is in it, and why to be careful with them. */
        private fun notes(): List<Component> {
            val notes = ArrayList<Component>()
            line.shares.take(MOST_NOTES).forEach { share ->
                val place = PlaceNames.of(share.found.place)
                val upgrades = share.found.face.upgrades
                notes += if (upgrades.isEmpty) Component.translatable("hex.craft.source", place, PlaceNames.number(share.count)).withStyle(ChatFormatting.GRAY)
                else Component.translatable("hex.craft.source.upgraded", place, PlaceNames.number(share.count), UpgradeNames.of(upgrades))
                    .withStyle(ChatFormatting.GRAY)
            }
            if (line.shares.size > MOST_NOTES) {
                notes += Component.translatable("hex.craft.source.more", line.shares.size - MOST_NOTES).withStyle(ChatFormatting.GRAY)
            }
            if (line.caution != CraftNode.Caution.NONE) {
                val key = "hex.craft.caution.${line.caution.name.lowercase()}"
                Component.translatable(key).string.split('\n').forEach { notes += Component.literal(it).withStyle(ChatFormatting.GOLD) }
            }
            return notes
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
        const val WIDGET_HEIGHT = 20
        const val FETCH_WIDTH = 44
        const val FOLD_SIZE = 14
        const val INDENT = 8

        /** Further in than this nothing is left of the name on a small screen. */
        const val DEEPEST = 8
        const val ICON = 16
        const val GAP = 4
        const val MIN_TEXT = 40
        const val MOST_NOTES = 6

        const val NAME_COLOR = 0xFFFFFFFF.toInt()
        const val SUB_COLOR = 0xFF909090.toInt()
        const val HELD_COLOR = 0xFF80E080.toInt()
        const val CRAFTABLE_COLOR = 0xFFE8D060.toInt()
        const val MISSING_COLOR = 0xFFFF7070.toInt()
        const val COST_COLOR = 0xFFE0B050.toInt()
        const val CAUTION_COLOR = 0xFFFFA030.toInt()

        val COLORS = mapOf(
            CraftNode.State.HELD to HELD_COLOR,
            CraftNode.State.CRAFTABLE to CRAFTABLE_COLOR,
            CraftNode.State.MISSING to MISSING_COLOR,
            CraftNode.State.COST to COST_COLOR,
        )
    }
}

package net.trilleo.structure.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.ContainerObjectSelectionList
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.narration.NarratableEntry
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import net.trilleo.structure.StructureNames
import net.trilleo.structure.StructureTracker
import net.trilleo.structure.TaughtStructure
import net.trilleo.structure.scan.Find
import net.trilleo.structure.scan.StructureKind
import net.trilleo.structure.scan.Subject

/** The list beside the map in [StructuresScreen]: what has been found, what has not, and what the player taught Hex. */
class StructureList(minecraft: Minecraft, left: Int, width: Int, height: Int, top: Int, private val screen: StructuresScreen) :
    ContainerObjectSelectionList<StructureList.Row>(minecraft, width, height, top, ROW_HEIGHT) {

    init {
        x = left
    }

    override fun getRowWidth(): Int = width - 20

    override fun scrollBarX(): Int = x + width - 6

    fun show(finds: List<Find>, missing: List<StructureKind>, taught: List<TaughtStructure>, hint: Component?) {
        val scroll = scrollAmount()
        clearEntries()
        // A sentence rather than a heading, so it goes on over as many lines as it takes.
        if (hint != null) {
            Minecraft.getInstance().font.split(hint, rowWidth - 8).forEach { addEntry(HintRow(it), LINE_HEIGHT) }
        }
        if (finds.isNotEmpty()) {
            addEntry(TextRow(Component.translatable("hex.structures.list.found", finds.size), HEADING_COLOR), LINE_HEIGHT)
            finds.forEach { addEntry(FindRow(it, screen)) }
        }
        if (missing.isNotEmpty()) {
            addEntry(TextRow(Component.translatable("hex.structures.list.missing"), HEADING_COLOR), LINE_HEIGHT)
            missing.forEach { addEntry(MissingRow(it), LINE_HEIGHT) }
        }
        if (taught.isNotEmpty()) {
            addEntry(TextRow(Component.translatable("hex.structures.list.taught"), HEADING_COLOR), LINE_HEIGHT)
            taught.forEach { addEntry(TaughtRow(it, screen)) }
        }
        setScrollAmount(scroll)
    }

    /** The find under the mouse, for the map to point out. */
    val hoveredFind: Find? get() = (hovered as? FindRow)?.find

    abstract class Row : ContainerObjectSelectionList.Entry<Row>() {
        protected abstract val widgets: List<AbstractWidget>

        override fun children(): List<AbstractWidget> = widgets

        override fun narratables(): List<NarratableEntry> = widgets

        /** Puts [buttons] at the right end of the row, the last one outermost, and returns where they start. */
        protected fun drawButtons(buttons: List<Button>, extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float): Int {
            var right = contentRight
            for (button in buttons.asReversed()) {
                button.x = right - button.width
                button.y = contentYMiddle - BUTTON_HEIGHT / 2
                button.extractRenderState(extractor, mouseX, mouseY, delta)
                right -= button.width + GAP
            }
            return right
        }

        protected fun truncate(text: String, available: Int): String {
            val font = Minecraft.getInstance().font
            if (font.width(text) <= available) return text
            return font.plainSubstrByWidth(text, available - font.width("…")) + "…"
        }
    }

    private class FindRow(val find: Find, private val screen: StructuresScreen) : Row() {
        private val guide: Button = Button.builder(guideLabel()) {
            StructureTracker.guide(find.takeIf { it !== StructureTracker.guiding })
        }.bounds(0, 0, 44, BUTTON_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hex.structures.guide.tooltip")))
            .build()

        private val name: Button? = if (find.subject != Subject.Unknown) null else {
            Button.builder(Component.translatable("hex.structures.name")) { screen.name(find.spot) }
                .bounds(0, 0, 44, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.structures.name.tooltip")))
                .build()
        }

        private val hide: Button = Button.builder(Component.literal(if (find.hidden) "✖" else "✔")) {
            StructureTracker.hide(find, !find.hidden)
        }.bounds(0, 0, 20, BUTTON_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hex.structures.hide.tooltip")))
            .build()

        override val widgets: List<Button> = listOfNotNull(name, guide, hide)

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val client = Minecraft.getInstance()
            val font = client.font
            guide.message = guideLabel()
            guide.active = !find.hidden
            val available = drawButtons(widgets, extractor, mouseX, mouseY, delta) - contentX

            val state = Component.translatable(
                when {
                    find.visited -> "hex.structures.state.visited"
                    find.confirmed -> "hex.structures.state.confirmed"
                    else -> "hex.structures.state.likely"
                },
            )
            val distance = StructureTracker.distance(client, find)
            val detail = Component.translatable(
                "hex.structures.list.detail", distance, StructureNames.coordinates(find.spot), state,
            )
            val color = if (find.hidden) HIDDEN_COLOR else StructureNames.color(find)
            extractor.text(
                font, truncate(StructureNames.of(find.subject).string, available),
                contentX, contentYMiddle - font.lineHeight - 1, color,
            )
            extractor.text(font, truncate(detail.string, available), contentX, contentYMiddle + 1, DETAIL_COLOR)
            if (hovered && mouseX < contentX + available && font.width(detail) > available) {
                extractor.setTooltipForNextFrame(detail, mouseX, mouseY)
            }
        }

        private fun guideLabel(): Component = Component.translatable(
            if (find === StructureTracker.guiding) "hex.structures.guide.stop" else "hex.structures.guide",
        )
    }

    private class MissingRow(private val kind: StructureKind) : Row() {
        override val widgets: List<AbstractWidget> = emptyList()

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            val zone = kind.zone?.let(StructureNames::of) ?: Component.translatable("hex.structures.zone.anywhere")
            val text = Component.translatable(
                "hex.structures.list.missing.row",
                StructureNames.of(kind), zone, StructureTracker.percent(StructureTracker.explored(kind)),
            )
            extractor.text(font, truncate(text.string, contentWidth), contentX, contentYMiddle - font.lineHeight / 2, DETAIL_COLOR)
        }
    }

    private class TaughtRow(private val taught: TaughtStructure, private val screen: StructuresScreen) : Row() {
        private val delete: Button = Button.builder(Component.literal("✕")) {
            StructureTracker.forget(taught)
            screen.refresh()
        }.bounds(0, 0, 20, BUTTON_HEIGHT)
            .tooltip(Tooltip.create(Component.translatable("hex.structures.forget.tooltip")))
            .build()

        override val widgets: List<Button> = listOf(delete)

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            val available = drawButtons(widgets, extractor, mouseX, mouseY, delta) - contentX
            val detail = Component.translatable("hex.structures.list.taught.detail", taught.blocks.size)
            extractor.text(font, truncate(taught.name, available), contentX, contentYMiddle - font.lineHeight - 1, NAME_COLOR)
            extractor.text(font, truncate(detail.string, available), contentX, contentYMiddle + 1, DETAIL_COLOR)
        }
    }

    private class TextRow(private val text: Component, private val color: Int) : Row() {
        override val widgets: List<AbstractWidget> = emptyList()

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            extractor.text(font, truncate(text.string, contentWidth), contentX, contentYMiddle - font.lineHeight / 2, color)
        }
    }

    private class HintRow(private val line: FormattedCharSequence) : Row() {
        override val widgets: List<AbstractWidget> = emptyList()

        override fun extractContent(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, hovered: Boolean, delta: Float) {
            val font = Minecraft.getInstance().font
            extractor.text(font, line, contentX, contentYMiddle - font.lineHeight / 2, HINT_COLOR)
        }
    }

    private companion object {
        const val ROW_HEIGHT = 26
        const val LINE_HEIGHT = 16
        const val BUTTON_HEIGHT = 18
        const val GAP = 4

        const val NAME_COLOR = 0xFFFFFFFF.toInt()
        const val HEADING_COLOR = 0xFFFFD37F.toInt()
        const val DETAIL_COLOR = 0xFF909090.toInt()
        const val HIDDEN_COLOR = 0xFF707070.toInt()
        const val HINT_COLOR = 0xFFA0A0A0.toInt()
    }
}

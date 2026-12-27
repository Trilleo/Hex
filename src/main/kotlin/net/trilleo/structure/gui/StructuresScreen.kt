package net.trilleo.structure.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.trilleo.finder.gui.PromptScreen
import net.trilleo.structure.MapRenderer
import net.trilleo.structure.StructureConfig
import net.trilleo.structure.StructureNames
import net.trilleo.structure.StructureTracker
import net.trilleo.structure.TaughtConfig
import net.trilleo.structure.scan.Spot
import net.trilleo.util.Notify

/** The map of the lobby on the left, and what is on it on the right. */
class StructuresScreen(private val parent: Screen?) : Screen(Component.translatable("hex.structures.title")) {

    private var list: StructureList? = null
    private var teach: Button? = null
    private var shownRevision = -1

    private var mapLeft = 0
    private var mapSize = 0

    override fun init() {
        // As large as fits, but never at the cost of the list being too narrow to read.
        mapSize = minOf(height - TOP - FOOTER - CAPTION, width * 2 / 5).coerceAtLeast(60)
        mapLeft = MARGIN
        val listLeft = mapLeft + mapSize + MARGIN
        list = addRenderableWidget(StructureList(minecraft, listLeft, width - listLeft - 4, height - TOP - FOOTER, TOP, this))

        val y = height - 28
        var x = width / 2 - (BUTTON * 4 + GAP * 3) / 2
        fun button(key: String, tooltip: Boolean = true, press: () -> Unit): Button {
            val button = Button.builder(Component.translatable(key)) { press() }.bounds(x, y, BUTTON, 20)
            if (tooltip) button.tooltip(Tooltip.create(Component.translatable("$key.tooltip")))
            x += BUTTON + GAP
            return addRenderableWidget(button.build())
        }
        teach = button("hex.structures.teach") { StructureTracker.here(minecraft)?.let(::name) }
        button("hex.structures.kinds") { minecraft.gui.setScreen(StructureKindsScreen(this)) }
        button("hex.structures.map.move") { minecraft.gui.setScreen(StructureMapScreen(this)) }
        button("hex.structures.done", tooltip = false) { onClose() }
        refresh()
    }

    override fun tick() {
        if (shownRevision != StructureTracker.revision) refresh()
    }

    fun refresh() {
        shownRevision = StructureTracker.revision
        val live = StructureTracker.live()
        teach?.active = live
        // Hidden ones are kept in the list, as this is where they are brought back.
        val here = StructureTracker.here(minecraft)
        val finds = if (!live) emptyList() else StructureTracker.ledger.finds
            .filter(StructureNames::wanted)
            .sortedWith(compareBy({ it.hidden }, { find -> here?.let { find.spot.distanceSq(it) } ?: 0L }))
        val hint = when {
            !live -> StructureTracker.status()
            finds.isEmpty() -> Component.translatable("hex.structures.list.empty")
            else -> null
        }
        list?.show(finds, if (live) StructureTracker.missing() else emptyList(), TaughtConfig.list, hint)
    }

    /** Asks what the structure at [spot] is called, and learns it. */
    fun name(spot: Spot) = minecraft.gui.setScreen(StructureNameScreen(this, spot))

    override fun extractBackground(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(extractor, mouseX, mouseY, delta)
        extractor.centeredText(font, title, width / 2, 12, 0xFFFFFFFF.toInt())
        MapRenderer.draw(extractor, mapLeft, TOP, mapSize, chosen = list?.hoveredFind)
        val find = MapRenderer.findAt(mouseX.toDouble(), mouseY.toDouble(), mapLeft, TOP, mapSize) ?: return
        extractor.setTooltipForNextFrame(
            Component.translatable("hex.structures.map.tooltip", StructureNames.of(find.subject), StructureTracker.distance(minecraft, find)),
            mouseX, mouseY,
        )
    }

    /** A click on a structure on the map guides to it, another one stops. */
    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            val find = MapRenderer.findAt(event.x(), event.y(), mapLeft, TOP, mapSize)
            if (find != null) {
                StructureTracker.guide(find.takeIf { it !== StructureTracker.guiding })
                return true
            }
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun isPauseScreen(): Boolean = false

    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun removed() = StructureConfig.save()

    private companion object {
        const val MARGIN = 12
        const val TOP = 32
        const val FOOTER = 40
        const val CAPTION = 14
        const val BUTTON = 90
        const val GAP = 6
    }
}

/** Asks for the name of a structure to learn. */
class StructureNameScreen(parent: Screen, private val spot: Spot) : PromptScreen(
    parent,
    Component.translatable("hex.structures.teach.title"),
    Component.translatable("hex.structures.teach.detail", StructureNames.coordinates(spot)),
    "",
) {
    override val choices: List<Choice> = listOf(
        Choice(Component.translatable("hex.structures.teach.save")) { confirm(box.value) },
    )

    override fun changed(text: String) {
        buttons.firstOrNull()?.active = text.isNotBlank()
    }

    override fun confirm(text: String) {
        val name = text.trim().ifEmpty { return }
        Notify.chat(minecraft, StructureTracker.teach(name, spot))
        onClose()
    }
}

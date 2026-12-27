package net.trilleo.structure.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import net.trilleo.structure.MapRenderer
import net.trilleo.structure.StructureConfig
import net.trilleo.structure.StructureSettings

/** Drag the map to where it should be while playing. It is the real map, through the same code that draws it in play. */
class StructureMapScreen(private val parent: Screen?) : Screen(Component.translatable("hex.structures.map.title")) {

    // Where on the map the drag started, so that it stays under the cursor instead of jumping to it.
    private var grabX = 0.0
    private var grabY = 0.0
    private var dragging = false

    private val settings: StructureSettings get() = StructureConfig.settings

    override fun init() {
        val y = height - 28
        val x = width / 2 - (BUTTON * 2 + GAP) / 2
        addRenderableWidget(
            Button.builder(Component.translatable("hex.structures.map.reset")) {
                val defaults = StructureSettings()
                settings.mapX = defaults.mapX
                settings.mapY = defaults.mapY
                StructureConfig.markDirty()
            }.bounds(x, y, BUTTON, 20).build(),
        )
        addRenderableWidget(
            Button.builder(Component.translatable("hex.structures.done")) { onClose() }
                .bounds(x + BUTTON + GAP, y, BUTTON, 20).build(),
        )
    }

    override fun extractBackground(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(extractor, mouseX, mouseY, delta)
        val (left, top) = MapRenderer.corner(width, height)
        MapRenderer.draw(extractor, left, top, settings.mapSize)
        extractor.outline(left - 2, top - 2, settings.mapSize + 4, MapRenderer.height(settings.mapSize) + 4, HANDLE)
        extractor.centeredText(font, title, width / 2, height / 2 - 10, 0xFFFFFFFF.toInt())
        extractor.centeredText(font, Component.translatable("hex.structures.map.hint"), width / 2, height / 2 + 4, 0xFFA0A0A0.toInt())
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (super.mouseClicked(event, doubleClick)) return true
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false
        val (left, top) = MapRenderer.corner(width, height)
        grabX = event.x() - left
        grabY = event.y() - top
        dragging = grabX >= 0 && grabY >= 0 && grabX <= settings.mapSize && grabY <= MapRenderer.height(settings.mapSize)
        return dragging
    }

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        if (!dragging) return super.mouseDragged(event, dragX, dragY)
        move(event.x() - grabX, event.y() - grabY)
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        dragging = false
        return super.mouseReleased(event)
    }

    /** The arrow keys nudge it, further with Shift. */
    override fun keyPressed(event: KeyEvent): Boolean {
        val step = if (event.hasShiftDown()) 10 else 1
        val dx = if (event.isLeft) -step else if (event.isRight) step else 0
        val dy = if (event.isUp) -step else if (event.isDown) step else 0
        if (dx == 0 && dy == 0) return super.keyPressed(event)
        val (left, top) = MapRenderer.corner(width, height)
        move(left + dx.toDouble(), top + dy.toDouble())
        return true
    }

    private fun move(left: Double, top: Double) {
        MapRenderer.place(left, top, width, height)
        StructureConfig.markDirty()
    }

    override fun isPauseScreen(): Boolean = false

    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun removed() = StructureConfig.save()

    private companion object {
        const val BUTTON = 100
        const val GAP = 6
        const val HANDLE = 0xFFFFFF55.toInt()
    }
}

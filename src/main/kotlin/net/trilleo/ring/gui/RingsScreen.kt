package net.trilleo.ring.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.ring.RingConfig
import net.trilleo.ring.model.CommandRing
import java.util.*

/**
 * The list of command rings: a scrolling [RingList] plus a footer for making one. Laid out like
 * [net.trilleo.blockprotect.gui.ProtectRulesScreen].
 */
class RingsScreen(private val parent: Screen?) : Screen(Component.translatable("hex.ring.title")) {

    private var list: RingList? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(RingList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 3 + GAP * 2) / 2
        addRenderableWidget(
            Button.builder(Component.translatable("hex.ring.add")) { install(newRing()) }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.ring.add.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.ring.add_example")) { install(exampleRing()) }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.ring.add_example.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.ring.done")) { onClose() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )

        refreshRows()
    }

    fun refreshRows() {
        list?.show(RingConfig.settings.rings, Component.translatable("hex.ring.empty_list"))
    }

    private fun newRing(): CommandRing = CommandRing().apply {
        id = UUID.randomUUID().toString()
        name = RingConfig.uniqueName(Component.translatable("hex.ring.new_name").string)
    }

    /**
     * A ring of Skyblock warps, so the first thing a player sees is a ring that does something. Its labels are
     * written in the player's language at the moment it is made — after that they are the player's own text.
     */
    private fun exampleRing(): CommandRing = CommandRing().apply {
        id = UUID.randomUUID().toString()
        name = RingConfig.uniqueName(Component.translatable("hex.ring.example.name").string)
        slices = mutableListOf(
            slice("hex.ring.example.hub", "/warp hub", "minecraft:compass"),
            slice("hex.ring.example.island", "/is", "minecraft:grass_block"),
            slice("hex.ring.example.garden", "/warp garden", "minecraft:wheat"),
            slice("hex.ring.example.barn", "/warp barn", "minecraft:hay_block"),
            slice("hex.ring.example.forge", "/warp forge", "minecraft:anvil"),
            slice("hex.ring.example.dungeon_hub", "/warp dungeon_hub", "minecraft:wither_skeleton_skull"),
        )
    }

    private fun slice(labelKey: String, command: String, icon: String) =
        RingConfig.newSlice(Component.translatable(labelKey).string, command, icon)

    private fun install(ring: CommandRing) {
        RingConfig.settings.rings.add(ring)
        RingConfig.normalizeNow()
        RingConfig.save()
        refreshRows()
        list?.scrollToBottom()
        minecraft.gui.setScreen(RingEditScreen(this, ring))
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        RingConfig.save()
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 32
        const val FOOTER_HEIGHT = 40
        const val BUTTON_WIDTH = 100
        const val BUTTON_HEIGHT = 20
        const val GAP = 6
    }
}

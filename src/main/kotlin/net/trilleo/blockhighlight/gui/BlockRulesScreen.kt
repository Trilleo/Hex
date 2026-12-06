package net.trilleo.blockhighlight.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockHighlightCapture
import net.trilleo.blockhighlight.BlockHighlightConfig
import net.trilleo.blockhighlight.BlockScanner
import net.trilleo.blockhighlight.model.BlockRule
import java.util.*

/**
 * The block-rule editor: a scrolling [BlockRuleList] plus a footer for creating rules.
 *
 * Reachable from the **Block Highlight** tab of `/hexa config`, from `/hexa blocks edit`, and from its own key.
 */
class BlockRulesScreen(private val parent: Screen?) :
    Screen(Component.translatable("hex.block_highlights.title")) {

    private var list: BlockRuleList? = null
    private var notice: StringWidget? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(BlockRuleList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))
        notice = addRenderableWidget(StringWidget(MARGIN, height - 44, width - MARGIN * 2, 10, Component.empty(), font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 4 + GAP * 3) / 2

        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.add_this")) { addFromCrosshair() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.add_this.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.add_empty")) { addEmpty() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.add_empty.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.presets")) {
                minecraft.gui.setScreen(BlockPresetsScreen(this))
            }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.presets.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.done")) { onClose() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )

        refreshRows()
    }

    fun refreshRows() {
        list?.show(BlockHighlightConfig.settings.rules, Component.translatable("hex.block_highlights.empty"))
    }

    override fun tick() {
        // Re-read every tick: the scanner can run into its limit while this screen is open.
        notice?.message = if (BlockScanner.capped) {
            Component.translatable("hex.block_highlights.capped")
        } else {
            Component.empty()
        }
    }

    private fun addFromCrosshair() {
        val id = BlockHighlightCapture.crosshairBlockId(minecraft) ?: return
        // A rule that already names the block is opened rather than duplicated.
        BlockHighlightCapture.ruleNaming(id)?.let {
            minecraft.gui.setScreen(BlockRuleEditScreen(this, it))
            return
        }
        install(BlockHighlightCapture.newRule(id))
    }

    private fun addEmpty() {
        install(
            BlockRule().apply {
                id = UUID.randomUUID().toString()
                name = BlockHighlightConfig.uniqueName(Component.translatable("hex.block_highlights.new_name").string)
            },
        )
    }

    private fun install(rule: BlockRule) {
        BlockHighlightConfig.settings.rules.add(rule)
        BlockHighlightConfig.normalizeNow()
        BlockHighlightConfig.save()
        refreshRows()
        list?.scrollToBottom()
        minecraft.gui.setScreen(BlockRuleEditScreen(this, rule))
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        BlockHighlightConfig.save()
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 32
        const val FOOTER_HEIGHT = 52
        const val BUTTON_WIDTH = 88
        const val BUTTON_HEIGHT = 20
        const val GAP = 6
    }
}

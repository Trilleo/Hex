package net.trilleo.blockprotect.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockHighlightCapture
import net.trilleo.blockprotect.BlockProtectConfig
import net.trilleo.blockprotect.BlockProtectFeature
import net.trilleo.blockprotect.model.ProtectRule
import java.util.*

/**
 * The protection rule list: a scrolling [ProtectRuleList] plus a footer for creating rules. Laid out like
 * [net.trilleo.blockhighlight.gui.BlockRulesScreen].
 */
class ProtectRulesScreen(private val parent: Screen?) :
    Screen(Component.translatable("hex.block_protect.title")) {

    private var list: ProtectRuleList? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(ProtectRuleList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 4 + GAP * 3) / 2

        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_protect.add_this")) { addFromCrosshair() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_protect.add_this.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_protect.add_empty")) { addEmpty() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_protect.add_empty.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_protect.presets")) {
                minecraft.gui.setScreen(ProtectPresetsScreen(this))
            }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_protect.presets.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_protect.done")) { onClose() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )

        refreshRows()
    }

    fun refreshRows() {
        list?.show(BlockProtectConfig.settings.rules, Component.translatable("hex.block_protect.empty"))
    }

    private fun addFromCrosshair() {
        val id = BlockHighlightCapture.crosshairBlockId(minecraft) ?: return
        // A rule that already names the block is opened rather than duplicated.
        BlockProtectConfig.ruleNaming(id)?.let {
            minecraft.gui.setScreen(ProtectRuleEditScreen(this, it))
            return
        }
        install(BlockProtectFeature.newRule(id))
    }

    private fun addEmpty() {
        install(
            ProtectRule().apply {
                id = UUID.randomUUID().toString()
                name = BlockProtectConfig.uniqueName(Component.translatable("hex.block_protect.new_name").string)
            },
        )
    }

    private fun install(rule: ProtectRule) {
        BlockProtectConfig.settings.rules.add(rule)
        BlockProtectConfig.normalizeNow()
        BlockProtectConfig.save()
        refreshRows()
        list?.scrollToBottom()
        minecraft.gui.setScreen(ProtectRuleEditScreen(this, rule))
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        BlockProtectConfig.save()
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 32
        const val FOOTER_HEIGHT = 40
        const val BUTTON_WIDTH = 88
        const val BUTTON_HEIGHT = 20
        const val GAP = 6
    }
}

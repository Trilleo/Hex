package net.trilleo.blockprotect.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockHighlightCapture
import net.trilleo.blockhighlight.gui.BlockPickerScreen
import net.trilleo.blockprotect.BlockProtectConfig
import net.trilleo.blockprotect.BlockProtectFeature
import net.trilleo.blockprotect.model.ProtectRule
import net.trilleo.config.ConfigCategory
import net.trilleo.config.gui.ConfigEntryList
import net.trilleo.skyblock.IslandList
import net.trilleo.skyblock.SkyblockNames

/**
 * Edits one protection rule on a throwaway [ConfigCategory], the pattern
 * [net.trilleo.blockhighlight.gui.BlockRuleEditScreen] uses. Blocks are chosen on the shared [BlockPickerScreen].
 */
class ProtectRuleEditScreen(
    private val parent: ProtectRulesScreen?,
    private val rule: ProtectRule,
) : Screen(Component.translatable("hex.block_protect.edit.title")) {

    private var list: ConfigEntryList? = null
    private var summary: StringWidget? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(ConfigEntryList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))
        summary = addRenderableWidget(StringWidget(MARGIN, height - 44, width - MARGIN * 2, 10, summaryText(), font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 3 + GAP * 2) / 2
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_protect.edit.add_this")) { addFromCrosshair() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_protect.edit.add_this.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_protect.edit.add_held")) { addHeld() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_protect.edit.add_held.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_protect.edit.done")) { onClose() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )

        rebuild(preserveScroll = false)
    }

    private fun rebuild(preserveScroll: Boolean = true) {
        val category = buildCategory()
        list?.show(listOf(category.title to category.entries), preserveScroll)
        summary?.message = summaryText()
    }

    private fun touch() {
        BlockProtectConfig.markDirty()
        summary?.message = summaryText()
    }

    private fun summaryText(): Component = Component.literal(rule.summary())

    private fun buildCategory(): ConfigCategory = ConfigCategory.build("block_protect_edit") {
        toggle(
            "enabled",
            default = true,
            get = { rule.enabled },
            set = { rule.enabled = it; BlockProtectConfig.save() },
        )
        text(
            "name",
            default = "",
            get = { rule.name },
            set = { rule.name = BlockProtectConfig.uniqueName(it, except = rule); touch() },
            validate = { typed ->
                if (typed.isBlank()) Component.translatable("hex.block_protect.edit.name.blank") else null
            },
        )
        // The label carries the count, so the row says what the rule holds without opening the picker.
        action(
            Component.translatable("hex.config.block_protect_edit.blocks", rule.blocks.size),
            Component.translatable("hex.config.block_protect_edit.blocks.tooltip"),
        ) { screen ->
            minecraft.gui.setScreen(
                BlockPickerScreen(screen, { rule.blocks }) {
                    rule.blocks = it.toMutableList()
                    rule.normalizeBlocks()
                    BlockProtectConfig.save()
                },
            )
        }
        text(
            "island",
            default = "",
            get = { rule.island },
            set = { rule.island = IslandList.normalize(it); touch() },
            suggestions = { SkyblockNames.islands(BlockProtectConfig.settings.rules.map { it.island }) },
            several = true,
        )
        text(
            "held_items",
            default = "",
            get = { rule.heldItems.joinToString(", ") },
            set = { rule.heldItems = ProtectRule.parseHeld(it); touch() },
            suggestions = SkyblockNames::itemIds,
            several = true,
        )
    }

    /** Adds the block under the crosshair to this rule. The crosshair still points where it did in the world. */
    private fun addFromCrosshair() {
        val id = BlockHighlightCapture.crosshairBlockId(minecraft) ?: return
        if (id in rule.blocks) return
        rule.blocks.add(id)
        rule.normalizeBlocks()
        BlockProtectConfig.save()
        rebuild()
    }

    /** Adds what the main hand holds to the held-item filter: its Skyblock id, else its vanilla id. */
    private fun addHeld() {
        val stack = minecraft.player?.mainHandItem ?: return
        val held = BlockProtectFeature.heldIdentity(stack)
        val value = held.skyblockId ?: held.itemId ?: return
        if (value in rule.heldItems) return
        rule.heldItems.add(value)
        rule.normalizeHeldItems()
        BlockProtectConfig.save()
        rebuild()
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        BlockProtectConfig.save()
        parent?.refreshRows()
    }

    /** Back from the picker: `init` runs only the first time, so the Blocks row's count is refreshed here. */
    override fun added() {
        super.added()
        if (list != null) rebuild()
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 32
        const val FOOTER_HEIGHT = 52
        const val BUTTON_WIDTH = 100
        const val BUTTON_HEIGHT = 20
        const val GAP = 6
    }
}

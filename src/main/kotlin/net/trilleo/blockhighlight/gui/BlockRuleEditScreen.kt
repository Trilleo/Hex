package net.trilleo.blockhighlight.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockHighlightCapture
import net.trilleo.blockhighlight.BlockHighlightConfig
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.color.ColorValue
import net.trilleo.config.ConfigCategory
import net.trilleo.config.gui.ConfigEntryList
import net.trilleo.skyblock.IslandList
import net.trilleo.skyblock.SkyblockNames
import java.util.*

/**
 * Edits one block rule, on a throwaway [ConfigCategory] in a [ConfigEntryList] — the pattern
 * [net.trilleo.highlight.gui.HighlightEditScreen] uses, so the editor scrolls, resets and validates like every
 * other screen in the mod.
 *
 * The block list itself is edited on [BlockPickerScreen], opened from the **Blocks** row, because a list of
 * ids with icons and search does not fit in one row.
 */
class BlockRuleEditScreen(
    private val parent: BlockRulesScreen?,
    private val rule: BlockRule,
) : Screen(Component.translatable("hex.block_highlights.edit.title")) {

    private var list: ConfigEntryList? = null
    private var summary: StringWidget? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(ConfigEntryList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))
        summary = addRenderableWidget(StringWidget(MARGIN, height - 44, width - MARGIN * 2, 10, summaryText(), font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 2 + GAP) / 2
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.edit.add_this")) { addFromCrosshair() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.edit.add_this.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.edit.done")) { onClose() }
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
        BlockHighlightConfig.markDirty()
        summary?.message = summaryText()
    }

    private fun summaryText(): Component = Component.literal(rule.summary())

    private fun buildCategory(): ConfigCategory = ConfigCategory.build("block_highlight_edit") {
        toggle(
            "enabled",
            default = true,
            get = { rule.enabled },
            set = { rule.enabled = it; BlockHighlightConfig.save() },
        )
        text(
            "name",
            default = "",
            get = { rule.name },
            set = { rule.name = BlockHighlightConfig.uniqueName(it, except = rule); touch() },
            validate = { typed ->
                if (typed.isBlank()) Component.translatable("hex.block_highlights.edit.name.blank") else null
            },
        )
        // The label carries the count, so the row says what the rule holds without opening the picker.
        action(
            Component.translatable("hex.config.block_highlight_edit.blocks", rule.blocks.size),
            Component.translatable("hex.config.block_highlight_edit.blocks.tooltip"),
        ) { screen ->
            minecraft.gui.setScreen(
                BlockPickerScreen(screen, { rule.blocks }) {
                    rule.blocks = it.toMutableList()
                    rule.normalizeBlocks()
                    BlockHighlightConfig.save()
                },
            )
        }
        text(
            "island",
            default = "",
            get = { rule.island },
            set = { rule.island = IslandList.normalize(it); touch() },
            suggestions = { SkyblockNames.islands(BlockHighlightConfig.settings.rules.map { it.island }) },
            several = true,
        )
        color(
            "color",
            default = BlockHighlightConfig.settings.defaultColor,
            chroma = true,
            get = { rule.color.ifBlank { ColorValue.normalize(BlockHighlightConfig.settings.defaultColor, false) } },
            set = { rule.color = it; touch() },
        )
        slider(
            "max_distance",
            min = BlockRule.MAX_DISTANCE_MIN,
            max = BlockRule.MAX_DISTANCE_MAX,
            step = 8.0,
            default = BlockRule.DEFAULT_MAX_DISTANCE,
            get = { rule.maxDistance },
            set = { rule.maxDistance = it; touch() },
            format = { String.format(Locale.ROOT, "%.0f blocks", it) },
        )
        toggle(
            "see_through",
            default = false,
            get = { rule.seeThrough },
            set = { rule.seeThrough = it; BlockHighlightConfig.save(); summary?.message = summaryText() },
        )
    }

    /** Adds the block under the crosshair to this rule. The crosshair still points where it did in the world. */
    private fun addFromCrosshair() {
        val id = BlockHighlightCapture.crosshairBlockId(minecraft) ?: return
        if (id in rule.blocks) return
        rule.blocks.add(id)
        rule.normalizeBlocks()
        BlockHighlightConfig.save()
        rebuild()
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        BlockHighlightConfig.save()
        parent?.refreshRows()
    }

    /**
     * Back from the picker. `init` runs only the first time a screen is shown, so the Blocks row's count is
     * refreshed here instead.
     */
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

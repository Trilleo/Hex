package net.trilleo.blockhighlight.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockAlerts
import net.trilleo.blockhighlight.BlockHighlightCapture
import net.trilleo.blockhighlight.BlockHighlightConfig
import net.trilleo.blockhighlight.BlockHighlightFeature
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.blockhighlight.model.RuleLook
import net.trilleo.color.ColorValue
import net.trilleo.config.ConfigCategory
import net.trilleo.config.gui.ConfigEntryList
import net.trilleo.reminder.model.ActionKind
import net.trilleo.reminder.model.ReminderAction
import net.trilleo.title.gui.TitleEditScreen
import java.util.*

/**
 * Edits one block rule, on a throwaway [ConfigCategory] in a [ConfigEntryList] — the pattern
 * [net.trilleo.highlight.gui.HighlightEditScreen] uses, so the editor scrolls, resets and validates like every
 * other screen in the mod.
 *
 * The block list itself is edited on [BlockPickerScreen], opened from the **Blocks** row, because a list of
 * ids with icons and search does not fit in one row.
 *
 * The rows for an alert are only there once it is switched on.
 */
class BlockRuleEditScreen(
    private val parent: BlockRulesScreen?,
    private val rule: BlockRule,
) : Screen(Component.translatable("hex.block_highlights.edit.title")) {

    private var list: ConfigEntryList? = null
    private var summary: StringWidget? = null
    private var testButton: Button? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(ConfigEntryList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))
        summary = addRenderableWidget(StringWidget(MARGIN, height - 44, width - MARGIN * 2, 10, summaryText(), font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 3 + GAP * 2) / 2
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.edit.add_this")) { addFromCrosshair() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.edit.add_this.tooltip")))
                .build(),
        )
        x += BUTTON_WIDTH + GAP
        testButton = addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.edit.test")) { BlockAlerts.run(minecraft, rule) }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("hex.block_highlights.edit.test.tooltip")))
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
        testButton?.active = rule.notify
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
        location("island", several = true, get = { rule.island }, set = { rule.island = it; touch() })
        color(
            "color",
            default = BlockHighlightConfig.settings.defaultColor,
            chroma = true,
            get = { rule.color.ifBlank { ColorValue.normalize(BlockHighlightConfig.settings.defaultColor, false) } },
            set = { rule.color = it; touch() },
        )
        enum(
            "look",
            default = RuleLook.DEFAULT,
            get = { rule.look },
            set = { rule.look = it; BlockHighlightConfig.save() },
        )
        slider(
            "max_distance",
            min = BlockRule.MAX_DISTANCE_MIN,
            max = BlockRule.MAX_DISTANCE_MAX,
            step = 8.0,
            default = BlockRule.DEFAULT_MAX_DISTANCE,
            get = { rule.maxDistance },
            set = { rule.maxDistance = it; touch() },
            format = BlockHighlightFeature::blocks,
        )
        toggle(
            "see_through",
            default = false,
            get = { rule.seeThrough },
            set = { rule.seeThrough = it; BlockHighlightConfig.save(); summary?.message = summaryText() },
        )
        toggle(
            "notify",
            default = false,
            get = { rule.notify },
            set = {
                rule.notify = it
                // An alert that does nothing looks just like one that never goes off.
                if (it && rule.actions.isEmpty()) rule.actions.add(ReminderAction.title())
                touch()
                rebuild()
            },
        )
        if (rule.notify) alertRows()
    }

    private fun ConfigCategory.Builder.alertRows() {
        text(
            "notify_text",
            default = "",
            get = { rule.notifyText },
            set = { rule.notifyText = it; touch() },
        )
        slider(
            "cooldown",
            min = 0.0,
            max = BlockRule.COOLDOWN_MAX,
            step = 5.0,
            default = BlockRule.DEFAULT_COOLDOWN_SECONDS,
            get = { rule.cooldownSeconds },
            set = { rule.cooldownSeconds = it; touch() },
            format = { String.format(Locale.ROOT, "%.0fs", it) },
        )
        toggle(
            "action_title",
            default = true,
            get = { actionOf(ActionKind.TITLE) != null },
            set = { setAction(ActionKind.TITLE, it); rebuild() },
        )
        actionOf(ActionKind.TITLE)?.let { action ->
            action("title_style") { screen ->
                minecraft.gui.setScreen(
                    TitleEditScreen(
                        screen,
                        action.title,
                        ownerText = { rule.notifyText.ifBlank { rule.name } },
                        onChange = this@BlockRuleEditScreen::touch,
                    ),
                )
            }
        }
        toggle(
            "action_sound",
            default = false,
            get = { actionOf(ActionKind.SOUND) != null },
            set = { setAction(ActionKind.SOUND, it); rebuild() },
        )
        actionOf(ActionKind.SOUND)?.let { action ->
            sound(
                "sound",
                default = ReminderAction.DEFAULT_SOUND,
                // A blank one would be back at its default after a restart. The switch above is what turns it off.
                optional = false,
                get = { action.value },
                set = { action.value = it; touch() },
                defaultPitch = 1.0,
                getPitch = { action.pitch },
                setPitch = { action.pitch = it; touch() },
                defaultVolume = 1.0,
                getVolume = { action.volume },
                setVolume = { action.volume = it; touch() },
            )
        }
    }

    private fun actionOf(kind: ActionKind): ReminderAction? = rule.actions.firstOrNull { it.kind == kind }

    private fun setAction(kind: ActionKind, on: Boolean) {
        rule.actions.removeAll { it.kind == kind }
        if (on) rule.actions.add(if (kind == ActionKind.TITLE) ReminderAction.title() else ReminderAction().also { it.kind = kind })
        // The last one cannot be switched off: that is what the switch for the whole alert is for.
        if (rule.actions.isEmpty()) rule.actions.add(ReminderAction.title())
        touch()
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

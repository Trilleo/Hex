package net.trilleo.reminder.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.config.ConfigCategory
import net.trilleo.config.gui.ConfigEntryList
import net.trilleo.region.RegionConfig
import net.trilleo.reminder.ChatMatcher
import net.trilleo.reminder.ReminderActions
import net.trilleo.reminder.ReminderConfig
import net.trilleo.reminder.ReminderEngine
import net.trilleo.reminder.hud.ReminderHudModel
import net.trilleo.reminder.model.ActionKind
import net.trilleo.reminder.model.Reminder
import net.trilleo.reminder.model.ReminderAction
import net.trilleo.reminder.model.TriggerKind
import net.trilleo.reminder.model.ValueType
import net.trilleo.skyblock.item.ItemValue
import net.trilleo.title.gui.TitleEditScreen
import net.trilleo.util.Duration
import java.util.*
import kotlin.math.roundToLong

/**
 * Edits one reminder.
 *
 * Reuses [ConfigEntryList] rather than hand-rolling a form, by building a throwaway [ConfigCategory] whose
 * entries close over this reminder. That inherits scrolling, keyboard navigation, per-row reset, and
 * tooltip-when-the-lang-file-defines-one for nothing, and it keeps the editor looking like the rest of the
 * mod's settings.
 *
 * The strongest reason for that route is [net.trilleo.config.TextEntry]'s `validate` hook, whose contract is
 * already "show an error under the field and refuse to save while it stands". That is exactly where a regular
 * expression's compile check belongs: a bad pattern surfaces as you type it, rather than silently at the
 * moment a chat line fails to match hours later.
 *
 * The entry list is rebuilt whenever a control changes which other controls apply — a timer has no pattern
 * field, a chat trigger has no island field — which is what [ConfigEntryList.show]'s `preserveScroll` exists
 * for.
 */
class ReminderEditScreen(
    private val parent: RemindersScreen?,
    private val reminder: Reminder,
) : Screen(Component.translatable("hex.reminders.edit.title")) {

    private var list: ConfigEntryList? = null

    override fun init() {
        val listHeight = height - TOP - FOOTER_HEIGHT
        list = addRenderableWidget(ConfigEntryList(minecraft, width, listHeight, TOP, this))

        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))

        val y = height - 28
        var x = width / 2 - (BUTTON_WIDTH * 2 + GAP) / 2

        addRenderableWidget(
            Button.builder(Component.translatable("hex.reminders.edit.test")) { test() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )
        x += BUTTON_WIDTH + GAP

        addRenderableWidget(
            Button.builder(Component.translatable("hex.reminders.edit.done")) { onClose() }
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build(),
        )

        rebuild(preserveScroll = false)
    }

    /** Rebuilds the rows, since which fields apply depends on the trigger kind. */
    private fun rebuild(preserveScroll: Boolean = true) {
        val category = buildCategory()
        list?.show(listOf(category.title to category.entries), preserveScroll)
    }

    /**
     * Marks this reminder as hand-edited, so [net.trilleo.reminder.preset.PresetSync] stops overwriting it
     * when a newer revision of its preset ships. Called from every setter here — but deliberately *not* from
     * the list screen's on/off button, because switching a preset off is not customising it.
     */
    private fun touch() {
        reminder.customized = true
        ReminderHudModel.invalidate()
        ReminderConfig.markDirty()
    }

    private fun buildCategory(): ConfigCategory = ConfigCategory.build("reminder_edit") {
        toggle(
            "enabled",
            default = true,
            get = { reminder.enabled },
            set = {
                reminder.enabled = it
                if (!it) ReminderEngine.disarm(reminder)
                ReminderHudModel.invalidate()
                ReminderConfig.save()
            },
        )
        text(
            "name",
            default = "",
            get = { reminder.name },
            set = { reminder.name = it; touch() },
        )
        text(
            "text",
            default = "",
            get = { reminder.text },
            set = { reminder.text = it; touch() },
        )

        enum(
            "trigger_kind",
            default = TriggerKind.TIMER,
            get = { reminder.trigger.kind },
            set = {
                changeKind(it)
                touch()
                // Which fields apply just changed, so the list has to be rebuilt under the player's cursor.
                rebuild()
            },
        )

        when (reminder.trigger.valueType) {
            ValueType.NONE -> Unit
            ValueType.PLACE -> location(
                "trigger_island",
                several = true,
                optional = false,
                get = { reminder.trigger.value },
                set = ::setValue,
            )

            ValueType.ITEM -> items(
                "trigger_item",
                vanilla = true,
                optional = false,
                get = { ItemValue.entries(reminder.trigger.value) },
                set = { setValue(ItemValue.join(it)) },
            )

            ValueType.PATTERN, ValueType.REGION -> text(
                if (reminder.trigger.valueType == ValueType.PATTERN) "trigger_pattern" else "trigger_region",
                default = "",
                get = { reminder.trigger.value },
                set = ::setValue,
                validate = { value -> validateTriggerValue(value) },
                suggestions = ::triggerSuggestions,
            )
        }

        if (reminder.trigger.kind == TriggerKind.CHAT_MATCH) {
            toggle(
                "literal",
                default = false,
                get = { reminder.trigger.literal },
                set = { reminder.trigger.literal = it; touch(); rebuild() },
            )
        }

        text(
            "delay",
            default = "1m",
            get = { Duration.exact((reminder.trigger.seconds * 1000.0).roundToLong()) },
            set = { typed ->
                Duration.parse(typed)?.let { ms ->
                    reminder.trigger.seconds = ms / 1000.0
                    touch()
                }
            },
            validate = { typed ->
                val ms = Duration.parse(typed)
                when {
                    ms == null -> Component.translatable("hex.reminders.edit.delay.invalid")
                    ms > Duration.MAX_MS -> Component.translatable("hex.reminders.edit.delay.too_long")
                    else -> null
                }
            },
        )

        toggle(
            "repeat",
            default = false,
            get = { reminder.trigger.repeat },
            set = { reminder.trigger.repeat = it; touch() },
        )

        action("conditions") { screen ->
            Minecraft.getInstance()
                .gui.setScreen(ReminderConditionsScreen(screen, reminder, this@ReminderEditScreen::touch))
        }

        // Actions are expressed as switches rather than as a list, because there are only two of them and a
        // list editor for a two-item set would be more machinery than the thing it edits.
        toggle(
            "action_hud",
            default = true,
            get = { reminder.actions.any { it.kind == ActionKind.HUD } },
            set = { setAction(ActionKind.HUD, it) },
        )
        toggle(
            "action_sound",
            default = false,
            get = { reminder.actions.any { it.kind == ActionKind.SOUND } },
            set = { setAction(ActionKind.SOUND, it); rebuild() },
        )
        toggle(
            "action_title",
            default = false,
            get = { reminder.actions.any { it.kind == ActionKind.TITLE } },
            set = { setAction(ActionKind.TITLE, it); rebuild() },
        )

        titleAction()?.let { titleAction ->
            // One button rather than the colour, subtitle and duration rows this used to carry: every setting a
            // title has now lives in one screen that all four title-firing features share.
            action("title_style") { screen ->
                Minecraft.getInstance().gui.setScreen(
                    TitleEditScreen(
                        screen,
                        titleAction.title,
                        ownerText = { reminder.text },
                        onChange = this@ReminderEditScreen::touch,
                    ),
                )
            }
        }

        soundAction()?.let { action ->
            sound(
                "sound",
                default = ReminderAction.DEFAULT_SOUND,
                // Silence is not a value this can hold: ReminderAction.normalize rewrites a blank sound
                // back to its default on the next load, so offering None would ship a control that
                // appears to work and reverts on restart. Switch the action off instead.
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

        if (reminder.presetId.isNotEmpty() && reminder.customized) {
            action("reset_preset") { _ -> resetToPreset() }
        }
    }

    /** What the trigger was about under each kind of it, so that going past one on the way to another loses nothing. */
    private val values = EnumMap<ValueType, String>(ValueType::class.java)

    private fun changeKind(kind: TriggerKind) {
        val trigger = reminder.trigger
        values[trigger.valueType] = trigger.value
        val before = trigger.valueType
        trigger.kind = kind
        // An island is no item: what the old kind was about means nothing to one that is about something else.
        if (trigger.valueType != before) trigger.value = values[trigger.valueType].orEmpty()
    }

    private fun setValue(value: String) {
        reminder.trigger.value = value
        reminder.trigger.normalizeValue()
        touch()
    }

    private fun triggerSuggestions(): List<String> =
        if (reminder.trigger.valueType == ValueType.REGION) RegionConfig.settings.regions.map { it.name } else emptyList()

    private fun validateTriggerValue(value: String): Component? {
        if (value.isBlank()) return Component.translatable("hex.reminders.edit.trigger_value.blank")

        // A region trigger names something that has to exist: unlike an island, which Hypixel supplies, a
        // region only exists because the player drew one, so a typo here silently never fires. Reported as a
        // warning the field still accepts, because the region may be drawn after the reminder.
        if (reminder.trigger.valueType == ValueType.REGION) {
            val known = RegionConfig.byName(value.trim().lowercase(Locale.ROOT)) != null
            return if (known) null else Component.translatable("hex.reminders.edit.trigger_region.unknown")
        }

        if (reminder.trigger.kind != TriggerKind.CHAT_MATCH || reminder.trigger.literal) return null
        // The one place a bad pattern can be reported to the person who wrote it.
        val error = ChatMatcher.compileError(value) ?: return null
        return Component.literal(error)
    }

    private fun setAction(kind: ActionKind, on: Boolean) {
        if (on) {
            if (reminder.actions.none { it.kind == kind }) {
                // Through the factory for a title, so a new one is timed the way the Titles tab says.
                val action = if (kind == ActionKind.TITLE) {
                    ReminderAction.title()
                } else {
                    ReminderAction().apply { this.kind = kind }
                }
                reminder.actions.add(action)
            }
        } else {
            reminder.actions.removeAll { it.kind == kind }
            // Never leave a reminder that fires and does nothing — it reads exactly like a broken one.
            if (reminder.actions.isEmpty()) reminder.actions.add(ReminderAction())
        }
        touch()
    }

    private fun soundAction(): ReminderAction? = reminder.actions.firstOrNull { it.kind == ActionKind.SOUND }

    private fun titleAction(): ReminderAction? = reminder.actions.firstOrNull { it.kind == ActionKind.TITLE }

    /** Fires the reminder's actions now, so a sound choice can be heard before committing to it. */
    private fun test() {
        ReminderActions.run(Minecraft.getInstance(), reminder)
    }

    private fun resetToPreset() {
        net.trilleo.reminder.preset.ReminderPresets.resetToPreset(reminder)
        ReminderHudModel.invalidate()
        ReminderConfig.save()
        rebuild()
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    override fun removed() {
        ReminderConfig.save()
        parent?.refreshRows()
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

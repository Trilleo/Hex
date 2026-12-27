package net.trilleo.reminder.model

import net.trilleo.skyblock.LocationValue
import net.trilleo.skyblock.item.ItemValue
import java.util.*

/**
 * What starts a [Reminder]'s countdown.
 *
 * Persisted by name, so constants may be appended but not renamed or reordered. A name this build does not
 * know deserializes to null and is repaired to [TIMER] by the reading config's normalizer, which is what lets
 * a newer Hex's file load in an older one instead of failing.
 */
enum class TriggerKind {
    /** Armed manually, on world join, or by a repeat — the countdown is the whole trigger. */
    TIMER,

    /** Armed when a chat line matches [Trigger.value]. */
    CHAT_MATCH,

    /** Armed on getting into any of the places in [Trigger.value], a [LocationValue]. */
    ISLAND_ENTER,

    /** Armed on getting out of the places in [Trigger.value], a [LocationValue]. */
    ISLAND_LEAVE,

    /** Armed on joining a world or server. */
    WORLD_JOIN,

    /** Armed when the main hand starts holding any of the items in [Trigger.value], a list of [ItemValue]s. */
    HELD_ITEM,

    /** Armed on walking into the [net.trilleo.region.model.Region] named by [Trigger.value]. */
    REGION_ENTER,

    /** Armed on walking out of the [net.trilleo.region.model.Region] named by [Trigger.value]. */
    REGION_LEAVE,
}

/** What the text beside a [TriggerKind] or a [ConditionKind] holds. */
enum class ValueType {
    NONE,

    /** Text or a regular expression, exactly as typed: folding its case would silently change what it matches. */
    PATTERN,

    /** One or several places, as a [LocationValue]. */
    PLACE,

    /** One or several [ItemValue]s, with commas in between. */
    ITEM,

    /** The lowercased name of a region. */
    REGION;

    fun normalize(value: String): String = when (this) {
        NONE, PATTERN -> value
        PLACE -> LocationValue.normalize(value)
        ITEM -> ItemValue.normalizeList(value)
        REGION -> value.trim().lowercase(Locale.ROOT)
    }

    /** [value] as the player knows it. */
    fun describe(value: String): String = when (this) {
        PLACE -> LocationValue.phrase(value)
        ITEM -> ItemValue.describe(ItemValue.entries(value)).string
        else -> value
    }
}

/**
 * What arms a reminder, and how long after arming it fires.
 *
 * **Every trigger arms a countdown.** [seconds] is the delay between arming and firing, and `0` means fire on
 * the spot. That one decision is what collapses "remind me in five minutes", "chat says my potion started, so
 * warn me in forty-eight minutes", and "warn me as I arrive on the island" into a single code path — and it
 * is what makes the Skyblock presets expressible without a second concept.
 *
 * A deliberately plain class rather than a data class, and `var`-only with a no-arg constructor, because GSON
 * instantiates it reflectively and never runs Kotlin's defaults.
 *
 * **Adding a way to arm a reminder is an enum constant and one branch in the engine, with no file migration.**
 * That falls out of the payload being one generic [value] string rather than a field per kind: an older build
 * reading a newer file sees an unknown [kind], normalizes it to [TriggerKind.TIMER], and carries on.
 */
class Trigger {
    var kind: TriggerKind = TriggerKind.TIMER

    /**
     * The payload, its meaning set by [kind]: see [ValueType]. Unused by [TriggerKind.TIMER] and
     * [TriggerKind.WORLD_JOIN]. Kept in the form that is compared by [normalizeValue].
     */
    var value: String = ""

    /** Seconds between arming and firing. `0` fires immediately. Clamped to [MAX_SECONDS]. */
    var seconds: Double = 60.0

    /** Whether firing rearms the countdown instead of going idle. */
    var repeat: Boolean = false

    /** [TriggerKind.CHAT_MATCH] only: compare as a plain substring rather than as a regular expression. */
    var literal: Boolean = false

    /** Whether this kind reads [value] at all — the editor hides the field for the kinds that do not. */
    fun usesValue(): Boolean = valueType != ValueType.NONE

    /** What [value] means for this [kind]. */
    val valueType: ValueType
        get() = when (kind) {
            TriggerKind.TIMER, TriggerKind.WORLD_JOIN -> ValueType.NONE
            TriggerKind.CHAT_MATCH -> ValueType.PATTERN
            TriggerKind.ISLAND_ENTER, TriggerKind.ISLAND_LEAVE -> ValueType.PLACE
            TriggerKind.HELD_ITEM -> ValueType.ITEM
            TriggerKind.REGION_ENTER, TriggerKind.REGION_LEAVE -> ValueType.REGION
        }

    /** Puts [value] in the form it is compared in. Called whenever it or [kind] changes. */
    fun normalizeValue() {
        value = valueType.normalize(value)
    }

    companion object {
        /**
         * The longest countdown allowed, in seconds — seven days.
         *
         * Bounded so `seconds * 1000` stays far inside long range, and so a hand-edited file cannot produce a
         * countdown the editor has no way to walk back.
         */
        const val MAX_SECONDS: Double = 7.0 * 24 * 60 * 60
    }
}

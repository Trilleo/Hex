package net.trilleo.reminder.model

import net.trilleo.region.RegionTracker
import net.trilleo.skyblock.LocationValue
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.skyblock.item.HeldItem
import net.trilleo.skyblock.item.ItemValue

/**
 * What a [Condition] tests.
 *
 * Persisted by name; an unknown constant normalizes to [ON_SKYBLOCK], which is the mildest possible repair —
 * a condition that is true wherever the mod is useful at all.
 */
enum class ConditionKind {
    /** True while the scoreboard looks like Skyblock's. Needs no value. */
    ON_SKYBLOCK,

    /** True while the player is in any of the places in [Condition.value], a [LocationValue]. */
    ON_ISLAND,

    /** True while the player is in none of the places in [Condition.value], a [LocationValue]. */
    NOT_ON_ISLAND,

    /** True while the main hand holds any of the items in [Condition.value], a list of [ItemValue]s. */
    HOLDING_ITEM,

    /** True while the player stands inside the [net.trilleo.region.model.Region] named by [Condition.value]. */
    IN_REGION,

    /** True while the player stands anywhere but inside the region named by [Condition.value]. */
    NOT_IN_REGION,
}

/**
 * A test that must pass at the moment a reminder would fire, or the reminder is suppressed.
 *
 * **Evaluated at fire time, not at arm time.** A countdown started on the Rift should still be running when
 * you get back to it, so the question a condition answers is "is this worth telling you *now*", not "was it
 * worth starting". A suppressed fire is not an error: a repeating reminder simply rearms and a one-shot goes
 * idle, so leaving an island quietly stops its reminders instead of losing them.
 *
 * Plain, `var`-only and no-arg constructible for the same GSON reasons as [Trigger].
 */
class Condition {
    var kind: ConditionKind = ConditionKind.ON_SKYBLOCK

    /**
     * What to test against, its meaning set by [kind]: see [ValueType]. Unused by [ConditionKind.ON_SKYBLOCK]. Kept in
     * the form that is compared by [normalizeValue].
     */
    var value: String = ""

    /** Whether this kind reads [value] at all — a blank value on a kind that needs one is dropped on load. */
    fun usesValue(): Boolean = valueType != ValueType.NONE

    /** What [value] means for this [kind]. */
    val valueType: ValueType
        get() = when (kind) {
            ConditionKind.ON_SKYBLOCK -> ValueType.NONE
            ConditionKind.ON_ISLAND, ConditionKind.NOT_ON_ISLAND -> ValueType.PLACE
            ConditionKind.HOLDING_ITEM -> ValueType.ITEM
            ConditionKind.IN_REGION, ConditionKind.NOT_IN_REGION -> ValueType.REGION
        }

    /** Puts [value] in the form it is compared in. Called whenever it or [kind] changes. */
    fun normalizeValue() {
        value = valueType.normalize(value)
    }

    /**
     * Whether this condition currently holds.
     *
     * Reads the same best-effort sources the rest of the mod does, and inherits their caution: an unknown
     * place satisfies neither [ConditionKind.ON_ISLAND] nor [ConditionKind.NOT_ON_ISLAND], because
     * [LocationValue.presence] is null for "I cannot tell" rather than for "somewhere else", and firing on a
     * guess is worse than staying quiet for one more poll.
     */
    fun holds(): Boolean = when (kind) {
        ConditionKind.ON_SKYBLOCK -> SkyblockLocation.onSkyblock
        ConditionKind.ON_ISLAND -> LocationValue.presence(value, SkyblockLocation.here) == true
        ConditionKind.NOT_ON_ISLAND -> LocationValue.presence(value, SkyblockLocation.here) == false
        ConditionKind.HOLDING_ITEM -> ItemValue.matchesList(value, HeldItem.identity)
        // Asked of the tracker rather than recomputed, so a condition agrees with the alert the same
        // region just fired instead of disagreeing by a tick on the boundary.
        ConditionKind.IN_REGION -> RegionTracker.isInsideNamed(value)
        ConditionKind.NOT_IN_REGION -> !RegionTracker.isInsideNamed(value)
    }
}

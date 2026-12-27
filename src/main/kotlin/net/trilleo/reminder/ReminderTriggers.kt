package net.trilleo.reminder

import net.trilleo.region.RegionTracker
import net.trilleo.reminder.model.Trigger
import net.trilleo.reminder.model.TriggerKind
import net.trilleo.skyblock.PlaceEdges
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.skyblock.item.HeldItem
import net.trilleo.skyblock.item.ItemIdentity
import net.trilleo.skyblock.item.ItemValue

/**
 * Watches the world for the edges that arm a reminder.
 *
 * Both sources it reads are polled caches maintained elsewhere — [SkyblockLocation] every twenty ticks, and
 * [HeldItem] on stack identity — so this adds two comparisons per tick and nothing else, until one of them changes.
 *
 * What an edge means is up to each reminder: walking from the Village to the Farm is nothing to one that is about the Hub
 * and an arrival to one that is about the Farm. So this hands on a question to ask of every trigger rather than the name of
 * a place.
 */
object ReminderTriggers {

    private val places = PlaceEdges()
    private var lastHeld: ItemIdentity? = null

    /** A world was joined. On Hypixel that happens on every trip between islands, so what was left is not forgotten. */
    fun joined() {
        places.arrived()
        lastHeld = null
    }

    /** The connection is over, and an edge must not straddle two servers. */
    fun reset() {
        places.reset()
        lastHeld = null
    }

    /** Arms whatever the last tick's changes call for. [arm] takes the test a trigger has to pass. */
    fun tick(arm: ((Trigger) -> Boolean) -> Unit) {
        places.update(SkyblockLocation.here)?.let { move ->
            arm { it.kind == TriggerKind.ISLAND_LEAVE && move.left(it.value) }
            arm { it.kind == TriggerKind.ISLAND_ENTER && move.entered(it.value) }
        }

        val held = HeldItem.identity
        if (held != lastHeld) {
            val before = lastHeld
            lastHeld = held
            // Going from one matching copy to another is not starting to hold one.
            arm { it.kind == TriggerKind.HELD_ITEM && ItemValue.matchesList(it.value, held) && !ItemValue.matchesList(it.value, before) }
        }

        // Region crossings are detected by the Regions feature, which owns the geometry and the hysteresis;
        // this only forwards what it queued. No edge state is kept here, because the edge has already been
        // decided by the time it reaches the queue.
        RegionTracker.drainEdges { kind, name -> arm { it.kind == kind && it.value == name } }
    }
}

package net.trilleo.finder.model

import java.util.*

/**
 * Everything known about where one profile's items are.
 *
 * It is only ever told what a menu showed, so what happens out of sight, such as a co-op member emptying a chest, is
 * found out the next time the place is opened. Two rules keep the rest honest in between:
 *
 *  - An item with a uuid is one single item. Seeing it somewhere means it has left wherever it was before.
 *  - A sack item has one amount, however many sacks list it, so only the sack read last keeps it.
 */
class ItemLedger(places: Collection<StoredPlace> = emptyList()) {
    private val places = LinkedHashMap<PlaceKey, StoredPlace>().apply { places.forEach { put(it.key, it) } }

    /** What was taken out by command and is counted already, waiting for the sack message that says it again. */
    private class Withdrawal(val name: String, var amount: Int, val at: Long)

    private val withdrawals = ArrayList<Withdrawal>()

    /** Goes up with every change. */
    var revision: Int = 0
        private set

    val size: Int get() = places.size

    fun all(): List<StoredPlace> = places.values.toList()

    operator fun get(key: PlaceKey): StoredPlace? = places[key]

    /** The place that stands on [spot], either half of a double chest included. */
    fun at(spot: BlockSpot): StoredPlace? = places.values.firstOrNull { it.covers(spot) }

    /** Records a fresh look at a place, replacing what was known about it. */
    fun put(place: StoredPlace) {
        val before = places[place.key]
        // A chest that has become a double one, or stopped being one, stands on blocks known under another key.
        val spots = listOfNotNull(place.key.pos, place.other)
        val replaced = if (spots.isEmpty()) emptyList() else places.values.filter { it.key != place.key && spots.any(it::covers) }
        replaced.forEach { places.remove(it.key) }
        val label = place.label.ifEmpty { before?.label.orEmpty() }
            .ifEmpty { replaced.firstNotNullOfOrNull { old -> old.label.takeIf { it.isNotEmpty() } }.orEmpty() }

        val uuids = place.items.mapNotNullTo(HashSet()) { it.uuid }
        if (uuids.isNotEmpty()) dropElsewhere(place.key) { _, item -> item.uuid in uuids }
        if (place.key.kind == PlaceKind.SACK) {
            val same = place.items.mapTo(HashSet()) { it.face.sameAs }
            dropElsewhere(place.key) { other, item -> other.key.kind == PlaceKind.SACK && item.face.sameAs in same }
        }
        places[place.key] = place.copy(label = label, items = place.items + unlisted(before, place))
        revision++
    }

    /** The gemstone sack can be set to show one quality only. What it leaves out is still in there. */
    private fun unlisted(before: StoredPlace?, now: StoredPlace): List<StoredItem> {
        if (before == null || now.key.kind != PlaceKind.SACK) return emptyList()
        val listed = now.items.mapTo(HashSet()) { it.face.name }
        return before.items.filter { it.face.id?.endsWith("_GEM") == true && it.face.name !in listed }
    }

    private fun dropElsewhere(key: PlaceKey, gone: (StoredPlace, StoredItem) -> Boolean) {
        for ((other, place) in places.entries.toList()) {
            if (other == key || place.items.none { gone(place, it) }) continue
            places[other] = place.copy(items = place.items.filterNot { gone(place, it) })
        }
    }

    fun remove(key: PlaceKey): Boolean {
        if (places.remove(key) == null) return false
        revision++
        return true
    }

    /** One half of a double chest is gone. What was in the half that still stands, [left], is still there. */
    fun halve(key: PlaceKey, left: BlockSpot) {
        val place = places[key] ?: return
        val other = place.other ?: return
        places.remove(key)
        val second = left == other
        val items = place.items.filter { (it.slot >= HALF) == second }.map { if (second) it.copy(slot = it.slot - HALF) else it }
        places[key.copy(pos = left)] = place.copy(key = key.copy(pos = left), items = items, other = null)
        revision++
    }

    /** Names a place, or takes its name away when [label] is blank. */
    fun rename(key: PlaceKey, label: String) {
        val place = places[key] ?: return
        places[key] = place.copy(label = label.trim())
        revision++
    }

    fun clear() {
        places.clear()
        revision++
    }

    /**
     * Counts what a sack message says went in and out.
     *
     * Only for sacks that have been opened once, since a change says nothing about how much was there before. A sack
     * whose menu was read within the message's own window already showed the change, so it is not counted twice. When
     * the message left items out, no sack's amounts are certain until it is opened again.
     *
     * [idOf] gives an item's Skyblock id from its name, for an item the sack was not known to hold.
     */
    fun sackMessage(message: SackMessage, now: Long, idOf: (String) -> String?) {
        val since = now - message.windowMillis - WINDOW_SLACK_MILLIS
        val amounts = LinkedHashMap<String, Int>()
        message.changes.forEach { amounts.merge(it.name, it.amount, Int::plus) }
        withdrawals.removeAll { now - it.at > WITHDRAWAL_MILLIS }
        for (change in message.changes) {
            if (change.amount < 0) amounts.merge(change.name, alreadyCounted(change.name, -change.amount), Int::plus)
        }
        for ((name, amount) in amounts) {
            val place = sackWith(name) ?: message.changes.first { it.name == name }.sacks
                .firstNotNullOfOrNull { places[PlaceKey(PlaceKind.SACK, name = it)] } ?: continue
            if (place.readAt >= since || amount == 0) continue
            val at = place.items.indexOfFirst { it.face.name.equals(name, ignoreCase = true) }
            if (at < 0) {
                val item = StoredItem(ItemFace(idOf(name), name), NO_SLOT, amount.coerceAtLeast(0))
                places[place.key] = place.copy(items = place.items + item, updatedAt = now)
                revision++
            } else {
                count(place, at, place.items[at].count.toLong() + amount, now)
            }
        }
        if (message.cutShort) {
            for (place in all()) {
                if (place.key.kind != PlaceKind.SACK || place.unsure || place.readAt >= since) continue
                places[place.key] = place.copy(unsure = true)
                revision++
            }
        }
    }

    /** Counts what `/getfromsacks` just took out, without waiting for the sack message about it. */
    fun withdrew(name: String, amount: Int, now: Long) {
        val place = sackWith(name) ?: return
        val at = place.items.indexOfFirst { it.face.name.equals(name, ignoreCase = true) }
        count(place, at, place.items[at].count.toLong() - amount, now)
        withdrawals += Withdrawal(name, amount, now)
    }

    /** Hypixel says there is none of [name] in any sack. */
    fun noneLeft(name: String, now: Long) {
        val place = sackWith(name) ?: return
        count(place, place.items.indexOfFirst { it.face.name.equals(name, ignoreCase = true) }, 0, now)
    }

    private fun count(place: StoredPlace, at: Int, count: Long, now: Long) {
        val items = place.items.toMutableList()
        items[at] = items[at].copy(count = count.coerceIn(0, Int.MAX_VALUE.toLong()).toInt())
        places[place.key] = place.copy(items = items, updatedAt = now)
        revision++
    }

    /** How much of [removed] was taken out by command, and forgets about that much. */
    private fun alreadyCounted(name: String, removed: Int): Int {
        var counted = 0
        for (withdrawal in withdrawals) {
            if (!withdrawal.name.equals(name, ignoreCase = true)) continue
            val part = minOf(withdrawal.amount, removed - counted)
            withdrawal.amount -= part
            counted += part
        }
        withdrawals.removeAll { it.amount <= 0 }
        return counted
    }

    private fun sackWith(name: String): StoredPlace? = places.values.firstOrNull { place ->
        place.key.kind == PlaceKind.SACK && place.items.any { it.face.name.equals(name, ignoreCase = true) }
    }

    companion object {
        /** Slots in one chest block. */
        const val HALF: Int = 27

        /** For an item known to be in a place without its slot being known. */
        const val NO_SLOT: Int = -1

        /** The window is in whole seconds, and the message takes a moment to arrive. */
        private const val WINDOW_SLACK_MILLIS = 1_000L

        /** Longer than any window a sack message covers. One that hasn't come by then won't: they can be turned off. */
        private const val WITHDRAWAL_MILLIS = 60_000L
    }
}

package net.trilleo.finder

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.trilleo.finder.model.Found
import net.trilleo.finder.model.PlaceCommands
import net.trilleo.finder.model.PlaceKind
import net.trilleo.skyblock.Sidebar
import net.trilleo.skyblock.item.ItemType

/**
 * Takes items out of the sacks with Hypixel's `/getfromsacks`, without opening them.
 *
 * One command for each press of a button, and never one without a press. Presses that come faster than Hypixel accepts
 * the command wait their turn.
 *
 * Hypixel answers in chat, which can't be read behind the search screen, so [status] repeats the answer there.
 */
object SackWithdrawal {

    private class Request(val id: String, val name: String, val amount: Int)

    private val queue = ArrayDeque<Request>()
    private var ticksUntilNext = 0
    private var ticksUnanswered = 0
    private var asked: Request? = null
    private var ticksShown = 0

    /** What became of the last request, for a few seconds. */
    var status: Component? = null
        private set

    /** The id to ask for, or null for something that can't be taken out this way. Runes only leave by hand. */
    fun idOf(found: Found): String? =
        found.face.id?.takeIf { found.place.key.kind == PlaceKind.SACK && it != RUNE }?.let(ItemType::commandId)

    /** Whether some of the item with this id has been asked for and has not come yet. */
    fun isWaiting(id: String): Boolean = asked?.id == id || queue.any { it.id == id }

    fun take(found: Found, amount: Int) {
        val id = idOf(found) ?: return
        if (!Sidebar.onSkyblock) return show(Component.translatable("hex.find.go.not_skyblock"))
        if (amount <= 0) return show(Component.translatable("hex.find.take.no_room"))
        if (queue.size >= MOST_QUEUED) return
        queue += Request(id, found.face.name, amount)
        show(Component.translatable("hex.find.take.asked", PlaceNames.number(amount.toLong()), found.face.name))
    }

    fun tick(client: Minecraft) {
        if (status != null && --ticksShown <= 0) status = null
        asked?.let {
            if (++ticksUnanswered >= ANSWER_TICKS) {
                asked = null
                show(Component.translatable("hex.find.take.unanswered", it.name))
            }
        }
        if (--ticksUntilNext > 0) return
        val request = queue.removeFirstOrNull() ?: return
        val connection = client.player?.connection ?: return reset()
        connection.sendCommand(PlaceCommands.fromSacks(request.id, request.amount))
        asked = request
        ticksUnanswered = 0
        ticksUntilNext = GAP_TICKS
    }

    fun onMoved(name: String, amount: Int) {
        asked = null
        show(Component.translatable("hex.find.take.moved", PlaceNames.number(amount.toLong()), name))
    }

    fun onNoneLeft(name: String) {
        asked = null
        show(Component.translatable("hex.find.take.none_left", name))
    }

    fun reset() {
        queue.clear()
        asked = null
        status = null
    }

    private fun show(text: Component) {
        status = text
        ticksShown = SHOWN_TICKS
    }

    private const val RUNE = "RUNE"
    private const val MOST_QUEUED = 10

    /** Hypixel turns down a second one within about a second and a half. */
    private const val GAP_TICKS = 35
    private const val ANSWER_TICKS = 60
    private const val SHOWN_TICKS = 100
}

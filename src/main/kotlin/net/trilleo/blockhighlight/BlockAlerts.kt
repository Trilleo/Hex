package net.trilleo.blockhighlight

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player
import net.trilleo.blockhighlight.cluster.Cluster
import net.trilleo.blockhighlight.cluster.DotAim
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.reminder.ReminderActions

/**
 * Tells the player when a block that a rule looks for appears nearby, such as Titanium in the Mithril they are mining.
 *
 * Only for blocks that change while the player is there: whatever is in a chunk when it arrives was there before, and an
 * alert for it would go off at every warp. What the actions do is up to [ReminderActions], as it is for every other alert.
 */
object BlockAlerts {

    /** @property since when it appeared, in ticks. */
    private class Newcomer(val rule: BlockRule, val since: Long)

    /** Blocks that appeared and have not been in sight yet. */
    private val waiting = Long2ObjectOpenHashMap<Newcomer>()

    /** Matches that were there a moment ago. */
    private val gone = Long2ObjectOpenHashMap<Newcomer>()

    /** Rule id to the time until which it stays quiet, in milliseconds. */
    private val quietUntil = HashMap<String, Long>()

    private var tick = 0L

    /** Forgets every block, but not how long each rule stays quiet: a warp should not make one announce itself again. */
    fun clear() {
        waiting.clear()
        gone.clear()
    }

    /**
     * The block at [pos] became a match for [rule], and is not yet counted as one.
     *
     * Not news when it touches one that is, or just was, a match: mining into a vein keeps uncovering more of it, and a block
     * the server puts back after a mistaken break was never away.
     */
    fun appeared(rule: BlockRule, pos: Long) {
        if (!rule.notify || waiting.size >= MOST) return
        val x = BlockPos.getX(pos)
        val y = BlockPos.getY(pos)
        val z = BlockPos.getZ(pos)
        for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) {
            val near = BlockPos.asLong(x + dx, y + dy, z + dz)
            if (BlockScanner.hitAt(near) === rule || gone.get(near)?.rule === rule) return
        }
        waiting.put(pos, Newcomer(rule, tick))
    }

    fun vanished(rule: BlockRule, pos: Long) {
        waiting.remove(pos)
        if (rule.notify) gone.put(pos, Newcomer(rule, tick))
    }

    fun tick(client: Minecraft, level: ClientLevel, player: Player) {
        tick++
        if (!gone.isEmpty() && tick % CHECK_TICKS == 0L) gone.values.removeIf { tick - it.since > GONE_TICKS }
        if (waiting.isEmpty() || tick % CHECK_TICKS != 0L) return

        val eye = player.eyePosition
        val entries = waiting.long2ObjectEntrySet().iterator()
        while (entries.hasNext()) {
            val entry = entries.next()
            val pos = entry.longKey
            val rule = entry.value.rule
            val stale = tick - entry.value.since > WAIT_TICKS || !rule.notify || BlockScanner.hitAt(pos) !== rule
            if (stale) {
                entries.remove()
                continue
            }
            if (Cluster.distanceSqr(pos, eye.x, eye.y, eye.z) > rule.maxDistance * rule.maxDistance) continue
            // Hidden blocks are not talked about either, unless the rule shows them.
            if (!rule.seeThrough && DotAim.visibleSpot(level, player, eye, pos) == null) continue
            entries.remove()
            announce(client, rule)
        }
    }

    private fun announce(client: Minecraft, rule: BlockRule) {
        val now = System.currentTimeMillis()
        if (now < (quietUntil[rule.id] ?: 0L)) return
        quietUntil[rule.id] = now + (rule.cooldownSeconds * 1000).toLong()
        run(client, rule)
    }

    /** Runs the actions of [rule] now, cooldown or not. For the editor's **Test** button. */
    fun run(client: Minecraft, rule: BlockRule) = ReminderActions.run(
        client,
        rule.actions,
        rule.notifyText.ifBlank { rule.name },
        ReminderActions.subtitleOf(rule.actions),
    )

    /** How long a new block can take to come into sight, and still be news. */
    private const val WAIT_TICKS = 30 * 20L

    /** How long a match that went away is remembered. More than the server ever takes to answer a break. */
    private const val GONE_TICKS = 3 * 20L
    private const val CHECK_TICKS = 5L
    private const val MOST = 256
}

package net.trilleo.blockprotect

import net.trilleo.blockprotect.model.ProtectRule
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.item.ItemIdentity

/**
 * Decides whether one attempt to start breaking a block goes ahead, and holds the lock-on state between them.
 *
 * Kept free of Minecraft types so it can be unit tested: [BlockProtectFeature] reads the world, the hand and the
 * attack key, and hands this plain strings.
 *
 * **Lock-on.** The first block the player starts breaking after pressing attack fixes the *kind* of block this
 * press may break; [kindOf] maps a block id to that kind, so the six Mithril blocks or a gemstone's glass and
 * pane count as one. Every later block of another kind is refused until attack is released ([release]). A block
 * a rule refused never sets the lock — otherwise sweeping across a protected block first would lock the player
 * onto the very thing they were protecting.
 */
class ProtectDecision(private val kindOf: (String) -> String = { it }) {

    /** The kind the current attack press is locked to, or null when nothing is locked. */
    var locked: String? = null
        private set

    /** Why an attempt was refused, for tests and logging. */
    enum class Verdict { ALLOW, RULE, LOCK }

    fun decide(
        blockId: String,
        rules: List<ProtectRule>,
        here: Here,
        held: ItemIdentity?,
        lockOn: Boolean,
    ): Verdict {
        if (rules.any { it.protects(blockId, here, held) }) return Verdict.RULE
        if (!lockOn) return Verdict.ALLOW
        val kind = kindOf(blockId)
        val current = locked
        if (current == null) {
            locked = kind
            return Verdict.ALLOW
        }
        return if (current == kind) Verdict.ALLOW else Verdict.LOCK
    }

    /** Attack was released (or the world changed): the next press locks afresh. */
    fun release() {
        locked = null
    }
}

package net.trilleo.blockprotect

import net.trilleo.blockprotect.ProtectDecision.Verdict
import net.trilleo.blockprotect.model.HeldIdentity
import net.trilleo.blockprotect.model.ProtectRule
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/**
 * Whether a break goes ahead: rules by block, island and held item, and lock-on mining's per-press kind lock.
 */
class ProtectDecisionTest {

    private val stem = "minecraft:melon_stem"
    private val melon = "minecraft:melon"
    private val hoe = HeldIdentity(null, "minecraft:diamond_hoe")
    private val dicer = HeldIdentity("MELON_DICER", "minecraft:diamond_axe")

    private fun rule(block: String, island: String = "", vararg held: String) = ProtectRule().apply {
        blocks = mutableListOf(block)
        this.island = island
        heldItems = held.toMutableList()
        normalizeBlocks()
        normalizeHeldItems()
    }

    @Test
    fun `a rule refuses its block and allows others`() {
        val d = ProtectDecision()
        val rules = listOf(rule(stem))
        assertEquals(Verdict.RULE, d.decide(stem, rules, null, HeldIdentity.EMPTY, lockOn = false))
        assertEquals(Verdict.ALLOW, d.decide(melon, rules, null, HeldIdentity.EMPTY, lockOn = false))
    }

    @Test
    fun `a disabled rule protects nothing`() {
        val r = rule(stem).apply { enabled = false }
        assertEquals(Verdict.ALLOW, ProtectDecision().decide(stem, listOf(r), null, HeldIdentity.EMPTY, false))
    }

    @Test
    fun `an island-scoped rule only works on that island`() {
        val rules = listOf(rule(stem, island = "garden"))
        val d = ProtectDecision()
        assertEquals(Verdict.RULE, d.decide(stem, rules, "garden", HeldIdentity.EMPTY, false))
        assertEquals(Verdict.ALLOW, d.decide(stem, rules, "hub", HeldIdentity.EMPTY, false))
        assertEquals(Verdict.ALLOW, d.decide(stem, rules, null, HeldIdentity.EMPTY, false))
    }

    @Test
    fun `the held-item filter matches Skyblock and vanilla ids in any case`() {
        val rules = listOf(rule(stem, "", "melon_dicer", "Minecraft:Diamond_Hoe"))
        assertEquals(listOf("MELON_DICER", "minecraft:diamond_hoe"), rules[0].heldItems)
        val d = ProtectDecision()
        assertEquals(Verdict.RULE, d.decide(stem, rules, null, dicer, false))
        assertEquals(Verdict.RULE, d.decide(stem, rules, null, hoe, false))
        assertEquals(Verdict.ALLOW, d.decide(stem, rules, null, HeldIdentity.EMPTY, false))
    }

    @Test
    fun `lock-on refuses a different kind until release`() {
        val d = ProtectDecision()
        assertEquals(Verdict.ALLOW, d.decide(melon, emptyList(), null, HeldIdentity.EMPTY, lockOn = true))
        assertEquals(Verdict.ALLOW, d.decide(melon, emptyList(), null, HeldIdentity.EMPTY, lockOn = true))
        assertEquals(Verdict.LOCK, d.decide(stem, emptyList(), null, HeldIdentity.EMPTY, lockOn = true))
        d.release()
        assertEquals(Verdict.ALLOW, d.decide(stem, emptyList(), null, HeldIdentity.EMPTY, lockOn = true))
    }

    @Test
    fun `lock-on treats blocks of one kind as the same`() {
        val d = ProtectDecision { if (it.endsWith("_wool")) "mithril" else it }
        assertEquals(Verdict.ALLOW, d.decide("minecraft:gray_wool", emptyList(), null, HeldIdentity.EMPTY, true))
        assertEquals(Verdict.ALLOW, d.decide("minecraft:light_blue_wool", emptyList(), null, HeldIdentity.EMPTY, true))
        assertEquals(Verdict.LOCK, d.decide("minecraft:stone", emptyList(), null, HeldIdentity.EMPTY, true))
    }

    @Test
    fun `a block a rule refused never sets the lock`() {
        val d = ProtectDecision()
        val rules = listOf(rule(stem))
        assertEquals(Verdict.RULE, d.decide(stem, rules, null, HeldIdentity.EMPTY, lockOn = true))
        assertNull(d.locked)
        assertEquals(Verdict.ALLOW, d.decide(melon, rules, null, HeldIdentity.EMPTY, lockOn = true))
        assertEquals(melon, d.locked)
    }

    @Test
    fun `held text parses commas and spaces`() {
        assertEquals(listOf("MELON_DICER", "minecraft:diamond_hoe"), ProtectRule.parseHeld(" melon_dicer,, minecraft:diamond_hoe melon_dicer"))
    }
}

package net.trilleo.blockprotect

import net.trilleo.blockprotect.ProtectDecision.Verdict
import net.trilleo.blockprotect.model.ProtectRule
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.item.ItemIdentity
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/**
 * Whether a break goes ahead: rules by block, island and held item, and lock-on mining's per-press kind lock.
 */
class ProtectDecisionTest {

    private val stem = "minecraft:melon_stem"
    private val melon = "minecraft:melon"
    private val hoe = ItemIdentity(null, vanilla = "minecraft:diamond_hoe")
    private val dicer = ItemIdentity("MELON_DICER", vanilla = "minecraft:diamond_axe")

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
        assertEquals(Verdict.RULE, d.decide(stem, rules, Here.UNKNOWN, null, lockOn = false))
        assertEquals(Verdict.ALLOW, d.decide(melon, rules, Here.UNKNOWN, null, lockOn = false))
    }

    @Test
    fun `a disabled rule protects nothing`() {
        val r = rule(stem).apply { enabled = false }
        assertEquals(Verdict.ALLOW, ProtectDecision().decide(stem, listOf(r), Here.UNKNOWN, null, false))
    }

    @Test
    fun `an island-scoped rule only works on that island`() {
        val rules = listOf(rule(stem, island = "garden"))
        val d = ProtectDecision()
        assertEquals(Verdict.RULE, d.decide(stem, rules, Here.on("garden"), null, false))
        assertEquals(Verdict.ALLOW, d.decide(stem, rules, Here.on("hub"), null, false))
        assertEquals(Verdict.ALLOW, d.decide(stem, rules, Here.UNKNOWN, null, false))
    }

    @Test
    fun `the held-item filter matches Skyblock and vanilla ids in any case`() {
        val rules = listOf(rule(stem, "", "melon_dicer", "Minecraft:Diamond_Hoe"))
        assertEquals(listOf("MELON_DICER", "minecraft:diamond_hoe"), rules[0].heldItems)
        val d = ProtectDecision()
        assertEquals(Verdict.RULE, d.decide(stem, rules, Here.UNKNOWN, dicer, false))
        assertEquals(Verdict.RULE, d.decide(stem, rules, Here.UNKNOWN, hoe, false))
        assertEquals(Verdict.ALLOW, d.decide(stem, rules, Here.UNKNOWN, null, false))
    }

    @Test
    fun `lock-on refuses a different kind until release`() {
        val d = ProtectDecision()
        assertEquals(Verdict.ALLOW, d.decide(melon, emptyList(), Here.UNKNOWN, null, lockOn = true))
        assertEquals(Verdict.ALLOW, d.decide(melon, emptyList(), Here.UNKNOWN, null, lockOn = true))
        assertEquals(Verdict.LOCK, d.decide(stem, emptyList(), Here.UNKNOWN, null, lockOn = true))
        d.release()
        assertEquals(Verdict.ALLOW, d.decide(stem, emptyList(), Here.UNKNOWN, null, lockOn = true))
    }

    @Test
    fun `lock-on treats blocks of one kind as the same`() {
        val d = ProtectDecision { if (it.endsWith("_wool")) "mithril" else it }
        assertEquals(Verdict.ALLOW, d.decide("minecraft:gray_wool", emptyList(), Here.UNKNOWN, null, true))
        assertEquals(Verdict.ALLOW, d.decide("minecraft:light_blue_wool", emptyList(), Here.UNKNOWN, null, true))
        assertEquals(Verdict.LOCK, d.decide("minecraft:stone", emptyList(), Here.UNKNOWN, null, true))
    }

    @Test
    fun `a block a rule refused never sets the lock`() {
        val d = ProtectDecision()
        val rules = listOf(rule(stem))
        assertEquals(Verdict.RULE, d.decide(stem, rules, Here.UNKNOWN, null, lockOn = true))
        assertNull(d.locked)
        assertEquals(Verdict.ALLOW, d.decide(melon, rules, Here.UNKNOWN, null, lockOn = true))
        assertEquals(melon, d.locked)
    }

    @Test
    fun `a rule for an area works in that area only`() {
        val rules = listOf(rule(stem, island = "garden/plot 3"))
        val d = ProtectDecision()
        assertEquals(Verdict.RULE, d.decide(stem, rules, Here.on("garden", "plot 3"), null, false))
        assertEquals(Verdict.ALLOW, d.decide(stem, rules, Here.on("garden", "plot 4"), null, false))
    }

    @Test
    fun `a rule for one copy leaves every other copy alone`() {
        val uuid = "3f2a1b4c-0000-4000-8000-1234567890ab"
        val rules = listOf(rule(stem, "", "uuid:$uuid|Blessed Melon Dicer"))
        val d = ProtectDecision()
        assertEquals(Verdict.RULE, d.decide(stem, rules, Here.UNKNOWN, dicer.copy(uuid = uuid), false))
        assertEquals(Verdict.ALLOW, d.decide(stem, rules, Here.UNKNOWN, dicer, false))
    }
}

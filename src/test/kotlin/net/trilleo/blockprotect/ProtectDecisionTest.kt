package net.trilleo.blockprotect

import net.trilleo.blockprotect.ProtectDecision.Verdict
import net.trilleo.blockprotect.model.ProtectRule
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.item.ItemIdentity
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/**
 * Whether a break goes ahead: rules by block, island, held item and height, and lock-on mining's per-press kind lock.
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

    private val stone = "minecraft:stone"

    private fun ground(vararg blocks: String, island: String = "") = ProtectRule().apply {
        belowFeet = true
        this.blocks = blocks.toMutableList()
        this.island = island
        normalizeBlocks()
    }

    @Test
    fun `a ground rule without blocks refuses everything below the feet and nothing else`() {
        val rules = listOf(ground())
        val d = ProtectDecision()
        assertEquals(Verdict.RULE, d.decide(stone, rules, Here.UNKNOWN, null, lockOn = false, below = true))
        assertEquals(Verdict.RULE, d.decide(melon, rules, Here.UNKNOWN, null, lockOn = false, below = true))
        assertEquals(Verdict.ALLOW, d.decide(stone, rules, Here.UNKNOWN, null, lockOn = false, below = false))
    }

    @Test
    fun `a ground rule with blocks refuses only those below the feet`() {
        val rules = listOf(ground(stone))
        val d = ProtectDecision()
        assertEquals(Verdict.RULE, d.decide(stone, rules, Here.UNKNOWN, null, lockOn = false, below = true))
        assertEquals(Verdict.ALLOW, d.decide(melon, rules, Here.UNKNOWN, null, lockOn = false, below = true))
        assertEquals(Verdict.ALLOW, d.decide(stone, rules, Here.UNKNOWN, null, lockOn = false, below = false))
    }

    @Test
    fun `a ground rule keeps to its location, its held items and its switch`() {
        val d = ProtectDecision()
        val hollows = listOf(ground(island = "crystal hollows"))
        assertEquals(Verdict.RULE, d.decide(stone, hollows, Here.on("crystal hollows"), null, false, below = true))
        assertEquals(Verdict.ALLOW, d.decide(stone, hollows, Here.on("hub"), null, false, below = true))

        val holding = listOf(ground().apply { heldItems = mutableListOf("MELON_DICER") })
        assertEquals(Verdict.RULE, d.decide(stone, holding, Here.UNKNOWN, dicer, false, below = true))
        assertEquals(Verdict.ALLOW, d.decide(stone, holding, Here.UNKNOWN, hoe, false, below = true))

        val off = listOf(ground().apply { enabled = false })
        assertEquals(Verdict.ALLOW, d.decide(stone, off, Here.UNKNOWN, null, false, below = true))
    }

    @Test
    fun `an ordinary rule without blocks still protects nothing`() {
        val rules = listOf(ProtectRule())
        assertEquals(Verdict.ALLOW, ProtectDecision().decide(stone, rules, Here.UNKNOWN, null, false, below = true))
    }

    @Test
    fun `ground that was refused never sets the lock`() {
        val d = ProtectDecision()
        val rules = listOf(ground())
        assertEquals(Verdict.RULE, d.decide(stone, rules, Here.UNKNOWN, null, lockOn = true, below = true))
        assertNull(d.locked)
        assertEquals(Verdict.ALLOW, d.decide(melon, rules, Here.UNKNOWN, null, lockOn = true, below = false))
    }

    @Test
    fun `a break under way is stopped by ground rules only, and leaves the lock alone`() {
        val d = ProtectDecision()
        assertEquals(Verdict.ALLOW, d.decide(stone, emptyList(), Here.UNKNOWN, null, lockOn = true))
        assertTrue(d.refusesGround(stone, listOf(ground()), Here.UNKNOWN, null))
        assertFalse(d.refusesGround(stone, listOf(rule(stone)), Here.UNKNOWN, null))
        assertEquals(stone, d.locked)
    }

    @Test
    fun `the floor is below the feet and what stands on it is not`() {
        assertTrue(ProtectDecision.isBelowFeet(63, 1.0, 64.0))
        assertTrue(ProtectDecision.isBelowFeet(60, 1.0, 64.0))
        assertFalse(ProtectDecision.isBelowFeet(64, 1.0, 64.0))
        assertFalse(ProtectDecision.isBelowFeet(65, 1.0, 64.0))
        // A carpet beside the player lies on the floor, and is not part of it.
        assertFalse(ProtectDecision.isBelowFeet(64, 0.0625, 64.0))
    }

    @Test
    fun `standing on a low block protects it but not the full block beside it`() {
        // A slab, then soul sand.
        assertTrue(ProtectDecision.isBelowFeet(64, 0.5, 64.5))
        assertFalse(ProtectDecision.isBelowFeet(64, 1.0, 64.5))
        assertTrue(ProtectDecision.isBelowFeet(63, 0.875, 63.875))
        assertFalse(ProtectDecision.isBelowFeet(63, 1.0, 63.875))
    }

    @Test
    fun `a fence in the floor counts as part of it`() {
        assertTrue(ProtectDecision.isBelowFeet(63, 1.5, 64.0))
    }

    @Test
    fun `jumping leaves the block ahead breakable until the feet clear it`() {
        assertFalse(ProtectDecision.isBelowFeet(64, 1.0, 64.42))
        assertTrue(ProtectDecision.isBelowFeet(64, 1.0, 65.0))
    }

    @Test
    fun `the ground preset covers every block below the feet in the Crystal Hollows`() {
        val preset = BlockProtectPresets.byKey("ground")
        assertNotNull(preset)
        assertTrue(preset!!.belowFeet)
        assertTrue(preset.blocks.isEmpty())
        assertEquals("crystal hollows", preset.island)
        assertTrue(BlockProtectPresets.all.filter { it.key != "ground" }.none { it.belowFeet || it.island.isNotEmpty() })
    }
}

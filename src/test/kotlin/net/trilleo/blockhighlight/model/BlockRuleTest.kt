package net.trilleo.blockhighlight.model

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/**
 * The block list a rule holds, as the scanner and the picker read it.
 *
 * The property worth pinning down is that one block is always spelled one way: the picker toggles a block by
 * comparing ids, and the scanner's signature hashes the list, so `Gray_Wool`, `gray_wool` and
 * `minecraft:gray_wool` stored side by side would be three entries that each look unselected to the other.
 */
class BlockRuleTest {

    @Test
    fun `ids are folded, namespaced, de-duplicated and sorted`() {
        val rule = BlockRule().apply {
            blocks = mutableListOf(" Minecraft:Gray_Wool ", "gray_wool", "minecraft:cyan_terracotta", "", "  ")
        }
        rule.normalizeBlocks()
        assertEquals(listOf("minecraft:cyan_terracotta", "minecraft:gray_wool"), rule.blocks)
    }

    @Test
    fun `a modded namespace is kept`() {
        val rule = BlockRule().apply { blocks = mutableListOf("othermod:shiny_ore") }
        rule.normalizeBlocks()
        assertEquals(listOf("othermod:shiny_ore"), rule.blocks)
    }

    @Test
    fun `the summary names a single block and counts several`() {
        val one = BlockRule().apply { blocks = mutableListOf("minecraft:polished_diorite") }
        assertTrue(one.summary().startsWith("polished_diorite — any island"))

        val many = BlockRule().apply {
            blocks = mutableListOf("minecraft:a", "minecraft:b")
            island = "dwarven mines"
        }
        assertTrue(many.summary().startsWith("2 blocks — dwarven mines"))
    }

    @Test
    fun `the summary says when a rule is x-ray`() {
        val rule = BlockRule().apply { blocks = mutableListOf("minecraft:chest"); seeThrough = true }
        assertTrue(rule.summary().endsWith("x-ray"))
        rule.seeThrough = false
        assertFalse(rule.summary().contains("x-ray"))
    }
}

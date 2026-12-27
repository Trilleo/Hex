package net.trilleo.blockhighlight

import net.trilleo.blockprotect.BlockProtectPresets
import net.trilleo.repo.LiveMaterial
import net.trilleo.repo.RepoFixtures
import net.trilleo.skyblock.Here
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** The presets with live materials in them, and what lock-on mining makes of the result. */
class BlockPresetsTest {
    private val merged = BlockPresets.merge(RepoFixtures.data.materials)
    private fun preset(key: String) = merged.single { it.key == key }

    @Test
    fun `without live data the presets are the ones that ship`() {
        assertEquals(BlockPresets.bundled.map { it.key to it.blocks }, BlockPresets.merge(emptyList()).map { it.key to it.blocks })
        assertEquals(BlockPresets.bundled.size, BlockPresets.bundled.map { it.key }.toSet().size)
    }

    @Test
    fun `a known material takes the live blocks and islands and keeps its colour`() {
        assertEquals("dwarven mines, glacite mineshafts", preset("mithril").island)
        assertEquals(listOf("minecraft:gray_wool", "minecraft:prismarine"), preset("mithril").blocks)
        assertEquals("dwarven mines", preset("peridot").island, "not the mineshafts it ships with")
        assertEquals(BlockPresets.bundled.single { it.key == "mithril" }.color, preset("mithril").color)
        assertEquals(BlockPresets.bundled.single { it.key == "ruby" }.island, preset("ruby").island, "not in the live data")
    }

    @Test
    fun `a new material becomes a preset`() {
        assertEquals(BlockPresets.Group.MINING, preset("split").group)
        assertEquals("", preset("split").color, "the tab's default")
        assertEquals(BlockPresets.bundled.size + 1, merged.size)
    }

    @Test
    fun `a block is of the kind it is where the player is`() {
        val materials = listOf(
            LiveMaterial("mithril", "Mithril", LiveMaterial.Group.MINING, listOf("minecraft:gray_wool"), listOf("dwarven mines")),
            LiveMaterial("hardstone", "Hard Stone", LiveMaterial.Group.MINING, listOf("minecraft:gray_wool", "minecraft:stone"), listOf("crystal hollows")),
        )
        val presets = BlockPresets.merge(materials)
        fun kinds(island: String?) = BlockProtectPresets.kindsOn(Here.on(island), presets)
        assertEquals("preset:mithril", kinds("dwarven mines")["minecraft:gray_wool"])
        assertEquals("preset:hardstone", kinds("crystal hollows")["minecraft:gray_wool"])
        assertEquals("preset:hardstone", kinds("crystal hollows")["minecraft:stone"])
        assertNull(kinds("private island")["minecraft:stone"], "plain stone is only stone")
        assertEquals("preset:mithril", kinds(null)["minecraft:gray_wool"], "as it always was")
    }

    @Test
    fun `without live data every block is of the kind it always was`() {
        val always = buildMap {
            BlockPresets.bundled.forEach { preset -> preset.blocks.forEach { putIfAbsent(it, "preset:${preset.key}") } }
        }
        for (island in listOf(null, "", "dwarven mines", "crystal hollows", "hub")) {
            assertEquals(always, BlockProtectPresets.kindsOn(Here.on(island), BlockPresets.bundled), "$island")
        }
    }
}

package net.trilleo.repo

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** What is made of the repositories' files, including the ones that are not what they should be. */
class RepoParserTest {
    private val data = RepoFixtures.data

    private fun warp(name: String): LiveWarp = data.warps.single { name in it.names }

    @Test
    fun `islands go by the name the game shows, with the other source filling in`() {
        val names = data.islands.associate { it.mode to it.name }
        assertEquals("golemforge", names["mining_1"])
        assertEquals("spider's den", names["combat_1"])
        assertEquals("glacite mineshafts", names["mineshaft"], "only NEU has this one")
        assertFalse("garden guest" in names.values, "nobody is on an island without a mode")
    }

    @Test
    fun `an island has the areas of every graph it is kept in`() {
        fun areas(name: String) = data.islands.first { it.name == name }.areas.map { it.name to it.small }
        assertEquals(listOf("Village" to false, "Graveyard" to false, "Bank" to true), areas("hub"), "without the name that could not be stored")
        assertEquals(setOf("Royal Mines", "The Forge", "Glacite Tunnels"), areas("dwarven mines").map { it.first }.toSet())
        assertEquals(3, areas("dwarven mines").size)
    }

    @Test
    fun `a broken graph costs its own areas only`() {
        assertEquals(emptyList<LiveArea>(), data.islands.first { it.name == "critter safari" }.areas)
    }

    @Test
    fun `a warp is only a warp if it is on the list of them`() {
        assertEquals(listOf("forge"), warp("forge").names, "/warpforge is a command of its own")
        assertFalse("crystal_nucleus" in data.warpNames)
        assertFalse("not a warp" in data.warpNames)
        assertTrue("nest" in data.warpNames)
    }

    @Test
    fun `the way onto an island is told from a spot on it`() {
        assertEquals("golemforge", warp("gold").names.first(), "its own name goes first")
        assertTrue(warp("gold").arrival)
        assertTrue(warp("hub").arrival)
        assertFalse(warp("forge").arrival)
        assertEquals("dwarven mines", warp("forge").island)
        // No location says where /warp safari goes, but it is spelled like an island.
        assertTrue(warp("safari").arrival)
        assertEquals("critter safari", warp("safari").island)
    }

    @Test
    fun `without the better list of warps there is still the other`() {
        val neu = RepoParser.parse(mapOf(RepoSource.NEU to RepoFixtures.snapshot(RepoFixtures.neu)))
        assertTrue("dmines" in neu.warpNames)
        assertEquals("dwarven mines", neu.warps.single { "mines" in it.names }.island)
    }

    @Test
    fun `items keep what they are and lose their decoration`() {
        val items = data.items
        assertEquals("SWORD", items["hyperion"]!!.category)
        assertEquals("legendary", items["HYPERION"]!!.rarity)
        assertEquals("Golden Dragon", items["GOLDEN_DRAGON;4"]!!.name)
        assertEquals("Rough Ruby Gemstone", items["ROUGH_RUBY_GEM"]!!.name)
        assertEquals("", items["ODD_THING"]!!.category, "a line of lore that is not a rarity says nothing")
        assertNull(items["BROKEN"])
        assertNull(items["WORSE"])
    }

    @Test
    fun `the kind line is read in every form it comes in`() {
        assertEquals("legendary" to "SWORD", RepoParser.kind("LEGENDARY DUNGEON SWORD"))
        assertEquals("mythic" to "FISHING ROD", RepoParser.kind("a SHINY MYTHIC FISHING ROD a"))
        assertEquals("very special" to "", RepoParser.kind("VERY SPECIAL"))
        assertEquals("rare" to "DUNGEON ITEM", RepoParser.kind("RARE DUNGEON ITEM"))
        assertEquals("" to "", RepoParser.kind("Click to open!"))
    }

    @Test
    fun `mobs and NPCs filed as items are neither items nor lost`() {
        assertNull(data.items["ZOMBIE_MONSTER"])
        assertTrue(data.entities.containsAll(listOf("Bladesoul Fan", "Crypt Ghoul", "Lord Jawbus")))
    }

    @Test
    fun `a link that leads anywhere but a wiki is dropped`() {
        assertEquals("https://wiki.hypixel.net/Hyperion", data.items["HYPERION"]!!.wiki)
        assertNull(data.items["TREECAPITATOR_AXE"]!!.wiki)
    }

    @Test
    fun `items are found by name, by id and by initials`() {
        fun first(typed: String) = data.items.search(typed, 5).firstOrNull()?.id
        assertEquals("WISE_WITHER_CHESTPLATE", first("storms chest"))
        assertEquals("ASPECT_OF_THE_VOID", first("aotv"))
        assertEquals("HYPERION", first("hyper"))
        assertEquals("HYPERION", first("HYPERION"))
        assertNull(first("nothing like it"))
        assertNull(first("  "))
    }

    @Test
    fun `several words are found in any order, and a slip of the finger is forgiven`() {
        fun first(typed: String) = data.items.search(typed, 5).firstOrNull()?.id
        assertEquals("ASPECT_OF_THE_VOID", first("void aspect"))
        assertEquals("WISE_WITHER_CHESTPLATE", first("storm chest"))
        assertEquals("HYPERION", first("hyperoin"))
        assertEquals(null, first("zzzzzz"))
    }

    @Test
    fun `a search only counts what it may keep`() {
        assertEquals(listOf("COAL"), data.items.search("coal", 1) { it.id == "COAL" }.map { it.id })
        assertEquals(emptyList<String>(), data.items.search("coal", 5) { false }.map { it.id })
    }

    @Test
    fun `what the commands take is spelled the way they take it`() {
        assertTrue("INK_SACK:4" in data.sackItems, "NEU writes this with a dash")
        assertFalse("lower case" in data.sackItems)
        assertEquals(1, data.sackItems.count { it == "COAL" })
        assertEquals(listOf("ASPECT_OF_THE_VOID", "HYPERION"), data.recipes, "a pet's id is not one /viewrecipe knows")
        assertEquals(listOf("kat", "mismyla"), data.contacts)
    }

    @Test
    fun `a shard and an attribute of the same name are kept apart`() {
        assertEquals("SHARD_STARBORN", data.shards.byName("Starborn"))
        assertEquals("SHARD_SUN_FISH", data.shards.byAttribute("Starborn"))
        assertNull(data.shards.byName("Trick"), "that is not an item id")
    }

    @Test
    fun `a material is only listed where all of its blocks mean it`() {
        val materials = data.materials.associateBy { it.key }
        val mithril = materials.getValue("mithril")
        assertEquals(listOf("dwarven mines", "glacite mineshafts"), mithril.islands)
        assertEquals(listOf("minecraft:gray_wool", "minecraft:prismarine"), mithril.blocks)
        assertEquals("Peridot", materials.getValue("peridot").name)
        assertEquals(LiveMaterial.Group.GEMSTONES, materials.getValue("peridot").group)
        // No island has all of these, so it is the one with most of them.
        assertEquals(listOf("dwarven mines"), materials.getValue("split").islands)
        assertEquals(listOf("minecraft:dirt", "minecraft:sand"), materials.getValue("split").blocks)
        assertFalse("nowhere" in materials, "everywhere would be the wrong thing to make of an unknown island")
    }

    @Test
    fun `a file that has changed shape costs only what it held`() {
        val broken = RepoFixtures.neu + (RepoSource.SHARDS to RepoFixtures.json("""{"shards": []}""")) +
                (RepoSource.SACKS to RepoFixtures.json("""{"sacks": {"One": {"contents": ["COAL"]}}}""")) - RepoSource.BESTIARY
        val data = RepoParser.parse(
            mapOf(RepoSource.SKYHANNI to RepoFixtures.snapshot(RepoFixtures.skyhanni), RepoSource.NEU to RepoFixtures.snapshot(broken)),
        )
        assertEquals(0, data.shards.size)
        assertEquals(emptyList<String>(), data.sackItems, "one item is a broken list, not a short one")
        assertEquals(RepoFixtures.data.warpNames, data.warpNames)
        assertEquals(RepoFixtures.data.items.size, data.items.size)
        assertTrue(listOf("shards", "sacks", "bestiary").all { file -> data.problems.any { file in it } }, "${data.problems}")
    }

    @Test
    fun `nothing at all is no trouble`() {
        val nothing = RepoParser.parse(emptyMap())
        assertEquals(emptyList<String>(), nothing.problems)
        assertEquals(0, nothing.items.size)
        val empty = RepoParser.parse(RepoSource.entries.associateWith { RepoFixtures.snapshot(emptyMap()) })
        assertEquals(emptyList<LiveWarp>(), empty.warps)
        assertTrue(empty.problems.isNotEmpty())
    }
}

package net.trilleo.repo

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.*

/** What is kept of an item file, and what is made of it. */
class SlimItemTest {

    private fun slim(item: String): JsonObject = JsonParser.parseString(String(SlimItem.cut(item.toByteArray()))).asJsonObject

    /** The items of these files, as they come out at the other end. */
    private fun data(vararg items: String): SkyblockData = RepoParser.parse(
        mapOf(RepoSource.NEU to RepoSnapshot("c", items.withIndex().associate { (i, item) -> "items/$i.json" to SlimItem.cut(item.toByteArray()) })),
    )

    private fun craft(slots: String) = """{"type": "crafting", $slots}"""

    @Test
    fun `an item is cut down to what is read out of it`() {
        val sword = slim(
            """{"internalname": "HYPERION", "displayname": "§6Hyperion", "itemid": "minecraft:iron_sword", "damage": 0,
                "nbttag": "{ItemModel:\"minecraft:iron_sword\",ench:[],Unbreakable:1b}", "crafttext": "Requires: Withers III",
                "lore": ["§7Damage", "§6§lLEGENDARY DUNGEON SWORD"], "info": ["https://a.example", "https://b.example"]}""",
        )
        assertEquals(
            """{"id":"HYPERION","name":"Hyperion","type":"LEGENDARY DUNGEON SWORD","lore":["§7Damage","§6§lLEGENDARY DUNGEON SWORD"],""" +
                    """"wiki":"https://a.example","needs":"Withers III","look":{"item":"minecraft:iron_sword","model":"minecraft:iron_sword","glint":true}}""",
            sword.toString(),
        )
        val book = slim(
            """{"internalname": "SHARPNESS;6", "displayname": "§fEnchanted Book",
                "lore": ["§8Combinable in Anvil", "", "§9Sharpness VI", "§7More damage"]}""",
        )
        assertEquals("Sharpness VI", book["name"].asString)
        assertFalse(book.has("crafted"))
        assertEquals("{}", slim("this is not json").toString())
    }

    @Test
    fun `only something craftable counts as crafted`() {
        assertTrue(slim("""{"internalname": "A", "displayname": "A", "recipes": [${craft(""""A1": "B:1"""")}]}""").has("crafted"))
        assertTrue(slim("""{"internalname": "A", "displayname": "A", "recipe": {"A1": "B:1"}}""").has("crafted"))
        assertFalse(slim("""{"internalname": "A", "displayname": "A", "recipes": [{"type": "npc_shop", "cost": ["B:1"], "result": "C:1"}]}""").has("crafted"))
    }

    @Test
    fun `a head keeps its skin, and nothing else of its nbt`() {
        val hash = "ab".repeat(32)
        val skin = Base64.getEncoder().encodeToString("""{"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/$hash"}}}""".toByteArray())
        val data = data(
            """{"internalname": "H", "displayname": "H", "itemid": "minecraft:skull", "damage": 3, "lore": ["§9§lRARE"],
                "nbttag": "{SkullOwner:{Properties:{textures:[0:{Signature:\"xx\",Value:\"$skin\"}]}}}"}""",
            """{"internalname": "L", "displayname": "L", "itemid": "minecraft:leather_boots", "nbttag": "{display:{color:1710618,Name:\"x\"}}"}""",
        )
        assertEquals(ItemLook("minecraft:skull", 3, skin = hash), data.items["H"]!!.look)
        assertEquals(1710618, data.items["L"]!!.look!!.color)
        assertEquals("RARE", data.items["H"]!!.kind)
    }

    @Test
    fun `both ways to write a crafting recipe are read, once`() {
        val book = data(
            """{"internalname": "OLD", "displayname": "Old", "recipe": {"A1": "COAL:32", "A2": "COAL:32.0", "B2": "STICK", "C3": ""},
                "recipes": [${craft(""""A1": "COAL:32", "A2": "COAL:32.0", "B2": "STICK", "C3": """"")}]}""",
            """{"internalname": "NEW", "displayname": "New", "recipes": [${craft(""""C3": "INK_SACK-4:2", "count": 9""")}, {"type": "drops"}]}""",
        ).book
        val old = book.of("OLD").single()
        assertEquals(LiveRecipe.Kind.CRAFT, old.kind)
        assertEquals(listOf(Ingredient("COAL", 32), Ingredient("COAL", 32), null, null, Ingredient("STICK", 1), null, null, null, null), old.slots)
        assertEquals(listOf(Ingredient("COAL", 64), Ingredient("STICK", 1)), old.inputs)
        assertEquals(9, book.of("NEW").single().count)
    }

    @Test
    fun `the other ways to get an item are read too`() {
        val book = data(
            """{"internalname": "PLATE", "displayname": "Plate", "recipes": [{"type": "forge", "inputs": ["ORE:160.0", "DRILL;1"], "count": 2, "duration": 3600}]}""",
            """{"internalname": "BEE;2", "displayname": "§7[Lvl {LVL}] §9Bee", "lore": ["§9§lRARE PET"],
                "recipes": [{"type": "katgrade", "coins": 5000, "time": 60, "input": "BEE;1", "output": "BEE;2", "items": ["ORE:8"]}]}""",
            """{"internalname": "SMITH_NPC", "displayname": "§9Smith (NPC)", "recipes": [
                {"type": "npc_shop", "cost": ["SKYBLOCK_COIN:4.5"], "result": "ORE:5"}, {"type": "npc_shop", "cost": ["ORE:1"], "result": "BEE;1"}]}""",
            """{"internalname": "GEM", "displayname": "Gem", "recipes": [{"type": "trade", "cost": "LOG-1", "min": 65, "max": 76, "result": "GEM"}]}""",
        ).book
        val forge = book.of("PLATE").single()
        assertEquals(listOf(2L, 3600L), listOf(forge.count, forge.seconds))
        assertEquals(Ingredient("DRILL;1", 1), forge.slots[1], "the number after the ; is not an amount")

        val kat = book.of("BEE;2").single()
        assertEquals(listOf(Ingredient("BEE;1", 1), Ingredient("ORE", 8), Ingredient(Ingredient.COINS, 5000)), kat.inputs)
        assertNull(kat.menu, "/viewrecipe doesn't know what Kat does")

        val shop = book.of("ORE").single()
        assertEquals("Smith", shop.seller)
        assertEquals(5, shop.count)
        assertEquals(5, shop.inputs.single().amount, "half a coin can't be paid")
        assertEquals("Smith", book.of("BEE;1").single().seller)
        assertEquals(76, book.of("GEM").single().inputs.single().amount)
    }

    @Test
    fun `a recipe is opened by the name the command knows it under`() {
        fun menu(id: String, item: String = "minecraft:stone", type: String = "RARE", extra: String = "") = data(
            """{"internalname": "$id", "displayname": "X", "itemid": "$item", "lore": ["$type"], "recipes": [${craft(""""A1": "COAL:1"$extra""")}]}""",
        ).book.of(id).single().menu
        assertEquals("HYPERION", menu("HYPERION"))
        assertEquals("INK_SACK:4", menu("INK_SACK-4"))
        assertEquals("ENCHANTED_BOOK_LIFE_STEAL_2", menu("LIFE_STEAL;2", "minecraft:enchanted_book"))
        assertEquals("ULTIMATE_WISE", menu("ULTIMATE_WISE;1", "minecraft:enchanted_book"))
        assertEquals("BEE", menu("BEE;2", type = "RARE PET"))
        assertEquals("MUSIC_RUNE", menu("MUSIC_RUNE;1"))
        assertEquals("MUSHROOM_COW", menu("MOOSHROOM_COW;0", type = "COMMON PET", extra = """, "overrideRecipeId": "MUSHROOM_COW""""))
        assertNull(menu("ODD;1"))
    }

    @Test
    fun `a recipe with an id that is none is dropped, and costs nothing else`() {
        val data = data(
            """{"internalname": "A", "displayname": "Ay", "recipes": [${craft(""""A1": "rm -rf:1"""")}, ${craft(""""A1": 5, "count": {}""")}, ${craft(""""A1": "B:1"""")}]}""",
        )
        assertEquals(1, data.book.of("A").size)
        assertEquals("Ay", data.items["A"]!!.name)
    }
}

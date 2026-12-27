package net.trilleo.skyblock.item

import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.TagParser
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Which item a stack is, and what has been done to it. The tags are written the way Hypixel sends them. */
class ItemTypeTest {

    private fun tag(text: String): CompoundTag = TagParser.parseCompoundFully(text)

    private fun type(text: String): String? = ItemType.of(tag(text))

    @Test
    fun `what is done to an item leaves it the same item`() {
        assertEquals("HYPERION", type("""{id:"HYPERION"}"""))
        assertEquals("HYPERION", type("""{id:"HYPERION",modifier:"heroic",upgrade_level:5,rarity_upgrades:1,enchantments:{sharpness:7},gems:{COMBAT_0:"FINE"}}"""))
        assertEquals("STARRED_SHADOW_FURY", type("""{id:"STARRED_SHADOW_FURY",modifier:"fabled"}"""), "that one is an item of its own")
        assertEquals("INK_SACK-4", type("""{id:"INK_SACK:4"}"""))
        assertNull(type("""{modifier:"heroic"}"""))
    }

    @Test
    fun `items that share an id are told apart`() {
        assertEquals("SHARPNESS;5", type("""{id:"ENCHANTED_BOOK",enchantments:{sharpness:5}}"""))
        assertEquals("ULTIMATE_WISE;1", type("""{id:"ENCHANTED_BOOK",enchantments:{ultimate_wise:1}}"""))
        assertNull(type("""{id:"ENCHANTED_BOOK",enchantments:{sharpness:5,growth:5}}"""), "no recipe takes both")
        assertEquals("AMMONITE;4", type("""{id:"PET",petInfo:'{"type":"AMMONITE","tier":"LEGENDARY","exp":1234.5}'}"""))
        assertEquals("BEE;0", type("""{id:"PET",petInfo:'{"type":"BEE","tier":"COMMON"}'}"""))
        assertNull(type("""{id:"PET",petInfo:'not json'}"""))
        assertNull(type("""{id:"PET",petInfo:'{"type":"BEE","tier":"NEW"}'}"""))
        assertEquals("MUSIC_RUNE;1", type("""{id:"RUNE",runes:{MUSIC:1}}"""))
        assertEquals("ATTRIBUTE_SHARD_DEADEYE;1", type("""{id:"ATTRIBUTE_SHARD",attributes:{deadeye:1}}"""))
        assertEquals("POTION_SPEED;8", type("""{id:"POTION",potion:"speed",potion_level:8}"""))
        assertEquals("POTION_WISP_ICE;1", type("""{id:"POTION",potion:"regeneration",potion_name:"Wisp Ice"}"""))
        assertEquals("ABICASE_BLUE_AQUA", type("""{id:"ABICASE",model:"blue_aqua"}"""))
        assertEquals("PARTY_HAT_CRAB_RED", type("""{id:"PARTY_HAT_CRAB",party_hat_color:"red",party_hat_year:2021}"""))
        assertEquals("PARTY_HAT_CRAB_RED_ANIMATED", type("""{id:"PARTY_HAT_CRAB_ANIMATED",party_hat_color:"red",party_hat_year:2022}"""))
        assertEquals("PARTY_HAT_SLOTH_HAPPY", type("""{id:"PARTY_HAT_SLOTH",party_hat_emoji:"happy"}"""))
    }

    @Test
    fun `the id alone only says so much`() {
        assertEquals("COAL", ItemType.ofId("COAL"))
        assertEquals("LOG-1", ItemType.ofId("LOG:1"))
        assertEquals("LOG-1", ItemType.ofId("LOG-1"))
        assertNull(ItemType.ofId("PET"))
        assertNull(ItemType.ofId(null))
        assertEquals("LOG:1", ItemType.commandId("LOG-1"))
        assertEquals("COAL", ItemType.commandId("COAL"))
        assertNull(ItemType.commandId("MUSIC_RUNE;1"))
    }

    // ---- upgrades --------------------------------------------------------------------------------------

    private fun upgrades(text: String): Upgrades = Upgrades.of(tag(text))

    @Test
    fun `upgrades are read off an item`() {
        assertEquals(
            Upgrades("heroic", stars = 5, recombobulated = true, potatoBooks = 15, enchantments = 2, gemstones = 1, others = 2),
            upgrades(
                """{id:"HYPERION",modifier:"heroic",upgrade_level:5,dungeon_item_level:3,rarity_upgrades:1,hot_potato_count:15,
                    enchantments:{sharpness:7,ultimate_wise:5},gems:{COMBAT_0:"FINE",COMBAT_0_gem:"SAPPHIRE",unlocked_slots:["COMBAT_0"]},
                    ability_scroll:["WITHER_SHIELD_SCROLL"],runes:{MUSIC:1},donated_museum:1b,timestamp:1L}""",
            ),
        )
        assertEquals(Upgrades(others = 1, trained = true), upgrades("""{id:"PET",petInfo:'{"type":"BEE","tier":"RARE","exp":10.5,"heldItem":"X"}'}"""))
    }

    @Test
    fun `an item as it comes has none`() {
        assertTrue(upgrades("""{id:"HYPERION",uuid:"x",timestamp:1L}""").isEmpty)
        assertTrue(upgrades("""{id:"ENCHANTED_BOOK",enchantments:{sharpness:5}}""").isEmpty, "that is what the book is")
        assertTrue(upgrades("""{id:"RUNE",runes:{MUSIC:1}}""").isEmpty)
        assertTrue(upgrades("""{id:"PET",petInfo:'{"type":"BEE","tier":"RARE","exp":0.0}'}""").isEmpty)
        assertEquals(0, Upgrades.NONE.weight)
        assertTrue(Upgrades(reforge = "sharp").weight < Upgrades(stars = 1).weight)
        assertTrue(Upgrades(stars = 5).weight < Upgrades(recombobulated = true).weight)
    }
}

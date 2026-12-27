package net.trilleo.skyblock.item

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Every item a setting can hold, and which stacks it means. */
class ItemValueTest {
    private val uuid = "3f2a1b4c-0000-4000-8000-1234567890ab"
    private val mine = ItemIdentity("HYPERION", uuid = uuid, vanilla = "minecraft:iron_sword")
    private val other = ItemIdentity("HYPERION", uuid = "9$uuid".take(36), vanilla = "minecraft:iron_sword")

    @Test
    fun `an id is one in any case`() {
        assertEquals("HYPERION", ItemValue.normalize(" hyperion "))
        assertEquals("AMMONITE;4", ItemValue.normalize("ammonite;4"))
        assertEquals("minecraft:diamond_hoe", ItemValue.normalize("Minecraft:Diamond_Hoe"))
        assertEquals("", ItemValue.normalize("  "))
    }

    @Test
    fun `an id with a number behind a colon is Hypixel's, not Minecraft's`() {
        assertEquals("INK_SACK-4", ItemValue.normalize("ink_sack:4"))
        assertEquals("INK_SACK-4", ItemValue.normalize("INK_SACK:4"))
        assertFalse(ItemValue.isVanilla(ItemValue.normalize("ink_sack:4")))
        assertTrue(ItemValue.isVanilla("minecraft:stone"))
    }

    @Test
    fun `a uuid carries the name it was chosen by`() {
        val value = ItemValue.ofUuid(uuid.uppercase(), "Heroic Hyperion, the |best|")
        assertEquals("uuid:$uuid|Heroic Hyperion the best", value, "without what separates one value from the next")
        assertEquals(value, ItemValue.normalize(value), "normalizing twice changes nothing")
        assertEquals(uuid, ItemValue.uuid(value))
        assertEquals("Heroic Hyperion the best", ItemValue.uuidName(value))
        assertEquals("uuid:$uuid", ItemValue.normalize(uuid), "one that was pasted")
        assertEquals("", ItemValue.normalize("uuid:"))
    }

    @Test
    fun `a kind is every copy, and a uuid is one`() {
        assertTrue(ItemValue.matches("HYPERION", mine))
        assertTrue(ItemValue.matches("HYPERION", other))
        val one = ItemValue.ofUuid(uuid, "Heroic Hyperion")
        assertTrue(ItemValue.matches(one, mine))
        assertFalse(ItemValue.matches(one, other))
        assertTrue(ItemValue.matches("uuid:$uuid", mine))
        assertFalse(ItemValue.matches("uuid:$uuid", ItemIdentity("HYPERION")))
        assertFalse(ItemValue.matches("uuid:${uuid}ff", mine), "a longer one that starts alike")
    }

    @Test
    fun `an item that is one of many by the same id goes by either`() {
        val pet = ItemIdentity("PET", "AMMONITE;4")
        assertTrue(ItemValue.matches("PET", pet))
        assertTrue(ItemValue.matches("AMMONITE;4", pet))
        assertFalse(ItemValue.matches("AMMONITE;3", pet))
    }

    @Test
    fun `lists match any of theirs, and nothing matches an empty hand`() {
        assertTrue(ItemValue.matchesList("TERMINATOR, HYPERION", mine))
        assertTrue(ItemValue.matchesList("minecraft:iron_sword", mine))
        assertFalse(ItemValue.matchesList("TERMINATOR", mine))
        assertFalse(ItemValue.matchesList("", mine))
        assertFalse(ItemValue.matchesList("HYPERION", null))
        assertFalse(ItemValue.matchesAny(emptyList(), mine))
    }

    @Test
    fun `a list keeps one of each`() {
        assertEquals(listOf("HYPERION", "uuid:$uuid|A"), ItemValue.clean(listOf("hyperion", null, " ", "HYPERION", "uuid:$uuid|A", "uuid:$uuid|B")))
        assertEquals("MELON_DICER, minecraft:diamond_hoe", ItemValue.normalizeList(" melon_dicer,, minecraft:diamond_hoe, melon_dicer"))
    }

    @Test
    fun `what is in the hand becomes the narrowest value allowed`() {
        assertEquals("uuid:$uuid|Mine", ItemValue.of(mine, "Mine", single = true, vanilla = true))
        assertEquals("HYPERION", ItemValue.of(mine, "Mine", single = false, vanilla = true))
        assertEquals("AMMONITE;4", ItemValue.of(ItemIdentity("PET", "AMMONITE;4"), "", single = false, vanilla = false))
        val hoe = ItemIdentity(null, vanilla = "minecraft:diamond_hoe")
        assertEquals("minecraft:diamond_hoe", ItemValue.of(hoe, "", single = true, vanilla = true))
        assertEquals("", ItemValue.of(hoe, "", single = true, vanilla = false))
    }

    @Test
    fun `an old icon stays the Minecraft item it was, and a new one can be Skyblock's`() {
        assertEquals("minecraft:ender_pearl", ItemValue.normalizeIcon("minecraft:ender_pearl"))
        assertEquals("minecraft:ender_pearl", ItemValue.normalizeIcon("ender_pearl"))
        assertEquals("", ItemValue.normalizeIcon("  "))
        assertEquals("HYPERION", ItemValue.normalizeIcon("HYPERION"))
        assertEquals("AMMONITE;4", ItemValue.normalizeIcon("AMMONITE;4"))
    }
}

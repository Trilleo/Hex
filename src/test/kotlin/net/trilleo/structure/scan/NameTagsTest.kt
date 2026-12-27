package net.trilleo.structure.scan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NameTagsTest {

    @Test
    fun `mobs and residents are told by name, whatever Hypixel writes around it`() {
        assertEquals(StructureKind.KEY_GUARDIAN, NameTags.read("§8[§7Lv120§8] §cKey Guardian§r §a1,200,000§f/§a1.2M§c❤")?.kind)
        assertEquals(StructureKind.KEY_GUARDIAN, NameTags.read("[Lv120] ♨✿ Key Guardian 1.2M❤")?.kind)
        assertEquals(StructureKind.CORLEONE, NameTags.read("﴾ [Lv195] ⛏ Boss Corleone 1M/1M❤ ﴿")?.kind)
        assertEquals(StructureKind.ODAWA, NameTags.read("§e[NPC] Odawa")?.kind)
        assertEquals(StructureKind.KING_YOLKAR, NameTags.read("King Yolkar")?.kind)
        assertEquals(StructureKind.MINES_OF_DIVAN, NameTags.read("Keeper of Lapis")?.kind)
        assertTrue(NameTags.read("Xalx")!!.stays)
    }

    @Test
    fun `pets, players and near misses are nobody`() {
        for (tag in listOf("[Lvl 100] Golden Dragon", "[Lvl 1] Steve's Bal", "Steve's Bal", "Petes", "CLICK", "", "[Lv5]", "❤")) {
            assertNull(NameTags.read(tag), tag)
        }
    }
}

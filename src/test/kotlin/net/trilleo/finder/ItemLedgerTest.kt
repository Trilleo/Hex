package net.trilleo.finder

import net.trilleo.finder.model.BlockSpot
import net.trilleo.finder.model.ItemFace
import net.trilleo.finder.model.ItemLedger
import net.trilleo.finder.model.LedgerFile
import net.trilleo.finder.model.PlaceKey
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.SackText
import net.trilleo.finder.model.StoredItem
import net.trilleo.finder.model.StoredPlace
import net.trilleo.skyblock.item.Upgrades
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class ItemLedgerTest {
    private val left = BlockSpot(1, 70, 1)
    private val right = BlockSpot(2, 70, 1)
    private val mining = PlaceKey(PlaceKind.SACK, name = "Mining Sack")

    private fun item(name: String, count: Int = 1, slot: Int = 0, uuid: String? = null) =
        StoredItem(ItemFace(name.uppercase().replace(' ', '_'), name), slot, count, uuid)

    private fun place(key: PlaceKey, vararg items: StoredItem, readAt: Long = 0, other: BlockSpot? = null, label: String = "") =
        StoredPlace(key, items.toList(), readAt, other = other, label = label)

    private fun chest(spot: BlockSpot) = PlaceKey(PlaceKind.CHEST, pos = spot)

    private fun ItemLedger.count(key: PlaceKey, name: String) = get(key)?.items?.firstOrNull { it.face.name == name }?.count

    private fun ItemLedger.message(now: Long, vararg lines: String, seconds: Int = 5) =
        sackMessage(SackText.message("[Sacks] (Last ${seconds}s.)", listOf(lines.joinToString("\n"))), now) { "ID_OF_$it" }

    // ---- places ----------------------------------------------------------------------------------------

    @Test
    fun `an item with a uuid is only in the last place it was seen`() {
        val ledger = ItemLedger()
        ledger.put(place(chest(left), item("Hyperion", uuid = "a"), item("Hyperion", uuid = "b")))
        ledger.put(place(PlaceKey(PlaceKind.BACKPACK, 3), item("Hyperion", uuid = "a")))
        assertEquals(listOf("b"), ledger[chest(left)]!!.items.map { it.uuid })
    }

    @Test
    fun `a chest keeps its name when read again and when it becomes a double one`() {
        val ledger = ItemLedger()
        ledger.put(place(chest(right), item("Coal")))
        ledger.rename(chest(right), " Mining mats ")
        ledger.put(place(chest(right), item("Iron")))
        assertEquals("Mining mats", ledger[chest(right)]!!.label)
        ledger.put(place(chest(left), item("Iron"), other = right))
        assertEquals(1, ledger.size)
        assertEquals("Mining mats", ledger.at(right)!!.label)
        assertEquals(chest(left), ledger.at(right)!!.key)
    }

    @Test
    fun `breaking half of a double chest keeps the other half`() {
        for ((stands, expected) in listOf(left to "Coal", right to "Iron")) {
            val ledger = ItemLedger()
            ledger.put(place(chest(left), item("Coal", slot = 3), item("Iron", slot = 30), other = right, label = "Mats"))
            ledger.halve(chest(left), stands)
            val half = ledger[chest(stands)]!!
            assertEquals(listOf(expected to 3), half.items.map { it.face.name to it.slot })
            assertEquals("Mats", half.label)
            assertNull(half.other)
            assertEquals(1, ledger.size)
        }
    }

    // ---- sacks -----------------------------------------------------------------------------------------

    @Test
    fun `an item in two sacks is counted once`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 10)))
        ledger.put(place(PlaceKey(PlaceKind.SACK, name = "Combat Sack"), item("Coal", 12)))
        assertEquals(12, ledger.all().sumOf { p -> p.items.sumOf { it.count } })
    }

    @Test
    fun `a message changes the amounts`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 10), item("Iron", 5)))
        ledger.message(100_000, "+14 Coal (Mining Sack)", "-20 Iron (Mining Sack)")
        assertEquals(24, ledger.count(mining, "Coal"))
        assertEquals(0, ledger.count(mining, "Iron"))
        assertEquals(100_000, ledger[mining]!!.knownAt)
        assertFalse(ledger[mining]!!.unsure)
    }

    @Test
    fun `a message adds an item the sack was not known to hold`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 10)))
        ledger.message(100_000, "+3 Glacite (Mining Sack)", "+8 Wheat (Agronomy Sack)")
        assertEquals("ID_OF_Glacite", ledger[mining]!!.items.last().face.id)
        // The agronomy sack was never opened, so what was in there before is not known.
        assertEquals(1, ledger.size)
    }

    @Test
    fun `a message about what the menu already showed is not counted again`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 10), readAt = 98_000))
        ledger.message(100_000, "+14 Coal (Mining Sack)", "+9 other items")
        assertEquals(10, ledger.count(mining, "Coal"))
        assertFalse(ledger[mining]!!.unsure)
    }

    @Test
    fun `a message that leaves something out makes the amounts unsure until the sack is opened`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 10)))
        ledger.message(100_000, "+14 Coal (Mining Sack)", "+9 other items")
        assertEquals(24, ledger.count(mining, "Coal"))
        assertTrue(ledger[mining]!!.unsure)
        ledger.put(place(mining, item("Coal", 26), readAt = 200_000))
        assertFalse(ledger[mining]!!.unsure)
    }

    @Test
    fun `what getfromsacks took out is counted once`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 100)))
        ledger.withdrew("Coal", 64, 100_000)
        assertEquals(36, ledger.count(mining, "Coal"))
        ledger.message(103_000, "-64 Coal (Mining Sack)", "+5 Coal (Mining Sack)")
        assertEquals(41, ledger.count(mining, "Coal"))
        // The next one is about something else.
        ledger.message(120_000, "-10 Coal (Mining Sack)")
        assertEquals(31, ledger.count(mining, "Coal"))
    }

    @Test
    fun `only the withdrawal's own share of a message is skipped`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 200)))
        ledger.withdrew("Coal", 64, 100_000)
        ledger.message(103_000, "-100 Coal (Mining Sack)")
        assertEquals(100, ledger.count(mining, "Coal"))
    }

    @Test
    fun `a withdrawal whose message never comes does not hide a later one`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 200)))
        ledger.withdrew("Coal", 64, 100_000)
        ledger.message(300_000, "-64 Coal (Mining Sack)")
        assertEquals(72, ledger.count(mining, "Coal"))
    }

    @Test
    fun `being told there is none left empties the count`() {
        val ledger = ItemLedger()
        ledger.put(place(mining, item("Coal", 200)))
        ledger.noneLeft("Coal", 100_000)
        ledger.noneLeft("Something else", 100_000)
        assertEquals(0, ledger.count(mining, "Coal"))
    }

    @Test
    fun `a filtered gemstone sack keeps the qualities it does not show`() {
        val gems = PlaceKey(PlaceKind.SACK, name = "Gemstones Sack")
        fun gem(quality: String, count: Int) = StoredItem(ItemFace("${quality.uppercase()}_JADE_GEM", "$quality Jade Gemstone"), 0, count)
        val ledger = ItemLedger()
        ledger.put(place(gems, gem("Rough", 5), gem("Fine", 2)))
        ledger.put(place(gems, gem("Rough", 9)))
        assertEquals(9, ledger.count(gems, "Rough Jade Gemstone"))
        assertEquals(2, ledger.count(gems, "Fine Jade Gemstone"))
    }

    // ---- file ------------------------------------------------------------------------------------------

    @Test
    fun `everything survives being saved`() {
        val face = ItemFace("ENCHANTED_BOOK", "Enchanted Book", "Sharpness VII", listOf("Sharpness VII", "Grants +65%"), """{"id":"x"}""", "SHARPNESS;7")
        val worn = ItemFace("HYPERION", "Heroic Hyperion", upgrades = Upgrades("heroic", 5, true, 15, 12, 2, 1, true))
        val places = listOf(
            StoredPlace(
                chest(left), listOf(StoredItem(face, 3, 1, "a"), StoredItem(face, 4, 2), StoredItem(worn, 5, 1, "b")), 10, 20, "minecraft:chest", "Büchertruhe 书", right, true,
            ),
            place(mining, item("Coal", 28_183)),
        )
        val out = ByteArrayOutputStream().also { LedgerFile.write(places, it) }
        assertEquals(places, LedgerFile.read(ByteArrayInputStream(out.toByteArray())))
    }

    private fun gzip(json: String) = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(json.toByteArray()) } }.toByteArray()

    @Test
    fun `a place that does not read is left out`() {
        val json = """{"version":1,"items":[{"id":"COAL","name":"Coal"},{"id":"NAMELESS"}],"places":[
            {"key":"moon:1","read_at":1,"items":[]},
            {"key":"backpack:2","items":[]},
            {"key":"backpack:3","read_at":5,"items":[[0,9,64],[1,10,1],[7,11,1]]}]}"""
        val places = LedgerFile.read(ByteArrayInputStream(gzip(json)))
        assertEquals(listOf(PlaceKey(PlaceKind.BACKPACK, 3)), places.map { it.key })
        assertEquals(listOf("Coal"), places.single().items.map { it.face.name })
    }

    @Test
    fun `a file from a newer version is refused`() {
        assertThrows(LedgerFile.TooNew::class.java) {
            LedgerFile.read(ByteArrayInputStream(gzip("""{"version":99,"items":[],"places":[]}""")))
        }
    }
}

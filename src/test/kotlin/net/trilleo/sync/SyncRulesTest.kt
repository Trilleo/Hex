package net.trilleo.sync

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/**
 * The rules that decide between `replace` and `merge`. Getting these wrong is the one way this feature can
 * destroy data on the site: a partial read sent as `replace` sets every shard it did not see to 0.
 */
class SyncRulesTest {

    private val attrs = { page: Int, pages: Int -> MenuPage(ShardMenu.ATTRIBUTES, page, pages) }

    @Test
    fun `every page seen is a complete read`() {
        val session = MenuSession(ShardMenu.ATTRIBUTES)
        session.accept(attrs(1, 2), mapOf("A" to 1), searchActive = false, loaded = true)
        session.accept(attrs(2, 2), mapOf("B" to 2), searchActive = false, loaded = true)
        assertEquals(MenuSnapshot(ShardMenu.ATTRIBUTES, mapOf("A" to 1, "B" to 2), complete = true), session.snapshot())
    }

    @Test
    fun `a page not visited makes the read partial`() {
        val session = MenuSession(ShardMenu.ATTRIBUTES)
        session.accept(attrs(1, 3), mapOf("A" to 1), searchActive = false, loaded = true)
        assertFalse(session.snapshot()!!.complete)
    }

    @Test
    fun `a search makes the read partial even with every page seen`() {
        val session = MenuSession(ShardMenu.HUNTING_BOX)
        session.accept(MenuPage(ShardMenu.HUNTING_BOX, 1, 1), mapOf("A" to 5), searchActive = true, loaded = true)
        assertFalse(session.snapshot()!!.complete)
    }

    @Test
    fun `a read before the menu filled in counts for nothing`() {
        val session = MenuSession(ShardMenu.HUNTING_BOX)
        session.accept(MenuPage(ShardMenu.HUNTING_BOX, 1, 1), emptyMap(), searchActive = false, loaded = false)
        assertNull(session.snapshot())
    }

    @Test
    fun `an empty Hunting Box that did load is a complete empty read`() {
        val session = MenuSession(ShardMenu.HUNTING_BOX)
        session.accept(MenuPage(ShardMenu.HUNTING_BOX, 1, 1), emptyMap(), searchActive = false, loaded = true)
        assertEquals(MenuSnapshot(ShardMenu.HUNTING_BOX, emptyMap(), complete = true), session.snapshot())
    }

    @Test
    fun `a newer complete read replaces what was waiting`() {
        val waiting = ListPart(SyncMode.MERGE, mapOf("A" to 1))
        val next = ListPart(SyncMode.REPLACE, mapOf("B" to 2))
        assertEquals(next, SyncBatch.coalesce(waiting, next))
    }

    @Test
    fun `a newer partial read updates what was waiting and keeps its mode`() {
        val waiting = ListPart(SyncMode.REPLACE, mapOf("A" to 1, "B" to 1))
        val next = ListPart(SyncMode.MERGE, mapOf("B" to 3))
        assertEquals(ListPart(SyncMode.REPLACE, mapOf("A" to 1, "B" to 3)), SyncBatch.coalesce(waiting, next))
    }

    @Test
    fun `lists with different modes go as separate requests`() {
        val levels = ListPart(SyncMode.REPLACE, mapOf("A" to 1))
        val held = ListPart(SyncMode.MERGE, mapOf("B" to 2))
        assertEquals(listOf(levels to null, null to held), SyncBatch.requests(levels, held))
        assertEquals(listOf(levels to levels), SyncBatch.requests(levels, levels))
        assertEquals(listOf(null to held), SyncBatch.requests(null, held))
        assertTrue(SyncBatch.requests(null, null).isEmpty())
    }

    @Test
    fun `a partial read never lowers a waiting level`() {
        val waiting = ListPart(SyncMode.MERGE, mapOf("A" to 4, "B" to 2))
        val next = ListPart(SyncMode.MERGE, mapOf("A" to 3, "B" to 5, "C" to 1))
        assertEquals(
            ListPart(SyncMode.MERGE, mapOf("A" to 4, "B" to 5, "C" to 1)),
            SyncBatch.coalesce(waiting, next, keepHigher = true),
        )
        // Counts can fall, so they take the newest value.
        assertEquals(ListPart(SyncMode.MERGE, mapOf("A" to 3, "B" to 5, "C" to 1)), SyncBatch.coalesce(waiting, next))
        // A complete read is the whole truth, levels included.
        val complete = ListPart(SyncMode.REPLACE, mapOf("A" to 1))
        assertEquals(complete, SyncBatch.coalesce(waiting, complete, keepHigher = true))
    }

    private val ids = mapOf("Birries" to "SHARD_BIRRIES", "Sun Fish" to "SHARD_SUN_FISH", "Starborn" to "SHARD_STARBORN")
    private val attributeIds = mapOf("Yummy" to "SHARD_BIRRIES", "Starborn" to "SHARD_SUN_FISH")

    @Test
    fun `Hunting Box levels are kept only when the attribute belongs to the shard`() {
        val levels = SyncBatch.heldLevels(
            mapOf(
                "Birries" to listOf("Yummy X"),
                // Starborn the shard grants some other attribute; Starborn the attribute is the Sun Fish's.
                "Starborn" to listOf("Starborn IV"),
                "Sun Fish" to listOf("Starborn IV"),
            ),
            shardId = { ids.getValue(it) },
            attributeId = { attributeIds[it] },
        )
        assertEquals(mapOf("SHARD_BIRRIES" to 10, "SHARD_SUN_FISH" to 4), levels)
    }

    private val box = { page: Int, pages: Int -> MenuPage(ShardMenu.HUNTING_BOX, page, pages) }

    @Test
    fun `a shard syphoned out of the box is counted as 0`() {
        val session = MenuSession(ShardMenu.HUNTING_BOX)
        session.accept(box(1, 3), mapOf("Birries" to 3, "Ghost" to 2), false, true,
            mapOf("Birries" to listOf("Yummy II"), "Ghost" to listOf("Veil")))
        session.noteSyphoned("Yummy")
        session.accept(box(1, 3), mapOf("Ghost" to 2), false, true, mapOf("Ghost" to listOf("Veil")))
        val snapshot = session.snapshot()!!
        assertFalse(snapshot.complete)
        assertEquals(mapOf("Ghost" to 2, "Birries" to 0), snapshot.entries)
        assertEquals(setOf("Ghost"), snapshot.attributes.keys)
    }

    @Test
    fun `a shard that left the page without a syphon is not counted as 0`() {
        val session = MenuSession(ShardMenu.HUNTING_BOX)
        session.accept(box(1, 2), mapOf("Birries" to 3), false, true, mapOf("Birries" to listOf("Yummy II")))
        session.noteSyphoned("Veil")
        session.accept(box(1, 2), emptyMap(), false, true)
        assertFalse("Birries" in session.snapshot()!!.entries)
    }
}

package net.trilleo.suggest

import com.google.gson.Gson
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.model.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** A version 1 file, as version 1 wrote it, through the migration and out the other side. */
class ModelMigrationTest {
    private val now = 1_800_000_000_000L
    private val lexicon = Catalogue(CommandCatalog.read()!!)

    private fun count(w: Number) = """{"w": $w, "t": $now}"""

    private fun key(uses: Int, more: String = "", ctx: String = "") =
        """{"uses": $uses, "last": $now, "count": ${count(uses)}, "ctx": {"srv": {"mc.hypixel.net": ${count(uses)}}$ctx}$more}"""

    private fun migrated(keys: String, joint: String = "{}", weights: String = "[]"): ModelData {
        val model = Gson().fromJson(
            """{"version": 1, "keys": {$keys}, "names": {"warp": ${count(40)}, "locraw": ${count(9)}},
               "marginals": {"srv": {"mc.hypixel.net": ${count(50)}, "hypixel.net": ${count(5)}}, "prev1": {"locraw": ${count(9)}}},
               "total": ${count(60)}, "joint": $joint, "weights": $weights, "trainingSteps": 12}""",
            ModelData::class.java,
        )
        assertTrue(SuggestModel.normalize(model))
        ModelMigration.migrate(model, lexicon, setOf("locraw"), now)
        return model
    }

    @Test
    fun `pins, blocks, counts and training steps come along`() {
        val model = migrated(
            """"warp dungeon_hub": ${key(40, """, "pinned": true""")}, "pets": ${key(0, """, "blocked": true""")}""",
        )
        assertEquals(SuggestModel.VERSION, model.version)
        val warp = model.keys.getValue("warp dungeon_hub")
        assertEquals(40, warp.uses)
        assertEquals(40.0, warp.count.w, 1e-9)
        assertTrue(warp.pinned)
        assertTrue(model.keys.getValue("pets").blocked)
        assertEquals(12, model.trainingSteps)
    }

    @Test
    fun `lines that differ only in capitals become one`() {
        val model = migrated(""""msg Notch": ${key(5)}, "msg notch": ${key(2, """, "pinned": true""")}""")
        val merged = model.keys.getValue("msg notch")
        assertEquals(1, model.keys.size)
        assertEquals(7, merged.uses)
        assertEquals(7.0, merged.count.w, 1e-6)
        assertEquals("msg Notch", merged.text)
        assertTrue(merged.pinned)
        assertEquals(7.0, merged.ctx.getValue("srv").getValue(Servers.HYPIXEL).w, 1e-6)
    }

    @Test
    fun `hypixel's addresses become one`() {
        val servers = migrated(""""warp hub": ${key(3)}""").marginals.getValue(ContextSnapshot.SERVER)
        assertEquals(setOf(Servers.HYPIXEL), servers.keys)
        assertEquals(55.0, servers.getValue(Servers.HYPIXEL).w, 1e-6)
    }

    @Test
    fun `what hex sent by itself is taken out everywhere`() {
        val model = migrated(
            """"locraw": ${key(9)}, "warp hub": ${key(3, ctx = """, "prev1": {"locraw": ${count(2)}, "Pets": ${count(1)}}""")}""",
            joint = """{"warp hub\u0000locraw": {"pets": ${count(1)}}, "PETS\u0000is": {"warp hub": ${count(1)}, "locraw": ${count(1)}}}""",
        )
        assertFalse("locraw" in model.keys)
        assertFalse("locraw" in model.names)
        assertEquals(51.0, model.total.w, 1e-6)
        assertEquals(setOf("pets"), model.keys.getValue("warp hub").ctx.getValue("prev1").keys)
        assertEquals(setOf(SuggestModel.jointKey("pets", "is")), model.joint.keys)
        assertEquals(setOf("warp hub"), model.joint.values.single().keys)
    }

    @Test
    fun `training is carried over as how far it had moved`() {
        val model = migrated(""""pets": ${key(3)}""", weights = "[2.0, 0.6, 0.5, 3.0, 0.35, 0.6, 0.8, 6.0, 0.15]")
        assertEquals(Weights.DEFAULTS[Weights.HABIT] * 2, model.blend["habit"]!!, 1e-9)
        assertEquals(Weights.DEFAULTS[Weights.CATALOGUE] / 2, model.blend["catalogue"]!!, 1e-9)
        assertEquals(Weights.DEFAULTS[Weights.PLACE], model.blend["place"]!!, 1e-9)
        assertTrue(model.weights.isEmpty())
    }

    @Test
    fun `a typo is set aside and not deleted`() {
        val model = migrated(
            """"warp dungeon_hub": ${key(30)}, "warp dugneon_hub": ${key(1)}, "wrap hub": ${key(1)},
               "warp dungoen_hub": ${key(1, """, "pinned": true""")}, "somemod thing": ${key(1)}""",
        )
        val aside = model.refused.getValue(Servers.HYPIXEL)
        assertEquals(setOf("warp dugneon_hub", "wrap hub"), aside.keys)
        assertEquals("warp dungeon_hub", aside.getValue("warp dugneon_hub").fix)
        assertEquals("warp hub", aside.getValue("wrap hub").fix)
        assertEquals(5, model.keys.size)
    }

    @Test
    fun `a current model is left alone`() {
        val model = ModelData().also { it.keys["Odd"] = KeyStat() }
        ModelMigration.migrate(model, lexicon, setOf("locraw"), now)
        assertEquals(setOf("Odd"), model.keys.keys)
    }
}

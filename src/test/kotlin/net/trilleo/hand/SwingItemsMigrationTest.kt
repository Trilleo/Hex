package net.trilleo.hand

import com.google.gson.GsonBuilder
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** What 1.15.1 and earlier saved had a kind, a value and a label for each item. Every one of them has to come along. */
class SwingItemsMigrationTest {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val uuid = "3f2a1b4c-0000-4000-8000-1234567890ab"

    private fun load(json: String): SwingItemSettings =
        gson.fromJson(json, SwingItemSettings::class.java).also(SwingItemsConfig::normalize)

    @Test
    fun `old rules become items`() {
        val loaded = load(
            """{"enabled": true, "rules": [
              {"kind": "SKYBLOCK_ID", "value": "HYPERION", "label": "Hyperion"},
              {"kind": "UUID", "value": "$uuid", "label": "Heroic Aspect of the Void"},
              {"kind": "SOMETHING_NEW", "value": "ink_sack:4"},
              {"value": ""}, null, {}
            ]}""",
        )
        assertEquals(listOf("HYPERION", "uuid:$uuid|Heroic Aspect of the Void", "INK_SACK-4"), loaded.items)
        assertEquals(true, loaded.enabled)
    }

    @Test
    fun `the old rules are gone once saved, and loading again changes nothing`() {
        val loaded = load("""{"rules": [{"kind": "SKYBLOCK_ID", "value": "HYPERION"}]}""")
        val saved = gson.toJson(loaded)
        assertFalse("rules" in saved)
        assertEquals(listOf("HYPERION"), load(saved).items)
        assertNull(load(saved).enabled, "a file that says nothing about it still says nothing")
    }

    @Test
    fun `an old export on top of a new list keeps both and doubles neither`() {
        val loaded = load("""{"items": ["TERMINATOR", "HYPERION"], "rules": [{"kind": "SKYBLOCK_ID", "value": "hyperion"}, {"kind": "SKYBLOCK_ID", "value": "JUJU_SHORTBOW"}]}""")
        assertEquals(listOf("TERMINATOR", "HYPERION", "JUJU_SHORTBOW"), loaded.items)
    }

    @Test
    fun `a file with neither is an empty list`() {
        assertEquals(emptyList<String>(), load("{}").items)
    }
}

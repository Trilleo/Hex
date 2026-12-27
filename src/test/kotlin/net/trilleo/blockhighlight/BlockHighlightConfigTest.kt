package net.trilleo.blockhighlight

import net.trilleo.blockhighlight.model.BlockLook
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.blockhighlight.model.RuleLook
import net.trilleo.config.JsonConfig
import net.trilleo.reminder.model.ActionKind
import net.trilleo.reminder.model.ReminderAction
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** What becomes of a file that says too little, too much, or something this build does not know. */
class BlockHighlightConfigTest {

    private fun load(json: String): BlockHighlightSettings =
        JsonConfig.GSON.fromJson(json, BlockHighlightSettings::class.java)
            .also { BlockHighlightConfig.handle.json.normalize(it) }

    @Test
    fun `a file from before clusters keeps one box per block`() {
        val settings = load("""{"rules": [{"id": "a", "name": "mithril", "blocks": ["minecraft:gray_wool"]}]}""")
        val stock = BlockHighlightSettings()
        assertEquals(BlockLook.BLOCKS, settings.look)
        assertEquals(stock.clusterReach, settings.clusterReach)
        assertEquals(stock.expandDistance, settings.expandDistance)
        assertEquals(stock.dotSize, settings.dotSize)
        assertTrue(settings.fitShape)
        val rule = settings.rules.single()
        assertEquals(RuleLook.DEFAULT, rule.look)
        assertFalse(rule.notify)
        assertTrue(rule.actions.isEmpty())
        assertEquals(BlockRule.DEFAULT_COOLDOWN_SECONDS, rule.cooldownSeconds)
    }

    @Test
    fun `a look from a newer version falls back to the usual one`() {
        val settings = load("""{"look": "HOLOGRAM", "rules": [{"name": "a", "look": "HOLOGRAM"}]}""")
        assertEquals(BlockLook.BLOCKS, settings.look)
        assertEquals(RuleLook.DEFAULT, settings.rules.single().look)
    }

    @Test
    fun `numbers out of range are brought back`() {
        val settings = load(
            """{"clusterReach": 90, "clusterMin": 0, "clusterSpan": 1, "expandDistance": -4, "dotSize": 50, "fadeStrength": 7}""",
        )
        assertEquals(BlockHighlightConfig.CLUSTER_REACH_MAX, settings.clusterReach)
        assertEquals(BlockHighlightConfig.CLUSTER_MIN_MIN, settings.clusterMin)
        assertEquals(BlockHighlightConfig.CLUSTER_SPAN_MIN, settings.clusterSpan)
        assertEquals(0.0, settings.expandDistance)
        assertEquals(BlockHighlightConfig.DOT_SIZE_MAX, settings.dotSize)
        assertEquals(BlockHighlightConfig.FADE_MAX, settings.fadeStrength)
    }

    @Test
    fun `an alert always does something, and never on the panel`() {
        val settings = BlockHighlightSettings()
        settings.rules += BlockRule().apply {
            notify = true
            actions = mutableListOf(ReminderAction().apply { kind = ActionKind.HUD })
        }
        BlockHighlightConfig.handle.json.normalize(settings)
        assertEquals(listOf(ActionKind.TITLE), settings.rules.single().actions.map { it.kind })
    }

    @Test
    fun `a rule goes by the tab unless it says otherwise`() {
        for (tab in BlockLook.entries) {
            assertEquals(tab, RuleLook.DEFAULT.or(tab))
            for (own in BlockLook.entries) assertEquals(own, RuleLook.valueOf(own.name).or(tab))
        }
    }

    @Test
    fun `fading starts past the nearest quarter and ends at the strength`() {
        assertEquals(1.0, BlockHighlightRenderer.fadeAt(0.0, 0.5))
        assertEquals(1.0, BlockHighlightRenderer.fadeAt(0.25, 0.5))
        assertEquals(0.75, BlockHighlightRenderer.fadeAt(0.625, 0.5), 1e-9)
        assertEquals(0.5, BlockHighlightRenderer.fadeAt(1.0, 0.5), 1e-9)
        assertEquals(1.0, BlockHighlightRenderer.fadeAt(1.0, 0.0))
    }
}

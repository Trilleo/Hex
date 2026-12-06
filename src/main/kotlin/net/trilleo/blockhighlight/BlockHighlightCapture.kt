package net.trilleo.blockhighlight

import net.minecraft.client.Minecraft
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.skyblock.SkyblockLocation
import java.util.*

/** Reads the block under the crosshair, for the add key, `/hexa blocks add` and the editor's **Add this**. */
object BlockHighlightCapture {

    /** The id of the block the crosshair is on, e.g. `minecraft:gray_wool`, or null when it is on none. */
    fun crosshairBlockId(client: Minecraft): String? {
        val hit = client.hitResult as? BlockHitResult ?: return null
        if (hit.type != HitResult.Type.BLOCK) return null
        val level = client.level ?: return null
        val state = level.getBlockState(hit.blockPos)
        if (state.isAir) return null
        return BlockIds.idOf(state.block)
    }

    /** The rule already naming block [id], which a new one would only fight for it, or null. */
    fun ruleNaming(id: String): BlockRule? = BlockHighlightConfig.settings.rules.firstOrNull { id in it.blocks }

    /**
     * A new rule for block [id], not yet added to the config. Named after the block in the player's language
     * unless [name] is given, and scoped to the island the player is on — a field the editor shows to clear.
     */
    fun newRule(id: String, name: String? = null): BlockRule = BlockRule().apply {
        this.id = UUID.randomUUID().toString()
        this.name = BlockHighlightConfig.uniqueName(name ?: BlockIds.block(id)?.name?.string ?: id.substringAfter(':'))
        blocks = mutableListOf(id)
        island = SkyblockLocation.current.orEmpty()
    }
}

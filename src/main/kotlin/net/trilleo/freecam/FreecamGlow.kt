package net.trilleo.freecam

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.util.ARGB
import net.minecraft.world.entity.Entity
import net.trilleo.color.ColorValue

/**
 * Outlines the player's own body while the freecam has the camera, so it can be found again behind a wall or
 * from the far side of an island.
 *
 * Called by [net.trilleo.mixin.EntityRenderDispatcherMixin] at the end of every entity extraction, after the
 * highlight rules — the freecam glow is the more specific of the two and wins on the one entity they could both
 * claim. It writes [EntityRenderState.outlineColor] exactly as [net.trilleo.highlight.HighlightLookup] does, so
 * vanilla's own glowing-effect pass draws it, seen through blocks, with no rendering code here.
 *
 * Out of flight it costs one boolean read per entity per frame. The colour is resolved per frame rather than
 * cached, which is what lets the setting offer chroma.
 */
object FreecamGlow {

    fun apply(entity: Entity, state: EntityRenderState) {
        if (!FreecamState.active) return
        val settings = FreecamConfig.settings
        if (!settings.glowPlayer) return
        if (entity !== Minecraft.getInstance().player) return
        // The outline pass ignores alpha; opaque keeps a stray "#00…" value from reading as "no outline".
        state.outlineColor = ARGB.opaque(ColorValue.resolve(settings.glowColor, FALLBACK))
    }

    private const val FALLBACK = 0xFF55FFFF.toInt()
}

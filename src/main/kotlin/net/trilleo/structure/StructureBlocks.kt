package net.trilleo.structure

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.state.BlockState
import net.trilleo.structure.scan.Hollows
import net.trilleo.structure.scan.Palette
import net.trilleo.worldcache.CacheLayer
import net.trilleo.worldcache.LobbyCheck
import net.trilleo.worldcache.SectionStore

/** The world cache layer the structure finder reads: the whole height of the Hollows, as [Palette] classes. */
object StructureBlocks {

    fun layer(active: () -> Boolean): CacheLayer = CacheLayer(
        id = "structures",
        version = Palette.version,
        minY = 16,
        maxY = 191,
        persist = true,
        active = active,
        isOpen = { it == Palette.PLAIN },
        classify = ::classify,
        trackChanges = true,
        // Only blocks that are not the ground are compared, so there are few of them, and two lobbies hardly share any.
        // Lava is no evidence: lakes at the same height would vouch for a lobby they are not in.
        newCheck = {
            LobbyCheck(minCompared = 1024, maxMismatch = 0.1, maxMined = 0.25) { it == Palette.PLAIN || it == Palette.LAVA }
        },
        // The Nucleus is full of them and the same everywhere. It would vouch for any lobby at all.
        alike = { key ->
            Hollows.inNucleus(
                (SectionStore.sectionX(key) shl 4) + 8,
                (SectionStore.sectionY(key) shl 4) + 8,
                (SectionStore.sectionZ(key) shl 4) + 8,
            )
        },
    )

    private fun classify(state: BlockState): Int {
        if (state.isAir) return Palette.PLAIN
        val id = BuiltInRegistries.BLOCK.getKey(state.block)
        return if (id.namespace == "minecraft") Palette.classOf(id.path) else Palette.PLAIN
    }
}

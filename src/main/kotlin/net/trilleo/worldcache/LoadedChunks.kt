package net.trilleo.worldcache

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.chunk.status.ChunkStatus

/**
 * The chunk at chunk coordinates [x], [z], or `null` when the client does not have it.
 *
 * Use this rather than `hasChunk` followed by `getChunk`: on the client `hasChunk` answers `true` for every
 * chunk there is, and `getChunk` hands back one shared empty chunk for those it does not have — a chunk that says
 * its position is (0, 0). Reading it as if it were the chunk asked for overwrites what is known of the real one there.
 */
fun ClientLevel.loadedChunk(x: Int, z: Int): LevelChunk? = chunkSource.getChunk(x, z, ChunkStatus.FULL, false)

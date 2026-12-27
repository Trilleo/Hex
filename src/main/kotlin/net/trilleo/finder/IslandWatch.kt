package net.trilleo.finder

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.BarrelBlock
import net.minecraft.world.level.block.ChestBlock
import net.minecraft.world.level.block.DispenserBlock
import net.minecraft.world.level.block.HopperBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.ChestType
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.trilleo.finder.model.BlockSpot
import net.trilleo.finder.model.ItemLedger
import net.trilleo.finder.model.PlaceKey
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.StoredPlace
import net.trilleo.skyblock.Sidebar
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.worldcache.loadedChunk

/**
 * What only the world can tell about the private island: which chest a menu belongs to, since its title doesn't say, and
 * whether a chest that was seen before still stands.
 */
object IslandWatch {

    /** A click on a container block. For a double chest [spot] is the half with the first 27 slots. */
    class BlockClick(val spot: BlockSpot, val other: BlockSpot?, val block: String, val at: Long)

    private class EntityClick(val spot: BlockSpot, val at: Long)

    private var blockClick: BlockClick? = null
    private var entityClick: EntityClick? = null

    /** How many checks in a row a place has been missing for. */
    private val missing = HashMap<PlaceKey, Int>()

    /**
     * Whether Hypixel has named the profile since the last server change. Until it has, the island around the player may
     * be another profile's, and every chest of the old one would look broken.
     */
    private var profileConfirmed = false
    private var ticksUntilCheck = 0

    /** On the player's own private island, not visiting someone else's. */
    val onOwnIsland: Boolean
        get() = Sidebar.onSkyblock && SkyblockLocation.island == PRIVATE_ISLAND && !Sidebar.title.contains("GUEST", ignoreCase = true)

    fun reset() {
        blockClick = null
        entityClick = null
        missing.clear()
        profileConfirmed = false
    }

    fun onProfileNamed() {
        profileConfirmed = true
    }

    fun onUseBlock(client: Minecraft, hit: BlockHitResult) {
        if (!onOwnIsland) return
        val level = client.level ?: return
        blockClick = clickAt(level, hit.blockPos)
        entityClick = null
    }

    fun onUseEntity(entity: Entity) {
        if (!onOwnIsland || entity is Player) return
        entityClick = EntityClick(spotOf(entity.blockPosition()), System.currentTimeMillis())
        blockClick = null
    }

    /** The container block at [pos] as if it had just been clicked, or null when there is none. */
    fun clickAt(level: ClientLevel, pos: BlockPos): BlockClick? {
        val state = level.getBlockState(pos)
        if (!isContainer(state)) return null
        val block = BuiltInRegistries.BLOCK.getKey(state.block).toString()
        val here = spotOf(pos)
        val now = System.currentTimeMillis()
        if (state.block !is ChestBlock || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return BlockClick(here, null, block, now)
        val there = spotOf(ChestBlock.getConnectedBlockPos(pos, state))
        return if (state.getValue(ChestBlock.TYPE) == ChestType.RIGHT) BlockClick(here, there, block, now)
        else BlockClick(there, here, block, now)
    }

    /** The block click a menu of [slots] slots that just opened came from. Each click opens one menu at most. */
    fun takeBlock(slots: Int): BlockClick? {
        val click = blockClick?.takeIf { System.currentTimeMillis() - it.at < CLICK_MILLIS }
        blockClick = null
        // The block says single or double and so does the menu. If they disagree the chest changed under the click.
        return click?.takeIf { (it.other != null) == (slots == ItemLedger.HALF * 2) }
    }

    /** Where the entity stands that was clicked to open a menu. */
    fun takeEntity(): BlockSpot? {
        val click = entityClick?.takeIf { System.currentTimeMillis() - it.at < CLICK_MILLIS }
        entityClick = null
        return click?.spot
    }

    /** Forgets chests and minions that are no longer there, once a second while on the island. */
    fun tick(client: Minecraft) {
        if (--ticksUntilCheck > 0) return
        ticksUntilCheck = CHECK_TICKS
        val level = client.level ?: return
        val player = client.player ?: return
        if (!ItemStore.ready || !profileConfirmed || !onOwnIsland) return

        val seen = ArrayList<Pair<StoredPlace, Boolean>>()
        for (place in ItemStore.ledger.all()) {
            val pos = place.key.pos ?: continue
            if (place.key.kind == PlaceKind.MINION) {
                // Entities are only sent for a short distance around the player.
                if (player.distanceToSqr(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5) > MINION_RANGE_SQR) continue
                seen += place to hasEntity(level, pos)
                continue
            }
            val first = standing(level, pos) ?: continue
            val second = place.other?.let { standing(level, it) }
            if (place.other != null && second == null) continue
            if (place.other != null && first != second) {
                if (missedTwice(place.key)) ItemStore.edit { it.halve(place.key, if (first) pos else place.other) }
                continue
            }
            seen += place to first
        }
        val gone = seen.filter { !it.second }.map { it.first.key }
        seen.filter { it.second }.forEach { missing.remove(it.first.key) }
        // Every chest at once is not someone tidying up: this is some other island.
        if (gone.size >= SUSPICIOUS && gone.size == seen.size) return
        gone.filter(::missedTwice).forEach { key -> ItemStore.edit { it.remove(key) } }
    }

    private fun missedTwice(key: PlaceKey): Boolean {
        val times = missing.merge(key, 1, Int::plus) ?: 1
        if (times < CHECKS_NEEDED) return false
        missing.remove(key)
        return true
    }

    /** Whether a container stands at [spot], or null when that part of the island is not loaded. */
    private fun standing(level: ClientLevel, spot: BlockSpot): Boolean? {
        val chunk = level.loadedChunk(spot.x shr 4, spot.z shr 4) ?: return null
        return isContainer(chunk.getBlockState(BlockPos(spot.x, spot.y, spot.z)))
    }

    private fun hasEntity(level: ClientLevel, spot: BlockSpot): Boolean {
        val box = AABB(BlockPos(spot.x, spot.y, spot.z)).inflate(0.5)
        return level.getEntities(null as Entity?, box) { it !is Player }.isNotEmpty()
    }

    private fun isContainer(state: BlockState): Boolean = when (state.block) {
        // Trapped and copper chests are chests, and a dropper is a dispenser.
        is ChestBlock, is BarrelBlock, is HopperBlock, is DispenserBlock -> true
        else -> false
    }

    private fun spotOf(pos: BlockPos) = BlockSpot(pos.x, pos.y, pos.z)

    private const val PRIVATE_ISLAND = "private island"

    /** Between a click and its menu lies a trip to the server and back, on a bad connection a slow one. */
    private const val CLICK_MILLIS = 3_000L
    private const val CHECK_TICKS = 20
    private const val CHECKS_NEEDED = 2
    private const val SUSPICIOUS = 3
    private const val MINION_RANGE_SQR = 16.0 * 16.0
}

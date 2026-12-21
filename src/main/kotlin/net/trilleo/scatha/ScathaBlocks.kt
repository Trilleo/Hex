package net.trilleo.scatha

import net.minecraft.core.BlockPos
import net.minecraft.world.level.EmptyBlockGetter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.trilleo.worldcache.CacheLayer

/**
 * Sorts Crystal Hollows blocks into [ScathaClass]es, and defines the world cache layer that records them.
 *
 * Gemstones are what Hypixel's 1.8 stained glass becomes on a modern client — a block and a pane per colour, as
 * [net.trilleo.blockhighlight.BlockPresets] lists them: yellow is Topaz, red is Ruby. Hard Stone is plain stone.
 * Anything solid that is neither, and not a known ore, is treated as [ScathaClass.BLOCKED] — structures, bedrock,
 * barriers — so a suggested tunnel never runs through something the player cannot or should not mine.
 */
object ScathaBlocks {

    /** The island this all applies to, as [net.trilleo.skyblock.SkyblockLocation.current] names it. */
    const val ISLAND = "crystal hollows"

    /**
     * Bump whenever [classify] changes what a class means: saved caches of another version are thrown away rather
     * than misread.
     */
    private const val LAYER_VERSION = 1

    /**
     * Records the floor of the Hollows up to the top of the section holding Y 64, the top of the Magma Fields —
     * and a section higher, so the head-height setting has room above it.
     */
    fun layer(active: () -> Boolean): CacheLayer = CacheLayer(
        id = "scatha",
        version = LAYER_VERSION,
        minY = 0,
        maxY = 79,
        persist = true,
        active = active,
        isOpen = { it == ScathaClass.OPEN },
        classify = ::classify,
    )

    private val topaz: Set<Block> = setOf(Blocks.STAINED_GLASS.yellow(), Blocks.STAINED_GLASS_PANE.yellow())
    private val ruby: Set<Block> = setOf(Blocks.STAINED_GLASS.red(), Blocks.STAINED_GLASS_PANE.red())

    /** Every stained glass and pane. Checked after Topaz and Ruby, so this is every other gemstone. */
    private val gems: Set<Block> = (Blocks.STAINED_GLASS.asList() + Blocks.STAINED_GLASS_PANE.asList()).toSet()

    private val ores: Set<Block> = setOf(
        Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.DIAMOND_ORE,
        Blocks.EMERALD_ORE, Blocks.REDSTONE_ORE, Blocks.LAPIS_ORE,
    )

    fun classify(state: BlockState): Int {
        if (state.isAir) return ScathaClass.OPEN
        if (!state.fluidState.isEmpty) return ScathaClass.LIQUID
        val block = state.block
        return when {
            block == Blocks.STONE -> ScathaClass.HARD_STONE
            block in topaz -> ScathaClass.TOPAZ
            block in ruby -> ScathaClass.RUBY
            block in gems -> ScathaClass.GEMSTONE
            block in ores -> ScathaClass.OTHER_MINEABLE
            // Torches, rails, flowers, signs: nothing to mine, and a player walks straight through.
            state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty -> ScathaClass.OPEN
            else -> ScathaClass.BLOCKED
        }
    }
}

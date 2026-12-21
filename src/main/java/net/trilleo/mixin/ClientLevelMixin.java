package net.trilleo.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.trilleo.blockhighlight.BlockScanner;
import net.trilleo.worldcache.WorldCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells the block highlight scanner and the world cache where a block changed, so an outline follows a block being
 * mined or placed and the cache's record of it stays true.
 *
 * <p><b>Why {@code sendBlockUpdated}.</b> Every block change the client applies goes through it — a single
 * block packet, a whole section's worth of changes, and the client's own prediction when the player breaks
 * something — because it is how {@code Level.setBlock} tells the level renderer a block needs redrawing. That is
 * exactly the set of changes that could add or remove an outline, and nothing else.
 *
 * <p>The calls do nothing worth naming: {@link BlockScanner#onBlockChanged} returns on its first check while
 * no block rule is live, and otherwise only records seven positions for the next tick; {@link WorldCache#onBlockChanged}
 * returns unless a recording layer covers the height, and otherwise writes one byte.
 *
 * <p>Registered in the {@code client} array of {@code hex.mixins.json} — this mod has no common or server side.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {

    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void hex$blockChanged(BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
        BlockScanner.INSTANCE.onBlockChanged((ClientLevel) (Object) this, pos);
        WorldCache.INSTANCE.onBlockChanged((ClientLevel) (Object) this, pos, newState);
    }
}

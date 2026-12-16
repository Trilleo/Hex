package net.trilleo.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.phys.Vec3;
import net.trilleo.freecam.FreecamState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Redirects the camera to the freecam position/rotation while it is active, and gives it the spectator's
 * culling rule.
 *
 * <p>{@code Camera.update} first calls {@code alignWithEntity} (which sets {@code position}/rotation from
 * the player), then builds the cull frustum from {@code this.position}. Injecting right <em>after</em>
 * {@code alignWithEntity} — before the frustum is prepared — means the frustum is built at the freecam
 * location too, so chunk culling stays correct wherever the camera flies. Writing the position directly
 * gives noclip for free (no block collision is ever run against it).
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Inject(
            method = "update",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V",
                    shift = At.Shift.AFTER
            )
    )
    private void hex$applyFreecam(DeltaTracker deltaTracker, CallbackInfo ci) {
        FreecamState state = FreecamState.INSTANCE;
        if (!state.getActive()) {
            return;
        }
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        setPosition(state.interpolatedPos(partialTick));
        setRotation(state.getYaw(), state.getPitch());
    }

    /**
     * Treats the freecam as a spectator for the one question {@code extractRenderState} asks of it: whether to
     * switch the cave-culling graph off because the camera sits inside a solid block.
     *
     * <p>The section occlusion graph ("smart cull") floods outward from the camera's section through the
     * openings it can see. From inside solid stone it can see none, so it settles on a near-empty set of
     * sections — terrain vanishes, then pops back when a small move lands the camera in an air pocket and the
     * flood starts again. Vanilla solves exactly this for spectators by turning smart cull off while their
     * camera is in a solid render block, but it asks {@code LocalPlayer.isSpectator()}, and the player behind a
     * freecam is not one. Answering yes here, only while the freecam flies, hands it the same stable view the
     * spectator gets — and nothing more: out in the open, smart cull stays on and costs nothing extra.
     */
    @ModifyExpressionValue(
            method = "extractRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;isSpectator()Z"
            )
    )
    private boolean hex$freecamCullsLikeSpectator(boolean spectator) {
        return spectator || FreecamState.INSTANCE.getActive();
    }
}

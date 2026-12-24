package net.trilleo.mixin;

import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.trilleo.skyblock.ServerClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tells {@link ServerClock} about each ping packet, which Hypixel sends once every server tick.
 *
 * <p><b>Why the tail.</b> The method first runs on the network thread, where vanilla throws to put itself onto the
 * client thread and is then called again. Only that second call reaches the end, so this counts each ping once and
 * always on the client thread. The packet is only counted; the reply vanilla sends is not touched.
 *
 * <p>Registered in the {@code client} array of {@code hex.mixins.json} — this mod has no common or server side.
 */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerMixin {

    @Inject(method = "handlePing", at = @At("TAIL"))
    private void hex$countServerTick(ClientboundPingPacket packet, CallbackInfo ci) {
        ServerClock.INSTANCE.onPing();
    }
}

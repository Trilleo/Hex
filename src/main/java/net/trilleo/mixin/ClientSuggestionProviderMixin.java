package net.trilleo.mixin;

import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import net.trilleo.suggest.SuggestFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

/**
 * Has vanilla complete the names of the players who are really here.
 *
 * <p>This one method is where vanilla gets names from, both for Tab in an ordinary message and for a command that takes
 * a player. On Skyblock it answers with the made-up entries the player list is built from. See
 * {@code net.trilleo.suggest.context.OnlinePlayers} for where the real ones are.
 */
@Mixin(ClientSuggestionProvider.class)
public abstract class ClientSuggestionProviderMixin {
    @Inject(method = "getOnlinePlayerNames", at = @At("RETURN"), cancellable = true)
    private void hex$realNames(CallbackInfoReturnable<Collection<String>> cir) {
        cir.setReturnValue(SuggestFeature.INSTANCE.playerNames(cir.getReturnValue()));
    }
}

package net.trilleo.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.trilleo.suggest.SuggestSession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Leaves out vanilla's usage hint ({@code <targets> [<message>]}) while Hex's list is standing in its place.
 *
 * <p>Vanilla draws the hint whenever its own list is not up, which is always while Hex's is. Only the drawing is
 * skipped: the hint itself is untouched, so it is there again the moment the list goes away. The same widget serves
 * the command block screen, where {@code SuggestSession} does not recognise it and nothing changes.
 */
@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixin {
    @Inject(method = "extractUsage", at = @At("HEAD"), cancellable = true)
    private void hex$hideUsage(GuiGraphicsExtractor extractor, CallbackInfo ci) {
        if (SuggestSession.INSTANCE.covers((CommandSuggestions) (Object) this)) {
            ci.cancel();
        }
    }
}

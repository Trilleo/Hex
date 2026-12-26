package net.trilleo.mixin;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.trilleo.suggest.FixSession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the key that accepts a correction from also typing itself.
 *
 * <p>The game reports a key twice, once as a key and once as the letter it types, and consuming the first does nothing
 * about the second. By default the key is the backtick, so without this every accepted correction would end in one.
 * Applies only to the chat box, and only to the one letter: see {@code FixSession.swallows}.
 */
@Mixin(EditBox.class)
public abstract class EditBoxMixin {
    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void hex$swallowAcceptKey(CharacterEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (FixSession.INSTANCE.swallows((EditBox) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}

package net.trilleo.mixin;

import net.minecraft.client.gui.components.EditBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes how far a text box has scrolled along its line.
 *
 * <p>{@code getScreenX} is public and looks like the answer to "where is this letter", but it measures from the start
 * of the line whether or not that is still in view, so in a long message it points somewhere past the box. Knowing the
 * first letter on screen is what lets a correction be underlined where the word really is.
 */
@Mixin(EditBox.class)
public interface EditBoxAccessor {
    @Accessor("displayPos")
    int hex$displayPos();
}

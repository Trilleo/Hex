package net.trilleo.config.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component

/**
 * A text field that shows the rest of a value in grey once its beginning has been typed, and takes it on Tab.
 *
 * For a row that is not one of [ConfigEntryList]'s and so has no room for that list's popup. A field in the settings
 * gets completion by passing `suggestions` to [net.trilleo.config.ConfigCategory.Builder.text] instead.
 *
 * @param candidates every value the field could hold. Asked again whenever the text changes.
 */
class CompletingEditBox(
    font: Font, width: Int, height: Int, label: Component, private val candidates: () -> List<String>,
) : EditBox(font, 0, 0, width, height, label) {
    private var completion: String? = null
    private var completedFor: String? = null

    override fun extractWidgetRenderState(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        val typed = if (isFocused) value else ""
        if (typed != completedFor) {
            completedFor = typed
            completion = if (typed.isBlank()) null else candidates()
                .filter { it.length > typed.length && it.startsWith(typed, ignoreCase = true) }.minByOrNull { it.length }
            setSuggestion(completion?.substring(typed.length))
        }
        super.extractWidgetRenderState(extractor, mouseX, mouseY, delta)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        val pick = completion
        if (event.key == InputConstants.KEY_TAB && isFocused && pick != null && value == completedFor) {
            value = pick
            moveCursorToEnd(false)
            return true
        }
        return super.keyPressed(event)
    }
}

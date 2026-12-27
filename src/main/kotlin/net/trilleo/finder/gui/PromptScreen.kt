package net.trilleo.finder.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component
import net.trilleo.finder.Carried
import net.trilleo.finder.FinderFeature
import net.trilleo.finder.ItemStore
import net.trilleo.finder.PlaceNames
import net.trilleo.finder.SackWithdrawal
import net.trilleo.finder.StackReader
import net.trilleo.finder.model.Found
import net.trilleo.finder.model.SackText
import net.trilleo.finder.model.StoredPlace

/** One text box with a few buttons under it. Enter confirms and Escape goes back. */
abstract class PromptScreen(protected val parent: Screen, title: Component, private val detail: Component, private var text: String) :
    Screen(title) {

    protected class Choice(val label: Component, val press: () -> Unit)

    protected lateinit var box: EditBox

    protected abstract val choices: List<Choice>

    /** Takes what was typed. */
    protected abstract fun confirm(text: String)

    protected open fun changed(text: String) {}

    protected val buttons = ArrayList<Button>()

    override fun init() {
        buttons.clear()
        box = EditBox(font, width / 2 - BOX_WIDTH / 2, height / 2 - 10, BOX_WIDTH, 20, title).apply {
            setMaxLength(FinderFeature.MOST_LABEL)
            value = text
            setResponder {
                text = it
                changed(it)
            }
        }
        addRenderableWidget(box)
        setInitialFocus(box)

        val all = choices + Choice(Component.translatable("gui.cancel")) { onClose() }
        val buttonWidth = minOf(MOST_BUTTON_WIDTH, (width - GAP * (all.size + 1)) / all.size)
        var x = width / 2 - (all.size * buttonWidth + (all.size - 1) * GAP) / 2
        for (choice in all) {
            val button = Button.builder(choice.label) { choice.press() }.bounds(x, height / 2 + 20, buttonWidth, 20).build()
            buttons += button
            addRenderableWidget(button)
            x += buttonWidth + GAP
        }
        changed(text)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (event.isConfirmation && box.isFocused) {
            confirm(box.value)
            return true
        }
        return super.keyPressed(event)
    }

    override fun extractBackground(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(extractor, mouseX, mouseY, delta)
        extractor.centeredText(font, title, width / 2, height / 2 - 44, 0xFFFFFFFF.toInt())
        extractor.centeredText(font, detail, width / 2, height / 2 - 28, 0xFFA0A0A0.toInt())
    }

    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun isPauseScreen(): Boolean = false

    private companion object {
        const val BOX_WIDTH = 200
        const val MOST_BUTTON_WIDTH = 90
        const val GAP = 6
    }
}

/** Gives an island chest a name, which the search then knows it by. */
class ChestNameScreen(parent: Screen, private val place: StoredPlace) :
    PromptScreen(parent, Component.translatable("hex.find.name.title"), PlaceNames.of(place), place.label) {

    override val choices: List<Choice> = listOf(
        Choice(Component.translatable("hex.find.name.save")) { confirm(box.value) },
        Choice(Component.translatable("hex.find.name.remove")) { confirm("") },
    )

    override fun confirm(text: String) {
        ItemStore.ledger.rename(place.key, text)
        onClose()
    }
}

/** Asks how much to take out of a sack. */
class SackTakeScreen(parent: Screen, private val found: Found) : PromptScreen(
    parent,
    Component.translatable("hex.find.amount.title", found.face.name),
    Component.translatable("hex.find.amount.detail", PlaceNames.number(found.count)),
    "",
) {
    override val choices: List<Choice> = listOf(
        Choice(Component.translatable("hex.find.take")) { confirm(box.value) },
        Choice(Component.translatable("hex.find.amount.fill")) { box.value = most().toString() },
    )

    /** What there is, or what fits if that is less. */
    private fun most(): Int {
        val room = Carried.room(minecraft, StackReader.stack(minecraft, found.face), found.face.id.orEmpty())
        return minOf(room.toLong(), found.count).toInt()
    }

    override fun changed(text: String) {
        buttons.firstOrNull()?.active = (SackText.number(text) ?: 0) > 0
    }

    override fun confirm(text: String) {
        val amount = SackText.number(text)?.takeIf { it > 0 } ?: return
        SackWithdrawal.take(found, amount)
        onClose()
    }
}

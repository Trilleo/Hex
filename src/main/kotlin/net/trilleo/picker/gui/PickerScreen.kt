package net.trilleo.picker.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component
import net.trilleo.picker.RowKey

/**
 * What the item picker and the location picker have in common: a search box, filters on the left, the list, and buttons
 * below. Laid out like the item finder.
 *
 * What is chosen is held here and written by Done, so Cancel and Escape leave the setting as it was, as in the sound
 * picker. A setting that takes one thing is done with a double click or Enter. One that takes several has a mark on each
 * line that is chosen.
 *
 * @param subject the setting's own label.
 * @param several whether more than one can be chosen.
 * @param optional whether nothing is an answer.
 */
abstract class PickerScreen<R : Any, F : Any>(
    private val parent: Screen?,
    title: Component,
    private val subject: Component,
    initial: List<String>,
    protected val several: Boolean,
    private val optional: Boolean,
    private val apply: (List<String>) -> Unit,
) : Screen(title) {

    protected val chosen: MutableList<String> = initial.toMutableList()

    /** The lines whose parts are shown below them. The same island or item on another line is not opened with it. */
    protected val open: MutableSet<RowKey<F>> = HashSet()

    protected abstract var filter: F
    protected var query: String = ""
        private set

    protected lateinit var list: PickList<R>
        private set
    private lateinit var search: EditBox
    private lateinit var tabs: Tabs
    private var doneButton: Button? = null
    private var shortcutButton: Button? = null

    // ---- what a picker fills in ------------------------------------------------------------------------

    protected abstract fun createList(x: Int, y: Int, width: Int, height: Int): PickList<R>
    protected abstract fun filters(): List<F>
    protected abstract fun filterName(filter: F): Component
    protected abstract fun rows(): List<R>
    protected abstract fun keyOf(row: R): RowKey<F>?
    protected abstract fun hint(): Component
    protected abstract val searchLabel: Component
    protected abstract fun same(a: String, b: String): Boolean
    protected abstract fun describe(chosen: List<String>): Component
    protected abstract fun remember(chosen: List<String>)

    /** Reads anew what there is to choose from. */
    protected abstract fun reload()

    /** The one button of this picker's own, and whether it can be pressed now. */
    protected abstract val shortcut: Component
    protected abstract val shortcutTooltip: Component
    protected abstract val noneLabel: Component
    protected abstract fun canUseShortcut(): Boolean
    protected abstract fun useShortcut()

    /** Whether [row] has others that can be shown below it. */
    protected abstract fun canOpen(row: R): Boolean

    /** Shows or hides what is below [row], right where it is. False when there is nothing. */
    protected fun toggleOpen(row: R): Boolean {
        val key = keyOf(row)?.takeIf { canOpen(row) } ?: return false
        if (!open.remove(key)) open += key
        refresh(keepPlace = true)
        return true
    }

    // ---- layout ----------------------------------------------------------------------------------------

    override fun init() {
        reload()
        val top = HEADER_HEIGHT
        val listHeight = height - HEADER_HEIGHT - FOOTER_HEIGHT
        tabs = Tabs(0, top, SIDEBAR_WIDTH, listHeight)
        list = createList(SIDEBAR_WIDTH, top, width - SIDEBAR_WIDTH, listHeight)

        val searchWidth = minOf(SEARCH_WIDTH, width / 2)
        search = EditBox(font, width - searchWidth - MARGIN, (HEADER_HEIGHT - 18) / 2, searchWidth, 18, searchLabel).apply {
            setHint(searchLabel)
            setMaxLength(100)
            value = query
            setResponder { text ->
                query = text
                stale = true
            }
        }
        addRenderableWidget(search)
        addRenderableWidget(tabs)
        addRenderableWidget(list)
        setInitialFocus(search)

        val y = height - FOOTER_HEIGHT + (FOOTER_HEIGHT - BUTTON_HEIGHT) / 2
        // Four buttons and the gaps between them always fit, whatever the scale of the interface.
        val room = (width - MARGIN * 2 - GAP * 3) / 4
        val buttonWidth = minOf(BUTTON_WIDTH, room)
        shortcutButton = addRenderableWidget(
            Button.builder(shortcut) { useShortcut() }.bounds(MARGIN, y, buttonWidth, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(shortcutTooltip)).build(),
        )
        if (optional) {
            addRenderableWidget(
                Button.builder(noneLabel) { chosen.clear(); changed() }.bounds(MARGIN + buttonWidth + GAP, y, buttonWidth, BUTTON_HEIGHT).build(),
            )
        }
        addRenderableWidget(
            Button.builder(Component.translatable("gui.cancel")) { onClose() }
                .bounds(width - MARGIN - buttonWidth * 2 - GAP, y, buttonWidth, BUTTON_HEIGHT).build(),
        )
        doneButton = addRenderableWidget(
            Button.builder(Component.translatable("gui.done")) { done() }.bounds(width - MARGIN - buttonWidth, y, buttonWidth, BUTTON_HEIGHT).build(),
        )
        refresh(keepPlace = false)
        chosen.firstOrNull()?.let(::reveal)
    }

    /** Whether something was typed since the lines were last worked out. That is done once per frame at most. */
    private var stale = false

    private fun settle() {
        if (stale) refresh(keepPlace = false)
    }

    /** Shows the lines again after anything that decides which they are has changed. */
    protected fun refresh(keepPlace: Boolean) {
        val moved = stale
        stale = false
        val filters = filters()
        if (filter !in filters) filter = filters.first()
        tabs.show(filters, Component.empty(), keepPlace = true)
        tabs.moveTo(filters.indexOf(filter))
        list.show(rows(), hint(), keepPlace && !moved)
        doneButton?.active = optional || chosen.isNotEmpty()
        shortcutButton?.active = canUseShortcut()
    }

    /** Goes to [page] and puts the cursor on the line for [value], which nothing typed before may hide. */
    protected fun show(page: F, value: String) {
        filter = page
        search.value = ""
        refresh(keepPlace = false)
        reveal(value)
    }

    /** What is chosen has changed, which the lines show by themselves unless they are about just that. */
    private fun changed() = refresh(keepPlace = true)

    /** Puts the cursor on the first line for [value], if there is one. */
    private fun reveal(value: String) {
        val index = list.rows.indexOfFirst { row -> keyOf(row)?.let { same(it.value, value) } == true }
        if (index >= 0) list.center(index)
    }

    // ---- choosing --------------------------------------------------------------------------------------

    protected fun isChosen(value: String): Boolean = chosen.any { same(it, value) }

    /** Chooses [value], or with [several] takes it back when it was chosen already. */
    protected fun choose(value: String) {
        val had = chosen.removeAll { same(it, value) }
        if (!several) chosen.clear()
        if (!several || !had) chosen += value
        changed()
    }

    /** A click on a line, or Enter. The second click of a double one is what finishes choosing a single thing. */
    protected fun pressed(row: R, doubled: Boolean) {
        val value = keyOf(row)?.value ?: return
        if (several) return choose(value)
        if (!isChosen(value)) choose(value)
        if (doubled) done()
    }

    private fun done() {
        if (!optional && chosen.isEmpty()) return
        remember(chosen.toList())
        apply(chosen.toList())
        minecraft.gui.setScreen(parent)
    }

    override fun extractRenderState(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        settle()
        super.extractRenderState(extractor, mouseX, mouseY, delta)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        settle()
        if (event.isConfirmation && event.hasControlDownWithQuirk()) {
            done()
            return true
        }
        if (search.isFocused) {
            if (list.navigate(event)) return true
            val row = list.current
            if (event.isConfirmation && row != null) {
                pressed(row, doubled = true)
                return true
            }
            // At the end of what was typed the right arrow has nothing left to do for the search box.
            if (event.isRight && search.cursorPosition == search.value.length && row != null && toggleOpen(row)) return true
        } else if (list.isFocused && (event.isRight || event.isLeft)) {
            list.current?.let { if (toggleOpen(it)) return true }
        }
        return super.keyPressed(event)
    }

    /** The filters, as a list of their own so that any number of them fits. */
    private inner class Tabs(x: Int, y: Int, width: Int, height: Int) :
        PickList<F>(x, y, width, height, TAB_HEIGHT, Component.translatable("hex.picker.filters")) {

        override fun press(row: F, x: Int, doubled: Boolean) {
            filter = row
            refresh(keepPlace = false)
        }

        override fun narrate(row: F): Component = filterName(row)

        override fun draw(extractor: GuiGraphicsExtractor, row: F, left: Int, top: Int, right: Int, hovered: Boolean, mouseX: Int, mouseY: Int) {
            line(extractor, filterName(row), left + 4, top + (TAB_HEIGHT - font.lineHeight) / 2 + 1, right - left - 4, if (row == filter) TEXT else SUB_TEXT)
        }
    }

    // ---- chrome ----------------------------------------------------------------------------------------

    override fun extractBackground(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(extractor, mouseX, mouseY, delta)
        extractor.fill(0, 0, width, HEADER_HEIGHT, PANEL_COLOR)
        extractor.fill(0, height - FOOTER_HEIGHT, width, height, PANEL_COLOR)
        extractor.horizontalLine(0, width, HEADER_HEIGHT - 1, DIVIDER_COLOR)
        extractor.horizontalLine(0, width, height - FOOTER_HEIGHT, DIVIDER_COLOR)
        extractor.verticalLine(SIDEBAR_WIDTH - 1, HEADER_HEIGHT, height - FOOTER_HEIGHT, DIVIDER_COLOR)

        val room = search.x - MARGIN * 2
        font.split(title, room).firstOrNull()?.let { extractor.text(font, it, MARGIN, HEADER_HEIGHT / 2 - font.lineHeight - 1, TITLE_COLOR) }
        val line = if (chosen.isEmpty() && !optional) subject else Component.translatable("hex.picker.chosen", subject, describe(chosen))
        font.split(line, room).firstOrNull()?.let { extractor.text(font, it, MARGIN, HEADER_HEIGHT / 2 + 2, SUBJECT_COLOR) }
    }

    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun isPauseScreen(): Boolean = false

    private companion object {
        const val SIDEBAR_WIDTH = 92
        const val HEADER_HEIGHT = 32
        const val FOOTER_HEIGHT = 30
        const val MARGIN = 6
        const val GAP = 4
        const val TAB_HEIGHT = 15
        const val SEARCH_WIDTH = 220
        const val BUTTON_WIDTH = 90
        const val BUTTON_HEIGHT = 20

        const val PANEL_COLOR = 0xC0101010.toInt()
        const val DIVIDER_COLOR = 0xFF404040.toInt()
        const val TITLE_COLOR = 0xFFFFFFFF.toInt()
        const val SUBJECT_COLOR = 0xFFA0A0A0.toInt()
    }
}

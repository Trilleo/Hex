package net.trilleo.picker.gui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractScrollArea
import net.minecraft.client.gui.narration.NarratedElementType
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import kotlin.math.abs

/**
 * A scrolling list of which only the rows on screen cost anything.
 *
 * Minecraft's own list keeps a widget for every row and lays them all out again whenever anything moves. That is fine
 * for a page of settings and far too slow for eight thousand items on every keystroke. Here a row is a plain value,
 * drawn when it is in view and otherwise not looked at.
 *
 * One row has the cursor. The keyboard moves it, from the search box too, which is what makes "type, arrow down, Enter"
 * work without the box ever losing the focus.
 */
abstract class PickList<R : Any>(x: Int, y: Int, width: Int, height: Int, private val rowHeight: Int, label: Component) :
    AbstractScrollArea(x, y, width, height, label, defaultSettings(rowHeight)) {

    protected val font: Font get() = Minecraft.getInstance().font

    var rows: List<R> = emptyList()
        private set

    /** The row the keyboard is on, or -1. */
    var cursor: Int = -1
        private set

    /** Shown in place of rows when there are none. */
    private var hint: Component = Component.empty()

    val current: R? get() = rows.getOrNull(cursor)

    /** Draws [row] with its top left corner at [left], [top]. Its right edge is [right]. */
    protected abstract fun draw(extractor: GuiGraphicsExtractor, row: R, left: Int, top: Int, right: Int, hovered: Boolean, mouseX: Int, mouseY: Int)

    /** [row] was clicked, [x] pixels from its left edge. */
    protected abstract fun press(row: R, x: Int, doubled: Boolean)

    /** Whether the cursor may rest on [row]. It skips headings. */
    protected open fun canChoose(row: R): Boolean = true

    protected abstract fun narrate(row: R): Component

    /** What [row] is recognised by once the rows have been worked out anew, or null when it need not be. */
    protected open fun keyOf(row: R): Any? = row

    /** Called once before the rows of a frame are drawn. */
    protected open fun beginFrame() = Unit

    /**
     * Replaces the rows. [keepPlace] is for the same list with something in it changed: the cursor stays on its row, and
     * the row where it is on the screen, also when there are more or fewer above it now. A new search starts at the top,
     * with the cursor on its best result.
     */
    fun show(rows: List<R>, hint: Component, keepPlace: Boolean) {
        val scroll = scrollAmount()
        val before = cursor
        val key = current?.let(::keyOf)
        this.rows = rows
        this.hint = hint
        if (!keepPlace) {
            cursor = rows.indexOfFirst(::canChoose)
            setScrollAmount(0.0)
            return
        }
        val now = if (key == null) -1 else indexOf(key, before)
        cursor = if (now >= 0) now else nearest(before)
        // At the top there is nothing to hold still, and what is new there should be seen.
        val moved = if (now >= 0 && scroll > 0) now - before else 0
        setScrollAmount(scroll + moved * rowHeight)
    }

    /** The row with this [key], which most of the time is still at [before]. */
    private fun indexOf(key: Any, before: Int): Int =
        if (rows.getOrNull(before)?.let(::keyOf) == key) before else rows.indexOfFirst { keyOf(it) == key }

    /** The row to go on from when the one at [before] is gone: what has taken its place, or else the last one above. */
    private fun nearest(before: Int): Int {
        if (before < 0) return rows.indexOfFirst(::canChoose)
        return (before until rows.size).firstOrNull { canChoose(rows[it]) }
            ?: (minOf(before, rows.size) - 1 downTo 0).firstOrNull { canChoose(rows[it]) } ?: -1
    }

    /** Moves the cursor by [steps] rows it may rest on. */
    fun move(steps: Int) {
        if (rows.isEmpty() || steps == 0) return
        val by = if (steps > 0) 1 else -1
        var at = cursor
        var left = abs(steps)
        var next = at + by
        while (left > 0 && next in rows.indices) {
            if (canChoose(rows[next])) {
                at = next
                left--
            }
            next += by
        }
        if (at in rows.indices) moveTo(at)
    }

    fun moveTo(index: Int) {
        cursor = index
        reveal(index)
    }

    /** Scrolls just far enough for the row to be in view. */
    private fun reveal(index: Int) {
        val top = index * rowHeight
        val bottom = top + rowHeight + PADDING * 2
        // At the first row the heading above it should be seen as well.
        if (index <= 1) setScrollAmount(0.0)
        else if (top < scrollAmount()) setScrollAmount(top.toDouble())
        else if (bottom > scrollAmount() + height) setScrollAmount((bottom - height).toDouble())
    }

    /** Scrolls the row into the middle, for opening on what is already chosen. */
    fun center(index: Int) {
        if (index !in rows.indices) return
        cursor = index
        setScrollAmount((index * rowHeight + rowHeight / 2 - height / 2).toDouble())
    }

    fun pageSize(): Int = (height / rowHeight - 1).coerceAtLeast(1)

    override fun contentHeight(): Int = rows.size * rowHeight + PADDING * 2

    private fun rowRight(): Int = right - scrollbarWidth() - PADDING

    private fun rowAt(x: Double, y: Double): Int {
        if (x < this.x || x >= rowRight() || y < this.y || y >= bottom) return -1
        val at = ((y - this.y - PADDING + scrollAmount()) / rowHeight)
        return if (at < 0) -1 else at.toInt().takeIf { it in rows.indices } ?: -1
    }

    override fun extractWidgetRenderState(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        extractor.fill(x, y, right, bottom, BACKGROUND)
        extractor.enableScissor(x, y, right, bottom)
        beginFrame()
        val scroll = scrollAmount().toInt()
        val hovered = if (isMouseOver(mouseX.toDouble(), mouseY.toDouble())) rowAt(mouseX.toDouble(), mouseY.toDouble()) else -1
        val first = ((scroll - PADDING) / rowHeight).coerceAtLeast(0)
        for (i in first until rows.size) {
            val top = y + PADDING + i * rowHeight - scroll
            if (top >= bottom) break
            val row = rows[i]
            if (canChoose(row)) {
                if (i == cursor) extractor.fill(x + 1, top, rowRight(), top + rowHeight, if (isFocused) CURSOR_FOCUSED else CURSOR)
                else if (i == hovered) extractor.fill(x + 1, top, rowRight(), top + rowHeight, HOVER)
            }
            draw(extractor, row, x + PADDING, top, rowRight() - PADDING, i == hovered, mouseX, mouseY)
        }
        if (rows.isEmpty()) {
            val lines = font.split(hint, (width - PADDING * 6).coerceAtLeast(40))
            var top = y + (height - lines.size * (font.lineHeight + 2)) / 2
            for (line in lines) {
                extractor.text(font, line, x + (width - font.width(line)) / 2, top, HINT)
                top += font.lineHeight + 2
            }
        }
        extractor.disableScissor()
        extractScrollbar(extractor, mouseX, mouseY)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubled: Boolean): Boolean {
        if (!isActive || !visible) return false
        if (updateScrolling(event)) return true
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false
        val index = rowAt(event.x(), event.y())
        val row = rows.getOrNull(index)?.takeIf(::canChoose) ?: return false
        playDownSound(Minecraft.getInstance().soundManager)
        // To Minecraft any two quick clicks are a double one, even on two different rows.
        val again = doubled && index == cursor
        cursor = index
        press(row, (event.x() - x - PADDING).toInt(), again)
        return true
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (navigate(event)) return true
        val row = current
        if (row != null && (event.isConfirmation || event.key == InputConstants.KEY_SPACE)) {
            press(row, NO_X, doubled = event.isConfirmation)
            return true
        }
        return super.keyPressed(event)
    }

    /** Takes the keys that move the cursor. The search box hands them on, since they mean nothing to it. */
    fun navigate(event: KeyEvent): Boolean {
        when (event.key) {
            InputConstants.KEY_DOWN -> move(1)
            InputConstants.KEY_UP -> move(-1)
            InputConstants.KEY_PAGEDOWN -> move(pageSize())
            InputConstants.KEY_PAGEUP -> move(-pageSize())
            else -> return false
        }
        return true
    }

    override fun updateWidgetNarration(output: NarrationElementOutput) {
        output.add(NarratedElementType.TITLE, message)
        current?.let { output.add(NarratedElementType.POSITION, narrate(it)) }
    }

    // ---- drawing helpers -------------------------------------------------------------------------------

    /** One line of [text], cut off where it no longer fits. */
    protected fun line(extractor: GuiGraphicsExtractor, text: Component, x: Int, y: Int, room: Int, color: Int) {
        if (room <= 0) return
        if (font.width(text) <= room) {
            extractor.text(font, text, x, y, color)
            return
        }
        val dots = font.width("…")
        val cut = font.substrByWidth(text, (room - dots).coerceAtLeast(0))
        val line = Language.getInstance().getVisualOrder(cut)
        extractor.text(font, line, x, y, color)
        extractor.text(font, "…", x + font.width(line), y, color)
    }

    companion object {
        /** Stands for a press of a key, which happens nowhere in particular. */
        const val NO_X = Int.MAX_VALUE

        const val PADDING = 2
        const val TEXT = 0xFFFFFFFF.toInt()
        const val SUB_TEXT = 0xFF909090.toInt()
        const val HEADING = 0xFFFFD25F.toInt()
        const val GOOD = 0xFF80E080.toInt()

        private const val BACKGROUND = 0x60000000
        private const val HOVER = 0x20FFFFFF
        private const val CURSOR = 0x50808080
        private const val CURSOR_FOCUSED = 0x803A5A8A.toInt()
        private const val HINT = 0xFFA0A0A0.toInt()
    }
}

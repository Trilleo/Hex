package net.trilleo.suggest.ui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.network.chat.Component
import net.trilleo.config.KeyCombo
import net.trilleo.keybind.KeybindFormat
import net.trilleo.mixin.EditBoxAccessor
import net.trilleo.suggest.correct.Correction
import net.trilleo.suggest.correct.Mistake

/**
 * Draws a correction: a wavy line under what is wrong, and above the box the key to press and what it would write.
 *
 * What to say is worked out when the correction changes, by [offer], and only drawn after that; see [SuggestOverlay]
 * for why. Red is for a word that does not exist and blue for one that is the wrong one, as in every word processor.
 */
object FixOverlay {
    private class Piece(val text: String, val color: Int, val width: Int)

    private var key = ""
    private var keyWidth = 0
    private var pieces: List<Piece> = emptyList()
    private var kind = ""
    private var kindWidth = 0

    // Where it was last drawn, for clicks.
    private var left = 0
    private var top = 0
    private var right = 0

    /** Prepares [correction] for drawing, in no more than [available] pixels if that can be helped. */
    fun offer(correction: Correction, combo: KeyCombo, available: Int) {
        val font = Minecraft.getInstance().font
        label(combo, font)
        kind = correction.edits.map { it.mistake }.distinct().singleOrNull()?.let { Component.translatable(it.labelKey).string }.orEmpty()
        kindWidth = if (kind.isEmpty()) 0 else GAP + font.width(kind)

        val room = available - PADDING * 2 - keyWidth - GAP - kindWidth
        val whole = whole(correction, font)
        pieces = if (whole.sumOf { it.width } <= room) whole else changes(correction, font, room)
    }

    /** Says that the key would now take the correction out again. */
    fun offerUndo(combo: KeyCombo) {
        val font = Minecraft.getInstance().font
        label(combo, font)
        pieces = listOf(piece(Component.translatable("hex.suggest.fix.undo").string, KEPT, font))
        kind = ""
        kindWidth = 0
    }

    fun clear() {
        pieces = emptyList()
        right = left
    }

    fun contains(x: Double, y: Double): Boolean = x >= left && x < right && y >= top && y < top + HEIGHT

    private fun label(combo: KeyCombo, font: Font) {
        key = if (combo.scancode == InputConstants.UNKNOWN.value) "" else buildString {
            if (combo.ctrl) append("Ctrl+")
            if (combo.shift) append("Shift+")
            if (combo.alt) append("Alt+")
            append(KeybindFormat.keyName(combo.scancode))
        }
        keyWidth = if (key.isEmpty()) 0 else font.width(key) + KEY_PADDING * 2
    }

    /** The line as it would read, with what changes picked out. */
    private fun whole(correction: Correction, font: Font): List<Piece> = buildList {
        var at = 0
        fun kept(end: Int) {
            if (end > at) add(piece(correction.line.substring(at, end), KEPT, font))
        }
        correction.edits.forEach { edit ->
            kept(edit.start)
            if (edit.text.isNotEmpty()) add(piece(edit.text, CHANGED, font))
            at = edit.end
        }
        kept(correction.line.length)
    }

    /** Only the changes, for a line too long to repeat: `teh → the`. As many as fit. */
    private fun changes(correction: Correction, font: Font, room: Int): List<Piece> = buildList {
        var used = 0
        correction.edits.forEachIndexed { i, edit ->
            val change = listOf(
                piece((if (i > 0) "  " else "") + correction.line.substring(edit.start, edit.end).trim(), WRONG, font),
                piece(" → ", KEPT, font),
                piece(edit.text.ifEmpty { "✕" }, CHANGED, font),
            )
            val width = change.sumOf { it.width }
            if (i > 0 && used + width > room - font.width(MORE)) {
                add(piece(MORE, KEPT, font))
                return@buildList
            }
            addAll(change)
            used += width
        }
    }

    private fun piece(text: String, color: Int, font: Font) = Piece(text, color, font.width(text))

    /** @param above how many pixels over the box are already taken, by a list. */
    fun draw(extractor: GuiGraphicsExtractor, box: EditBox, correction: Correction?, above: Int) {
        if (pieces.isEmpty()) return
        val font = Minecraft.getInstance().font
        if (correction != null) underline(extractor, box, correction, font)

        left = (box.getScreenX(0) - PADDING).coerceAtLeast(0)
        top = box.y - above - HEIGHT - MARGIN
        var x = left + PADDING
        val y = top + 2
        right = x + keyWidth + (if (keyWidth > 0) GAP else 0) + pieces.sumOf { it.width } + kindWidth + PADDING
        extractor.fill(left, top, right, top + HEIGHT, BACKGROUND)

        if (key.isNotEmpty()) {
            extractor.fill(x, top + 1, x + keyWidth, top + HEIGHT - 1, KEY_FILL)
            extractor.text(font, key, x + KEY_PADDING, y, KEY)
            x += keyWidth + GAP
        }
        pieces.forEach { piece ->
            extractor.text(font, piece.text, x, y, piece.color)
            x += piece.width
        }
        if (kind.isNotEmpty()) extractor.text(font, kind, x + GAP, y, KIND)
    }

    private fun underline(extractor: GuiGraphicsExtractor, box: EditBox, correction: Correction, font: Font) {
        // A line longer than the box is scrolled along, and only the box knows how far.
        val scrolled = (box as EditBoxAccessor).`hex$displayPos`().coerceIn(0, correction.line.length)
        val limit = box.x + box.innerWidth
        correction.edits.forEach { edit ->
            if (edit.end <= scrolled || edit.end == edit.start) return@forEach
            val from = box.x + font.width(correction.line.substring(scrolled, maxOf(edit.start, scrolled)))
            val to = minOf(box.x + font.width(correction.line.substring(scrolled, edit.end)), limit)
            val color = if (edit.mistake == Mistake.GRAMMAR) GRAMMAR else SPELLING
            for (x in from until to step 2) {
                val y = box.y + BASELINE + if ((x - from) / 2 % 2 == 0) 1 else 0
                extractor.fill(x, y, minOf(x + 2, to), y + 1, color)
            }
        }
    }

    private const val HEIGHT = 12
    private const val PADDING = 2
    private const val KEY_PADDING = 3
    private const val GAP = 6

    /** Keeps it clear of the list's dotted edge, or of the box itself. */
    private const val MARGIN = 2

    /** Just under the letters, in the space their tails leave. */
    private const val BASELINE = 9

    private const val MORE = "  …"

    private const val BACKGROUND = 0xD0000000.toInt()
    private const val KEY_FILL = 0xFF3C3C3C.toInt()
    private const val KEY = 0xFFFFFF55.toInt()
    private const val KEPT = 0xFFAAAAAA.toInt()
    private const val CHANGED = 0xFF55FF55.toInt()
    private const val WRONG = 0xFFFF7777.toInt()
    private const val KIND = 0xFF7A7A7A.toInt()
    private const val SPELLING = 0xFFFF5555.toInt()
    private const val GRAMMAR = 0xFF55AAFF.toInt()
}

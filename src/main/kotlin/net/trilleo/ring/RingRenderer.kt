package net.trilleo.ring

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.trilleo.color.ColorValue
import net.trilleo.notebook.NoteIcon
import net.trilleo.ring.model.RingSlice
import net.trilleo.ring.model.SliceKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws the open ring around the crosshair, from the feature's frame hook — so F1 hides it with the rest of the
 * HUD, as it does every overlay in the mod.
 *
 * A frame callback: it reads [RingState] and the settings and draws, nothing more. The slice under the pointer
 * grows outwards a little and takes the highlight colour, and the middle names it in full, because a label on
 * a narrow slice is necessarily cut short.
 */
object RingRenderer {

    fun draw(extractor: GuiGraphicsExtractor) {
        if (!RingState.visible) return
        val mc = Minecraft.getInstance()
        val font = mc.font
        val settings = RingConfig.settings

        val cx = extractor.guiWidth() / 2f
        val cy = extractor.guiHeight() / 2f
        val outer = RingState.radius.toFloat()
        val inner = RingState.deadZone.toFloat()
        val entries = RingState.entries
        val hovered = RingState.hovered
        val scissor = extractor.scissorStack.peek()

        val background = fillOf(settings.background, DEFAULT_BACKGROUND)
        val highlight = fillOf(settings.highlight, DEFAULT_HIGHLIGHT)

        if (entries.isEmpty()) {
            segment(extractor, cx, cy, inner, outer, 0.0, TAU, background, scissor)
            centre(extractor, font, cx, cy, Component.translatable("hex.ring.empty"), null)
            return
        }

        val count = entries.size
        val span = TAU / count
        // A sliver between slices, in angle terms a fixed width at the outer edge whatever the radius.
        val gap = if (count == 1) 0.0 else GAP_PX / outer

        entries.forEachIndexed { i, entry ->
            val mid = RingGeometry.centreOf(i, count)
            val from = if (count == 1) 0.0 else mid - span / 2 + gap / 2
            val to = if (count == 1) TAU else mid + span / 2 - gap / 2
            val isHovered = i == hovered
            val color = when {
                isHovered -> highlight
                entry == null -> darker(background)
                entry.color.isNotBlank() -> ColorValue.withAlpha(
                    ColorValue.resolve(entry.color, background),
                    ColorValue.alphaOf(background),
                )

                else -> background
            }
            val reach = if (isHovered) outer + POP else outer
            segment(extractor, cx, cy, inner, reach, from, to, color, scissor)
        }

        // Content goes on top of every segment, so it is drawn in a second pass.
        val middle = (inner + outer) / 2.0
        entries.forEachIndexed { i, entry ->
            val angle = RingGeometry.centreOf(i, count)
            val x = (cx + sin(angle) * middle).toInt()
            val y = (cy - cos(angle) * middle).toInt()
            if (entry == null) {
                extractor.centeredText(font, BACK_ARROW, x, y - font.lineHeight / 2, TEXT_COLOR)
                return@forEachIndexed
            }
            val stack = if (entry.icon.isBlank()) null else NoteIcon.resolve(entry.icon)
            if (stack != null) {
                extractor.item(stack, x - 8, y - 8)
            } else if (RingConfig.labels) {
                // The chord across the slice at this radius, less a margin, is all the room a label has.
                val room = (2 * middle * sin(minOf(span, PI) / 2) * 0.85).toInt().coerceIn(20, MAX_LABEL)
                val text = fit(font, nameOf(entry).string, room)
                extractor.centeredText(font, text, x, y - font.lineHeight / 2, TEXT_COLOR)
            }
        }

        val entry = entries.getOrNull(hovered)
        when {
            hovered < 0 -> centre(extractor, font, cx, cy, Component.literal(RingState.current?.name.orEmpty()), null)
            entry == null -> centre(extractor, font, cx, cy, Component.translatable("hex.ring.back"), null)
            else -> centre(extractor, font, cx, cy, nameOf(entry), detailOf(entry))
        }

        // The pointer itself, so the player can see how far a flick has gone and how close the next slice is.
        if (hovered >= 0) {
            val px = (cx + RingState.pointerX).toInt()
            val py = (cy + RingState.pointerY).toInt()
            extractor.fill(px - 1, py - 1, px + 2, py + 2, POINTER_COLOR)
        }
    }

    /** What a slice is called: its label, else its first command, else a placeholder. */
    fun nameOf(slice: RingSlice): Component {
        if (slice.label.isNotBlank()) return Component.literal(slice.label)
        if (slice.kind == SliceKind.SUB_RING) {
            RingConfig.byId(slice.subRing)?.let { return Component.literal(it.name) }
        } else {
            slice.firstCommand()?.let { return Component.literal(it) }
        }
        return Component.translatable("hex.ring.unnamed")
    }

    /** The second line in the middle: what choosing the slice does. */
    private fun detailOf(slice: RingSlice): Component? = when (slice.kind) {
        SliceKind.COMMANDS -> {
            val commands = slice.actions.filter { it.command.isNotBlank() }
            when {
                commands.isEmpty() -> Component.translatable("hex.ring.no_commands")
                // The label already says the command when there is no label, so do not say it twice.
                slice.label.isBlank() && commands.size == 1 -> null
                commands.size == 1 -> Component.literal(commands[0].command.trim())
                else -> Component.translatable("hex.ring.more_commands", commands[0].command.trim(), commands.size - 1)
            }
        }

        SliceKind.SUB_RING -> {
            val target = RingConfig.byId(slice.subRing)
            if (target == null) {
                Component.translatable("hex.ring.missing_ring")
            } else {
                Component.translatable("hex.ring.opens", target.name)
            }
        }
    }

    private fun centre(
        extractor: GuiGraphicsExtractor,
        font: Font,
        cx: Float,
        cy: Float,
        title: Component,
        detail: Component?,
    ) {
        val room = (RingState.deadZone * 2 * 0.9).toInt().coerceAtLeast(40)
        val x = cx.toInt()
        val lines = if (detail == null) 1 else 2
        var y = cy.toInt() - (lines * (font.lineHeight + 1)) / 2
        extractor.centeredText(font, fit(font, title.string, room), x, y, TEXT_COLOR)
        if (detail != null) {
            y += font.lineHeight + 1
            extractor.centeredText(font, fit(font, detail.string, room), x, y, DETAIL_COLOR)
        }
    }

    private fun segment(
        extractor: GuiGraphicsExtractor,
        cx: Float,
        cy: Float,
        inner: Float,
        outer: Float,
        from: Double,
        to: Double,
        color: Int,
        scissor: net.minecraft.client.gui.navigation.ScreenRectangle?,
    ) {
        extractor.guiRenderState.addGuiElement(
            RingSegmentRenderState(extractor.pose(), cx, cy, inner, outer, from, to, color, scissor),
        )
    }

    /** [text] cut to [room] pixels with an ellipsis, or whole when it fits. */
    private fun fit(font: Font, text: String, room: Int): String {
        if (font.width(text) <= room) return text
        return font.plainSubstrByWidth(text, (room - font.width(ELLIPSIS)).coerceAtLeast(0)) + ELLIPSIS
    }

    /**
     * A colour setting as a fill. Chroma resolves opaque, which would turn a translucent ring solid the moment it
     * started to flow, so it keeps the translucency of the stock colour instead.
     */
    private fun fillOf(spec: String, fallback: Int): Int {
        val argb = ColorValue.resolve(spec, fallback)
        return if (ColorValue.isChroma(spec)) ColorValue.withAlpha(argb, ColorValue.alphaOf(fallback)) else argb
    }

    private fun darker(argb: Int): Int {
        val r = ((argb shr 16) and 0xFF) * 6 / 10
        val g = ((argb shr 8) and 0xFF) * 6 / 10
        val b = (argb and 0xFF) * 6 / 10
        return (argb and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
    }

    private const val TAU = 2.0 * PI
    private const val GAP_PX = 2.0
    private const val POP = 5f
    private const val MAX_LABEL = 72

    private val DEFAULT_BACKGROUND = 0xB0101010.toInt()
    private val DEFAULT_HIGHLIGHT = 0xC04A90E2.toInt()
    private const val TEXT_COLOR = 0xFFFFFFFF.toInt()
    private const val DETAIL_COLOR = 0xFFB0B0B0.toInt()
    private const val POINTER_COLOR = 0xE0FFFFFF.toInt()

    /** Not language: an arrow. */
    private const val BACK_ARROW = "◀"
    private const val ELLIPSIS = "…"
}

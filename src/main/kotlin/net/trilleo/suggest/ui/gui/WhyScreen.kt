package net.trilleo.suggest.ui.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.ContextSources
import net.trilleo.suggest.model.Ranker
import net.trilleo.suggest.model.SuggestModel
import net.trilleo.suggest.model.Weights
import net.trilleo.suggest.ui.ContextText
import net.trilleo.suggest.ui.RefusalText
import java.util.*
import kotlin.math.abs

/**
 * The arithmetic behind one suggestion, in full.
 *
 * Every number that went into the score is here, with its name, its value, the weight applied to it and the product —
 * which is to say, the entire model, for this one line, at this one moment.
 *
 * This exists because a ranker that learns is only trustworthy if it is checkable. "Habit +1.4, context
 * +0.9 (island: dwarven mines)" is something a player can agree or disagree with; a suggestion that simply
 * appears is something they can only tolerate. It is also the debugging tool — the same view
 * `/hexa suggest why` prints, and the reason that command exists at all.
 *
 * The context shown is read live rather than remembered, so opening this from the hub and opening it from the
 * dungeon give genuinely different answers. That is the point: the question is not "why was this suggested
 * once" but "why would this be suggested here".
 */
class WhyScreen(private val parent: Screen?, private val key: String) :
    Screen(Component.translatable("hex.suggest.why.title")) {

    /** One line of a column: what it is, what it came to, and how that was arrived at. */
    private class Line(val label: Component, val color: Int, val value: String = "", val detail: String = "")

    private var heading: Component = Component.empty()
    private var signals: List<Line> = emptyList()
    private var surroundings: List<Line> = emptyList()

    override fun init() {
        val spelled = SuggestModel.stat(key)?.text ?: key
        addRenderableWidget(StringWidget(MARGIN, 10, width - MARGIN * 2, 12, Component.literal("/$spelled"), font))
        addRenderableWidget(
            Button.builder(Component.translatable("hex.suggest.done")) { onClose() }
                .bounds(width / 2 - 50, height - 28, 100, 20).build(),
        )
        build()
    }

    /**
     * Assembles the whole explanation once, on open.
     *
     * Once rather than per frame because this walks the model — a naive-Bayes pass over every context feature and
     * a fresh context snapshot with its dozen tag reads. None of it changes while the screen is open, and
     * doing it per frame would make a static page the most expensive thing in the mod.
     */
    private fun build() {
        val now = System.currentTimeMillis()
        val context = ContextSources.snapshot(Minecraft.getInstance())

        // Ranked against the field it would actually compete in, so the confidence figure means what it
        // means everywhere else: how far ahead of the alternatives this is, not how large its score is.
        val ranked = Ranker.rank(key, context, limit = RANK_FIELD, now = now)
        val candidate = ranked.firstOrNull { it.key == key } ?: Ranker.evaluate(key, context, now)
        val explanation = Ranker.explain(candidate, ranked.ifEmpty { listOf(candidate) }, context, now)

        val refusal = explanation.refusal
        heading = if (refusal != null) {
            Component.translatable("hex.suggest.why.held", RefusalText.reason(refusal))
        } else {
            Component.translatable(
                "hex.suggest.why.score", format("%.2f", explanation.score),
                format("%.0f%%", explanation.probability * 100),
            )
        }

        // Only what took part. A signal that contributed nothing says nothing, and there are enough of them to push
        // the ones that did off the bottom of the screen.
        signals = listOf(Line(Component.translatable("hex.suggest.why.signals"), HEADING)) +
                explanation.terms.filter { abs(it.contribution) >= NEGLIGIBLE }.map { term ->
                    Line(
                        Component.translatable(Weights.labelKey(term.signal)), BODY,
                        format("%+.2f", term.contribution),
                        "${format("%.2f", term.value)} × ${format("%.2f", term.weight)}",
                    )
                }

        val around = mutableListOf(Line(Component.translatable("hex.suggest.why.context"), HEADING))
        if (explanation.context.isEmpty()) {
            around += Line(Component.translatable("hex.suggest.why.no_context"), MUTED)
        }
        explanation.context.take(MAX_CONTEXT).forEach { (feature, value) ->
            around += Line(
                Component.translatable(ContextSnapshot.labelKey(feature)), if (value > 0) BODY else MUTED,
                format("%+.2f", value), ContextText.value(feature, context[feature]).string,
            )
        }
        explanation.routine?.let { (first, second) ->
            around += Line(Component.translatable("hex.suggest.why.routine", "/$first", "/$second"), BODY)
        }
        surroundings = around
    }

    private fun format(pattern: String, value: Double): String = String.format(Locale.ROOT, pattern, value)

    override fun extractBackground(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractBackground(extractor, mouseX, mouseY, delta)
        extractor.text(font, heading, MARGIN, TOP, HEADING)
        // The signals get the larger share: their labels are sentences, the surroundings' are single words.
        val room = width - MARGIN * 2 - COLUMN_GAP
        val left = room * 3 / 5
        drawColumn(extractor, signals, MARGIN, left, wholeDetail = true)
        drawColumn(extractor, surroundings, MARGIN + left + COLUMN_GAP, room - left, wholeDetail = false)
    }

    /**
     * @param wholeDetail leave the details out of the column altogether when one would not fit. Half of a
     *   multiplication says nothing, while the start of an island's name still says which.
     */
    private fun drawColumn(
        extractor: GuiGraphicsExtractor, lines: List<Line>, left: Int, width: Int, wholeDetail: Boolean,
    ) {
        // As wide as the widest label, so the figures line up under one another in every language.
        val labels = lines.filter { it.value.isNotEmpty() }.maxOfOrNull { font.width(it.label) } ?: 0
        val figure = (left + labels + FIGURE_WIDTH).coerceAtMost(left + width)
        val detailRoom = left + width - figure - DETAIL_GAP
        val details = !wholeDetail || lines.all { font.width(it.detail) <= detailRoom }
        var y = TOP + LINE_HEIGHT * 2
        lines.forEach { line ->
            val room = if (line.value.isEmpty()) width else figure - left - FIGURE_WIDTH
            extractor.text(font, fit(line.label.string, room), left, y, line.color)
            if (line.value.isNotEmpty()) {
                extractor.text(font, line.value, figure - font.width(line.value), y, line.color)
                if (details) extractor.text(font, fit(line.detail, detailRoom), figure + DETAIL_GAP, y, MUTED)
            }
            y += LINE_HEIGHT
        }
    }

    private fun fit(text: String, room: Int): String =
        if (font.width(text) <= room) text else font.plainSubstrByWidth(text, (room - font.width("…")).coerceAtLeast(0)) + "…"

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 30
        const val LINE_HEIGHT = 11

        const val HEADING = 0xFFFFFFFF.toInt()
        const val BODY = 0xFFC0C0C0.toInt()
        const val MUTED = 0xFF7A7A7A.toInt()

        /** Wide enough that the confidence figure is meaningful, small enough to stay cheap. */
        const val RANK_FIELD = 12

        const val MAX_CONTEXT = 8
        const val NEGLIGIBLE = 0.01

        const val COLUMN_GAP = 16
        const val FIGURE_WIDTH = 38
        const val DETAIL_GAP = 6
    }
}

package net.trilleo.config.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.InputWithModifiers
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup

/**
 * The left side of [HexConfigScreen]: a header for every [ConfigGroup], and the tabs of the one that is open.
 *
 * Only one group is open at a time. That is what keeps the list short however many features the mod grows:
 * opening a group closes the one before it, and clicking the open one closes it too.
 *
 * The screen keeps one of these for as long as it is open and calls [build] whenever it makes its widgets anew,
 * so the open group and the scroll position survive a rebuild.
 */
class ConfigSidebar(private val onSelect: (ConfigCategory) -> Unit) {

    private class Tab(val category: ConfigCategory, val button: Button)

    private class Section(val group: ConfigGroup, val header: GroupHeader, val tabs: List<Tab>)

    private var sections: List<Section> = emptyList()
    private var openGroup: ConfigGroup? = null

    /** Index of the topmost row shown, among the headers and the open group's tabs. */
    private var first = 0

    private var top = 0
    private var bottom = 0

    /** Makes the widgets for [categories] between [top] and [bottom], handing each to [add] from top to bottom. */
    fun build(categories: List<ConfigCategory>, top: Int, bottom: Int, add: (AbstractWidget) -> Unit) {
        this.top = top
        this.bottom = bottom
        sections = ConfigGroup.entries.mapNotNull { group ->
            val members = categories.filter { it.group == group }
            if (members.isEmpty()) return@mapNotNull null
            val header = GroupHeader(group) { toggle(group) }.also(add)
            Section(group, header, members.map { category ->
                val button = Button.builder(category.title) { onSelect(category) }
                    .bounds(MARGIN + INDENT, top, WIDTH - MARGIN * 2 - INDENT, TAB_HEIGHT)
                    .build()
                add(button)
                Tab(category, button)
            })
        }
        layout()
    }

    /** Opens the group [category] is in, so that its tab can be seen. */
    fun open(category: ConfigCategory) {
        openGroup = category.group
        reveal(category)
    }

    /** Scrolls just far enough to show the tab of [category], if its group is open. */
    fun reveal(category: ConfigCategory) {
        val tab = sections.flatMap { it.tabs }.firstOrNull { it.category === category } ?: return
        val index = rows().indexOf(tab.button)
        if (index >= 0) scrollTo(index, index)
    }

    /**
     * Shows which tab is [selected], or none while a search spans them all.
     *
     * The tab reads as selected by being non-interactive, matching the rest of the game's menus. Its group's name
     * is lit as well, so the player still sees where they are with that group closed.
     */
    fun refresh(selected: ConfigCategory?) {
        for (section in sections) {
            section.header.current = selected != null && selected.group == section.group
            section.tabs.forEach { it.button.active = it.category !== selected }
        }
    }

    fun scroll(rows: Int) {
        first += rows
        layout()
    }

    private fun toggle(group: ConfigGroup) {
        openGroup = if (openGroup == group) null else group
        val section = sections.firstOrNull { it.group == group } ?: return
        val header = rows().indexOf(section.header)
        scrollTo(header, header + if (openGroup == group) section.tabs.size else 0)
    }

    private fun scrollTo(from: Int, to: Int) {
        first = SidebarRows.reveal(heights(), first, room(), from, to)
        layout()
    }

    /** Every row that could be on screen: the headers, and the tabs of the open group beneath theirs. */
    private fun rows(): List<AbstractWidget> = sections.flatMap { section ->
        listOf(section.header) + if (section.group == openGroup) section.tabs.map { it.button } else emptyList()
    }

    private fun heights(): List<Int> = rows().map { it.height + GAP }

    /** The gap below the last row needs no room of its own. */
    private fun room(): Int = bottom - top + GAP

    /**
     * Places the rows that fit and hides everything else.
     *
     * Hiding the rest matters beyond tidiness: since Minecraft 26.3 a label drawn entirely outside the window
     * crashes the game.
     */
    private fun layout() {
        val rows = rows()
        val heights = heights()
        first = first.coerceIn(0, SidebarRows.maxFirst(heights, room()))

        for (section in sections) {
            section.header.open = section.group == openGroup
            section.header.visible = false
            section.tabs.forEach { it.button.visible = false }
        }
        var y = top
        for (index in first until SidebarRows.end(heights, first, room())) {
            rows[index].visible = true
            rows[index].y = y
            y += heights[index]
        }
    }

    /** A thin bar on the edge from [trackTop] to [trackBottom], the only sign that there is more than is shown. */
    fun drawScrollbar(extractor: GuiGraphicsExtractor, trackTop: Int, trackBottom: Int) {
        val heights = heights()
        val hidden = SidebarRows.maxFirst(heights, room())
        if (hidden == 0) return
        val track = trackBottom - trackTop
        val thumb = (track * room() / heights.sum()).coerceIn(SCROLLBAR_MIN, track)
        val y = trackTop + (track - thumb) * first / hidden
        extractor.fill(WIDTH - 1 - SCROLLBAR_WIDTH, y, WIDTH - 1, y + thumb, SCROLLBAR_COLOR)
    }

    /** A group's name, with an arrow that says whether its tabs are showing. Clicking it opens or closes them. */
    private class GroupHeader(group: ConfigGroup, private val onToggle: () -> Unit) :
        AbstractButton(MARGIN, 0, WIDTH - MARGIN * 2, HEADER_HEIGHT, group.title) {

        var open = false

        /** Whether the selected tab is one of this group's. */
        var current = false

        override fun onPress(input: InputWithModifiers) = onToggle()

        override fun extractContents(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
            val font = Minecraft.getInstance().font
            if (isHoveredOrFocused) extractor.fill(x, y, right, this.bottom, HOVER_COLOR)
            val color = if (open || current || isHoveredOrFocused) ACTIVE_COLOR else IDLE_COLOR
            val textY = y + (height - font.lineHeight) / 2 + 1
            extractor.text(font, if (open) "▼" else "▶", x + ARROW_X, textY, color)
            extractor.text(font, message, x + LABEL_X, textY, color)
        }

        override fun updateWidgetNarration(output: NarrationElementOutput) = defaultButtonNarrationText(output)
    }

    companion object {
        /** How wide the sidebar is, its margins included. */
        const val WIDTH: Int = 138

        private const val MARGIN = 6
        private const val INDENT = 10
        private const val GAP = 2
        private const val HEADER_HEIGHT = 15
        private const val TAB_HEIGHT = 18
        private const val ARROW_X = 3
        private const val LABEL_X = 16
        private const val SCROLLBAR_WIDTH = 2
        private const val SCROLLBAR_MIN = 12

        private const val ACTIVE_COLOR = 0xFFFFFFFF.toInt()
        private const val IDLE_COLOR = 0xFFA8A8A8.toInt()
        private const val HOVER_COLOR = 0x28FFFFFF
        private const val SCROLLBAR_COLOR = 0xFFC0C0C0.toInt()
    }
}

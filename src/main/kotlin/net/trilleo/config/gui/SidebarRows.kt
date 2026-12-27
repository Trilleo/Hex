package net.trilleo.config.gui

/**
 * Which rows of a sidebar are on screen, for rows of different heights.
 *
 * Moves by whole rows, so none is ever cut off. Every height includes the gap below the row, and so does `room`.
 */
internal object SidebarRows {

    /** The index after the last row that fits with [first] at the top. At least one row is always shown. */
    fun end(heights: List<Int>, first: Int, room: Int): Int {
        var end = first
        var used = 0
        while (end < heights.size && used + heights[end] <= room) used += heights[end++]
        return end.coerceAtLeast(first + 1).coerceAtMost(heights.size)
    }

    /** The furthest down the sidebar scrolls: the first row from which all the others fit. */
    fun maxFirst(heights: List<Int>, room: Int): Int =
        heights.indices.firstOrNull { end(heights, it, room) == heights.size } ?: 0

    /**
     * Scrolls from [first] just far enough to show the rows [from] to [to]. When they do not all fit, [from] wins.
     */
    fun reveal(heights: List<Int>, first: Int, room: Int, from: Int, to: Int): Int {
        var top = first
        while (top < from && end(heights, top, room) <= to) top++
        return minOf(top, from).coerceIn(0, maxFirst(heights, room))
    }
}

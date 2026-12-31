package net.trilleo.picker

/**
 * What tells one line of a picker's list from every other.
 *
 * One island or item can be listed more than once, such as under "Chosen lately" and again among all of them. So its
 * [value] alone does not say which line was clicked, and the [section] the line stands in is part of the answer.
 *
 * @param F the filters of the picker, which the sections of its list are named after.
 * @property under whether it is one of the lines that another one has below it.
 */
data class RowKey<F>(val section: F, val value: String, val under: Boolean = false)

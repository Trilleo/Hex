package net.trilleo.suggest.input

/** What an arrow key should do. */
enum class ArrowAction { LIST_UP, LIST_DOWN, HISTORY }

/**
 * Who gets the arrow keys: the list, or the history of sent lines.
 *
 * Both want them, and the list taking them unconditionally is what made history unreachable: ↑ put the last command in
 * the box, the list opened on it, and the next ↑ went to the list. Two rules settle it.
 *
 *  1. **While walking history, the arrows belong to history.** Nothing the player did asked for a list, so there is
 *     none on screen and nothing to hand the keys to.
 *  2. **↑ from the top of the list leaves it.** The list sits above the box with the best row first, so going up from
 *     there has nowhere else to go. [leaves] turns this off for a player who would rather it wrapped.
 */
object ListKeys {
    fun arrow(up: Boolean, listShowing: Boolean, walking: Boolean, selected: Int, leaves: Boolean): ArrowAction = when {
        walking || !listShowing -> ArrowAction.HISTORY
        !up -> ArrowAction.LIST_DOWN
        selected == 0 && leaves -> ArrowAction.HISTORY
        else -> ArrowAction.LIST_UP
    }
}

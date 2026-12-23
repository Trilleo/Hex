package net.trilleo.keybind

/**
 * Translates the GLFW key codes Hex stored before Minecraft 26.3 into the SDL scancodes the game uses now.
 *
 * Minecraft 26.3 swapped its window library, and every key got a new number: J went from 74 to 13. Vanilla
 * stores its own bindings by name and is unaffected, but a shortcut or a command ring stores the number, so an
 * old one read as-is would sit on some unrelated key.
 *
 * The table pairs the two codes Minecraft itself gives each key name (`key.keyboard.j`) in 26.2 and 26.3. Both
 * numberings name a physical key by its US-layout label, so a migrated binding stays on the same key whatever
 * the keyboard layout. The one named key with no counterpart is F25.
 */
object LegacyKeyCodes {

    /** How many entries SDL's keyboard state has. Polling a scancode outside it throws. */
    private const val SCANCODE_COUNT = 512

    /**
     * The scancode a loaded binding should have: [scancode] if it has one, otherwise the translation of the
     * legacy [keyCode], otherwise `0` for unbound.
     */
    fun migrate(scancode: Int, keyCode: Int): Int = when (scancode) {
        in 1 until SCANCODE_COUNT -> scancode
        else -> toScancode(keyCode)
    }

    /** The SDL scancode for a GLFW [keyCode], or `0` when it was unbound or has no counterpart. */
    fun toScancode(keyCode: Int): Int = TABLE[keyCode] ?: 0

    private val TABLE: Map<Int, Int> = buildMap {
        put(32, 44) // space
        put(39, 52) // apostrophe
        put(44, 54) // comma
        put(45, 45) // minus
        range(46..47, 55) // period to slash
        put(48, 39) // 0
        range(49..57, 30) // 1 to 9
        put(59, 51) // semicolon
        put(61, 46) // equal
        range(65..90, 4) // a to z
        put(91, 47) // left.bracket
        put(92, 49) // backslash
        put(93, 48) // right.bracket
        put(96, 53) // grave.accent
        put(161, 100) // world.1
        put(162, 50) // world.2
        put(256, 41) // escape
        put(257, 40) // enter
        put(258, 43) // tab
        put(259, 42) // backspace
        put(260, 73) // insert
        put(261, 76) // delete
        range(262..265, 79) // right to up
        put(266, 75) // page.up
        put(267, 78) // page.down
        put(268, 74) // home
        put(269, 77) // end
        put(280, 57) // caps.lock
        put(281, 71) // scroll.lock
        put(282, 83) // num.lock
        put(283, 70) // print.screen
        put(284, 72) // pause
        range(290..301, 58) // f1 to f12
        range(302..313, 104) // f13 to f24
        put(320, 98) // keypad.0
        range(321..329, 89) // keypad.1 to keypad.9
        put(330, 220) // keypad.decimal
        range(331..335, 84) // keypad.divide to keypad.enter
        put(336, 103) // keypad.equal
        put(340, 225) // left.shift
        put(341, 224) // left.control
        range(342..343, 226) // left.alt to left.win
        put(344, 229) // right.shift
        put(345, 228) // right.control
        range(346..347, 230) // right.alt to right.win
        put(348, 118) // menu
    }

    /** Maps a run of [keyCodes] to as many consecutive scancodes, starting at [first]. */
    private fun MutableMap<Int, Int>.range(keyCodes: IntRange, first: Int) {
        keyCodes.forEachIndexed { i, code -> put(code, first + i) }
    }
}

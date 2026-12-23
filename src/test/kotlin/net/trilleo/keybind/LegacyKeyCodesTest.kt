package net.trilleo.keybind

import com.google.gson.JsonParser
import com.mojang.blaze3d.platform.InputConstants
import net.trilleo.ring.RingConfig
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Bindings saved before Minecraft 26.3 hold GLFW key codes. Read as SDL scancodes they would silently move to an
 * unrelated key, so every way an old one can arrive — a live file, a profile, a pasted export — is covered here.
 */
class LegacyKeyCodesTest {

    @Test
    fun `old codes land on the same key`() {
        // Left: the literal GLFW code. Right: the constant Minecraft gives that key now.
        val expected = mapOf(
            65 to InputConstants.KEY_A, 74 to InputConstants.KEY_J, 90 to InputConstants.KEY_Z,
            48 to InputConstants.KEY_0, 49 to InputConstants.KEY_1, 57 to InputConstants.KEY_9,
            32 to InputConstants.KEY_SPACE, 39 to InputConstants.KEY_APOSTROPHE, 44 to InputConstants.KEY_COMMA,
            46 to InputConstants.KEY_PERIOD, 47 to InputConstants.KEY_SLASH, 59 to InputConstants.KEY_SEMICOLON,
            61 to InputConstants.KEY_EQUALS, 91 to InputConstants.KEY_LBRACKET, 92 to InputConstants.KEY_BACKSLASH,
            93 to InputConstants.KEY_RBRACKET, 96 to InputConstants.KEY_GRAVE, 256 to InputConstants.KEY_ESCAPE,
            257 to InputConstants.KEY_RETURN, 258 to InputConstants.KEY_TAB, 259 to InputConstants.KEY_BACKSPACE,
            260 to InputConstants.KEY_INSERT, 261 to InputConstants.KEY_DELETE, 262 to InputConstants.KEY_RIGHT,
            263 to InputConstants.KEY_LEFT, 264 to InputConstants.KEY_DOWN, 265 to InputConstants.KEY_UP,
            266 to InputConstants.KEY_PAGEUP, 267 to InputConstants.KEY_PAGEDOWN, 268 to InputConstants.KEY_HOME,
            269 to InputConstants.KEY_END, 290 to InputConstants.KEY_F1, 301 to InputConstants.KEY_F12,
            302 to InputConstants.KEY_F13, 313 to InputConstants.KEY_F24, 320 to InputConstants.KEY_NUMPAD0,
            321 to InputConstants.KEY_NUMPAD1, 329 to InputConstants.KEY_NUMPAD9, 332 to InputConstants.KEY_MULTIPLY,
            334 to InputConstants.KEY_ADD, 335 to InputConstants.KEY_NUMPADENTER, 340 to InputConstants.KEY_LSHIFT,
            341 to InputConstants.KEY_LCONTROL, 342 to InputConstants.KEY_LALT, 344 to InputConstants.KEY_RSHIFT,
            345 to InputConstants.KEY_RCONTROL, 346 to InputConstants.KEY_RALT,
        )
        expected.forEach { (old, new) -> assertEquals(new, LegacyKeyCodes.toScancode(old), "GLFW $old") }
    }

    @Test
    fun `no two old keys collapse onto one`() {
        val mapped = (0..400).map(LegacyKeyCodes::toScancode).filter { it != 0 }
        assertEquals(119, mapped.size)
        assertEquals(mapped.size, mapped.toSet().size)
    }

    @Test
    fun `unbound, removed and nonsense codes come back unbound`() {
        listOf(-1, 0, 1, 314, 9999).forEach { assertEquals(0, LegacyKeyCodes.toScancode(it)) }
        // Polling a scancode past the end of SDL's key table throws, so a corrupt one must not get through.
        listOf(-5, 512, 9999).forEach { assertEquals(0, LegacyKeyCodes.migrate(it, -1)) }
    }

    @Test
    fun `an old keybinds file migrates once and keeps everything else`(@TempDir dir: Path) {
        Files.writeString(
            dir.resolve("keybinds.json"),
            """[
              {"label":"","type":"COMMAND","keyCode":74,"ctrl":true,"shift":false,"alt":false,
               "actions":[{"command":"/warp hub","delayTicks":3}],"switchTarget":"","switchKeys":[],"enabled":true},
              {"type":"CONTROL_SWITCH","keyCode":-1,"switchTarget":"key.attack",
               "switchKeys":["key.mouse.left","key.keyboard.j"],"enabled":false},
              {"keyCode":71,"commands":["/a","/b"],"delayTicks":5}
            ]""",
        )
        val file = KeybindConfig.handle.json
        val loaded = file.loadFrom(dir)

        assertEquals(InputConstants.KEY_J, loaded[0].scancode)
        assertTrue(loaded[0].ctrl && loaded[0].isBound)
        assertEquals("/warp hub", loaded[0].actions.single().command)
        assertEquals(3, loaded[0].actions.single().delayTicks)
        assertFalse(loaded[1].isBound)
        assertFalse(loaded[1].enabled)
        assertEquals(listOf("key.mouse.left", "key.keyboard.j"), loaded[1].switchKeys)
        assertEquals(InputConstants.KEY_G, loaded[2].scancode)
        assertEquals(listOf(0, 5), loaded[2].actions.map { it.delayTicks })

        // A second load must not translate the already translated code: SDL's 13 is not GLFW's 13.
        file.saveTo(dir, loaded)
        val again = file.loadFrom(dir)
        assertEquals(loaded.map { it.scancode }, again.map { it.scancode })
        val saved = JsonParser.parseString(Files.readString(dir.resolve("keybinds.json"))).asJsonArray
        assertEquals(-1, saved[0].asJsonObject["keyCode"].asInt)
    }

    @Test
    fun `an old profile is not mistaken for unsaved changes`() {
        // The profile manager compares each snapshot with the live settings, and a difference holds back
        // auto-switching. Updating Hex must not look like an edit.
        val handle = KeybindConfig.handle
        val old = JsonParser.parseString("""[{"keyCode":74,"actions":[{"command":"/a","delayTicks":0}],"enabled":true}]""")
        assertTrue(handle.importTree(old))
        assertEquals(InputConstants.KEY_J, KeybindConfig.keybinds.single().scancode)
        assertTrue(handle.matches(old))

        KeybindConfig.keybinds.single().ctrl = true
        assertFalse(handle.matches(old))
    }

    @Test
    fun `an old rings file migrates once`(@TempDir dir: Path) {
        val file = RingConfig.handle.json
        Files.writeString(
            dir.resolve("${file.name}.json"),
            """{"rings":[{"id":"a","name":"Warps","enabled":true,"keyCode":82,"shift":true,"slices":[]},
                         {"id":"b","name":"Folder","keyCode":-1,"slices":[]}]}""",
        )
        val loaded = file.loadFrom(dir)
        assertEquals(InputConstants.KEY_R, loaded.rings[0].scancode)
        assertTrue(loaded.rings[0].shift)
        assertFalse(loaded.rings[1].isBound)

        file.saveTo(dir, loaded)
        assertEquals(InputConstants.KEY_R, file.loadFrom(dir).rings[0].scancode)
    }
}

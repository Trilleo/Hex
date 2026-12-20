package net.trilleo.ring

import net.minecraft.client.Minecraft
import net.trilleo.keybind.KeybindManager
import net.trilleo.ring.model.CommandRing
import net.trilleo.ring.model.RingSlice
import net.trilleo.ring.model.SliceKind
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.sound.SoundPlayer

/**
 * The ring that is open right now, shared between [RingFeature] (which opens and releases it from the client
 * tick), [net.trilleo.mixin.MouseHandlerMixin] (which feeds it the mouse instead of turning the camera) and
 * [RingRenderer] (which draws it). A single `object` so the Java mixin can reach it as `RingState.INSTANCE`.
 *
 * **Why a pointer rather than the cursor.** Freeing the real cursor would mean opening a screen, which stops
 * movement keys and warps the cursor to the middle every time. Instead the camera is frozen while the key is
 * down and mouse motion moves an invisible pointer out from the centre; the direction it has gone picks the
 * slice. That is how weapon wheels in most games work, and it keeps WASD alive the whole time.
 *
 * **Tap to repeat.** A ring that has run something remembers it. Pressing and letting go before the pointer
 * leaves the middle, inside [TAP_MS], runs that slice again — and the ring is not drawn during that window,
 * so a tap never flashes it on screen.
 */
object RingState {

    /** True while a ring key is held: the camera is frozen and mouse motion moves the pointer. */
    var active: Boolean = false
        private set

    /** The ring whose key is held. Sub-rings open on top of it, but this is the one that decides the key. */
    var root: CommandRing? = null
        private set

    /** The open rings, the root first and the one on screen last. */
    private val stack = ArrayList<CommandRing>()

    /** The ring on screen. */
    val current: CommandRing? get() = stack.lastOrNull()

    /**
     * What the ring on screen shows, clockwise from the top. A `null` entry is the Back slice a sub-ring
     * leads with.
     */
    var entries: List<RingSlice?> = emptyList()
        private set

    /** Where the pointer is, in GUI pixels from the centre of the screen. */
    var pointerX: Double = 0.0
        private set
    var pointerY: Double = 0.0
        private set

    /** The index into [entries] under the pointer, or -1 for the middle. */
    var hovered: Int = -1
        private set

    private var hoveredSince: Long = 0L
    private var openedAt: Long = 0L

    /** Whether the pointer has left the middle since the key went down. A tap is a press where it never did. */
    private var movedOut: Boolean = false

    /** The slice each ring last ran, by ring id, for tap-to-repeat. Kept for the session, never written out. */
    private val lastRun = HashMap<String, String>()

    /** Whether the ring is drawn. False for the first instant of a press that might still turn out to be a tap. */
    val visible: Boolean
        get() {
            if (!active) return false
            if (movedOut || stack.size > 1) return true
            if (!RingConfig.tapRepeat || repeatTarget() == null) return true
            return elapsedMs(openedAt) >= TAP_MS
        }

    /** The outer radius, in GUI pixels. */
    val radius: Double get() = RingConfig.settings.radius

    /** The hole in the middle: inside it nothing is picked, which is what makes letting go there a cancel. */
    val deadZone: Double get() = radius * INNER_FRACTION

    /** Starts holding [ring]. */
    fun open(ring: CommandRing) {
        close(null)
        active = true
        root = ring
        openedAt = System.nanoTime()
        movedOut = false
        push(ring)
    }

    /**
     * The mouse moved by ([dx], [dy]) screen pixels. Called from the mouse mixin instead of turning the camera.
     */
    fun applyLook(client: Minecraft, dx: Double, dy: Double) {
        if (!active) return
        val window = client.window
        // Screen pixels to GUI pixels, so the pointer moves exactly as far as the hardware cursor would have.
        val scale = if (window.screenWidth > 0) window.guiScaledWidth.toDouble() / window.screenWidth else 1.0
        val (x, y) = RingGeometry.clamp(pointerX + dx * scale, pointerY + dy * scale, radius)
        pointerX = x
        pointerY = y

        val index = RingGeometry.sliceAt(x, y, entries.size, deadZone)
        if (index >= 0) movedOut = true
        if (index != hovered) {
            hovered = index
            hoveredSince = System.nanoTime()
            if (index >= 0 && visible) {
                val s = RingConfig.settings
                SoundPlayer.play(client, s.hoverSound, s.hoverPitch, s.hoverVolume)
            }
        }
    }

    /** Once a tick while the key is held: opens a sub-ring (or goes back) once the pointer has rested on it. */
    fun tick(client: Minecraft) {
        if (!active || hovered < 0) return
        if (elapsedMs(hoveredSince) < RingConfig.settings.dwellMs) return
        val entry = entries.getOrNull(hovered)
        when {
            entry == null -> if (stack.size > 1) {
                stack.removeAt(stack.size - 1)
                refresh()
            }

            entry.kind == SliceKind.SUB_RING -> {
                val target = RingConfig.byId(entry.subRing) ?: return
                if (stack.size >= MAX_DEPTH) return
                push(target)
                val s = RingConfig.settings
                SoundPlayer.play(client, s.hoverSound, s.hoverPitch * 0.8, s.hoverVolume)
            }
        }
    }

    /** The key came up: run what the pointer is on (or repeat on a tap), then close. */
    fun release(client: Minecraft) {
        if (!active) return
        val ring = current
        val chosen = entries.getOrNull(hovered)
        val slice = when {
            hovered >= 0 -> chosen
            !movedOut && stack.size == 1 && RingConfig.tapRepeat && elapsedMs(openedAt) < TAP_MS -> repeatTarget()
            else -> null
        }
        close(client)
        if (ring == null || slice == null || slice.kind != SliceKind.COMMANDS) return
        // Remembered against the ring that holds the slice, so a tap on the root key can only ever repeat a slice
        // of the root ring — a sub-ring's slice would have to be reached by its own folder again.
        lastRun[ring.id] = slice.id
        KeybindManager.run(slice.actions)
        val s = RingConfig.settings
        SoundPlayer.play(client, s.runSound, s.runPitch, s.runVolume)
    }

    /** Closes without running anything. Safe to call when nothing is open. */
    fun close(@Suppress("UNUSED_PARAMETER") client: Minecraft?) {
        active = false
        root = null
        stack.clear()
        entries = emptyList()
        hovered = -1
        pointerX = 0.0
        pointerY = 0.0
    }

    /** Forgets every remembered slice — the rings were swapped for others and their ids may mean nothing now. */
    fun forgetHistory() = lastRun.clear()

    private fun push(ring: CommandRing) {
        stack.add(ring)
        refresh()
    }

    /** Rebuilds [entries] for the ring on screen and puts the pointer back in the middle. */
    private fun refresh() {
        val ring = current
        val island = SkyblockLocation.current
        val slices: List<RingSlice?> = ring?.visibleSlices(island).orEmpty()
        entries = if (stack.size > 1) listOf<RingSlice?>(null) + slices else slices
        pointerX = 0.0
        pointerY = 0.0
        hovered = -1
        hoveredSince = System.nanoTime()
    }

    /** The slice a tap on the root ring would repeat, if it is still there and still shown here. */
    private fun repeatTarget(): RingSlice? {
        val ring = root ?: return null
        val id = lastRun[ring.id] ?: return null
        return ring.visibleSlices(SkyblockLocation.current).firstOrNull { it.id == id && it.kind == SliceKind.COMMANDS }
    }

    private fun elapsedMs(since: Long): Double = (System.nanoTime() - since) / 1_000_000.0

    /** A press shorter than this, that never leaves the middle, is a tap. */
    const val TAP_MS: Double = 200.0

    /** The hole in the middle as a share of the outer radius. */
    const val INNER_FRACTION: Double = 0.38

    /** How many sub-rings deep a chain may go — enough for any real menu, and a stop for one that loops. */
    private const val MAX_DEPTH = 8
}

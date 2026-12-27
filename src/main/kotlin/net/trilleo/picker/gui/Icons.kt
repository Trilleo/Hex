package net.trilleo.picker.gui

import net.minecraft.world.item.ItemStack

/**
 * The item icons of one screen, each made when it first comes into view.
 *
 * Turning saved data back into a stack takes a good part of a millisecond for some items. A list that did it for every
 * result of a search would stop the game for a moment, so only what is on screen is made, and no more of it in one frame
 * than fits. The rest of the icons turn up a frame later, which nobody sees.
 */
class Icons {
    private val made = HashMap<Any, ItemStack>()
    private var spent = 0L

    /** Call at the start of every frame. */
    fun beginFrame() {
        spent = 0
    }

    /** The stack for [key], or null when this frame has no time left to [make] it. */
    fun get(key: Any, make: () -> ItemStack): ItemStack? {
        made[key]?.let { return it }
        if (spent >= FRAME_NANOS) return null
        val start = System.nanoTime()
        val stack = make()
        spent += System.nanoTime() - start
        made[key] = stack
        return stack
    }

    /** The stack for [key] whatever it costs, for something that was clicked. */
    fun now(key: Any, make: () -> ItemStack): ItemStack = made.getOrPut(key, make)

    private companion object {
        /** A fifth of a frame at 60 frames a second. */
        const val FRAME_NANOS = 3_000_000L
    }
}

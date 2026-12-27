package net.trilleo.config

import net.minecraft.network.chat.Component

/**
 * A heading in the sidebar of the `/hexa config` menu, holding the tabs that belong together.
 *
 * The menu shows the groups in the order they are declared here, and the tabs inside one in the order their
 * features are registered. A group no enabled feature uses is left out.
 *
 * The name comes from `hex.config.group.<id>`.
 */
enum class ConfigGroup(val id: String) {
    /** The mod itself: privacy, updates, accounts and downloaded data. */
    GENERAL("general"),

    /** Keys, the mouse and the camera. */
    CONTROLS("controls"),

    /** The items the player holds and owns. */
    ITEMS("items"),

    /** Blocks, mobs and places, anywhere in Skyblock. */
    WORLD("world"),

    /** Helpers for one particular activity. */
    ACTIVITIES("activities"),

    /** What the player reads and types in chat. */
    CHAT("chat"),

    /** What gets the player's attention, and what they write down. */
    ALERTS("alerts");

    val title: Component = Component.translatable("hex.config.group.$id")
}

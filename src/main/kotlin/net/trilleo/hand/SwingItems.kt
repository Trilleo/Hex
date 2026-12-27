package net.trilleo.hand

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.trilleo.skyblock.item.HeldItem
import net.trilleo.skyblock.item.ItemValue
import net.trilleo.skyblock.item.SkyblockItem
import net.trilleo.sound.SoundPlayer
import net.trilleo.sound.SoundSlot
import net.trilleo.util.Notify

/**
 * Decides whether the item in the main hand is one whose swing animation should be hidden, and owns the
 * add/remove flow the keybind, the command and the editor's "add held item" button all share.
 *
 * Deliberately **not** gated on [net.trilleo.skyblock.SkyblockLocation.onSkyblock]. An entry can only match an
 * item that already carries a Skyblock custom-data id or uuid, and nothing outside Skyblock writes those — so
 * the NBT is both a stronger and a cheaper signal than the scoreboard parse. Gating on the location reader as
 * well would inherit its weaknesses for nothing: it is null for the first seconds after joining, so the swing
 * would visibly flick back on at every login and server transfer, and it reads false whenever Hypixel changes
 * the sidebar layout.
 *
 * Note the suppression is not per-hand. `FirstPersonHandsMixin.hex$suppressSwing` modifies a
 * `swingProgress` argument with no view of which [net.minecraft.world.InteractionHand] it belongs to, so a
 * main-hand match quiets the off hand too. The global `disable_swing` setting already behaves that way, so
 * this is consistent rather than a gap worth threading the hand through the mixin to close.
 */
object SwingItems {

    /**
     * Whether the held item is in the list.
     *
     * Called from the render path via [HandState.shouldSuppressSwing], so it early-outs twice before walking the
     * list: the common case of "switched on, no items" is one boolean and one emptiness check. What it compares with is
     * [HeldItem]'s cached reading — no NBT is read here.
     */
    fun suppressesHeldItem(): Boolean {
        if (!SwingItemsConfig.active) return false
        val items = SwingItemsConfig.settings.items
        return items.isNotEmpty() && ItemValue.matchesAny(items, HeldItem.identity)
    }

    /**
     * Adds the held item to the list if it is absent, removes it if present, and reports which in chat.
     *
     * Removal wins when the item matches, and it removes **every** entry that matches rather than the first.
     * With the kind and the one copy both in the list, taking only one away would leave the swing still hidden and make
     * the keypress look broken.
     */
    fun toggleHeld(client: Minecraft) {
        // Act on what is in hand at this instant, not on what the last tick happened to see.
        HeldItem.refresh(client)
        val held = HeldItem.identity
        if (held == null) {
            deny(client, "hex.swing_items.chat.no_item")
            return
        }
        val value = valueOf(client)
        if (value.isEmpty()) {
            // Honest for both "this is a vanilla item" and "you are not on Skyblock" without guessing which.
            deny(client, "hex.swing_items.chat.no_id")
            return
        }

        val items = SwingItemsConfig.settings.items
        val removed = items.removeAll { ItemValue.matches(it, held) }
        if (!removed) items.add(value)
        SwingItemsConfig.save()
        val key = if (removed) "hex.swing_items.chat.removed" else "hex.swing_items.chat.added"
        Notify.chat(client, Component.translatable(key, heldName(client)))
        SoundPlayer.feedback(client, if (removed) SoundSlot.TOGGLE_OFF else SoundSlot.TOGGLE_ON)
    }

    /**
     * The add-only half of [toggleHeld], for the editor's button — where a press that silently deleted the
     * row you were trying to create would be the wrong reading of "add". Returns whether anything was added.
     */
    fun addHeld(client: Minecraft): Boolean {
        HeldItem.refresh(client)
        val value = valueOf(client)
        val items = SwingItemsConfig.settings.items
        if (value.isEmpty() || ItemValue.matchesAny(items, HeldItem.identity)) return false
        items.add(value)
        SwingItemsConfig.save()
        return true
    }

    /**
     * What stands for the held item in the list: the one copy when it can be told from others.
     *
     * Only unique, non-stackable items carry a uuid, and someone pressing the key while holding *that* sword
     * means that sword rather than every copy of it. A stackable has no uuid at all, so its id is the only
     * key available and the fallback is not a compromise.
     */
    private fun valueOf(client: Minecraft): String =
        HeldItem.identity?.let { ItemValue.of(it, heldName(client), single = true, vanilla = false) }.orEmpty()

    private fun heldName(client: Minecraft): String =
        client.player?.mainHandItem?.let(SkyblockItem::displayName).orEmpty()

    private fun deny(client: Minecraft, key: String) {
        Notify.chat(client, Component.translatable(key), ChatFormatting.RED)
        SoundPlayer.feedback(client, SoundSlot.DENIED)
    }
}

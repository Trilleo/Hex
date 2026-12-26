package net.trilleo.suggest.ui

import net.minecraft.network.chat.Component
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.ContextSources
import net.trilleo.suggest.context.Servers

/**
 * Puts one context value into words, for every place that shows one.
 *
 * The model stores short codes, because they are map keys repeated thousands of times. `h3` and a hash of an armour
 * set are good keys and mean nothing to a player, and `weekend` is a word that has to be translated.
 */
object ContextText {
    fun value(feature: String, value: String): Component = when (feature) {
        ContextSnapshot.SERVER -> server(value)
        ContextSnapshot.CELL -> Component.literal(value.substringAfterLast('@').split(',').mapNotNull { it.toIntOrNull() }
            .joinToString(", ") { (it * ContextSources.CELL_SIZE).toString() })

        // The set itself is only kept as a hash, so all there is to say is that it is the one being worn.
        ContextSnapshot.HOTBAR, ContextSnapshot.ARMOR -> Component.translatable("hex.suggest.value.same_set")
        ContextSnapshot.FULLNESS -> Component.literal(fullness(value))
        ContextSnapshot.HOUR -> Component.literal(hours(value))
        ContextSnapshot.SB_SEASON, ContextSnapshot.SB_TIME -> Component.translatable("hex.suggest.hint.$value")
        ContextSnapshot.DAY, ContextSnapshot.SESSION -> Component.translatable("hex.suggest.value.$value")
        ContextSnapshot.HELD_KIND -> Component.translatable("hex.suggest.kind.$value")
        ContextSnapshot.CUE -> Component.translatable("hex.suggest.cue.$value")
        ContextSnapshot.PREV1, ContextSnapshot.PREV2 -> Component.literal("/$value")

        // Item ids, and island and event names in Hypixel's own words.
        else -> Component.literal(value)
    }

    fun server(value: String): Component =
        if (value == Servers.SINGLEPLAYER) Component.translatable("hex.suggest.value.singleplayer") else Component.literal(value)

    private fun fullness(value: String): String {
        val step = 100 / ContextSources.FULLNESS_BUCKETS
        val from = (value.drop(1).toIntOrNull() ?: return value) * step
        return if (from >= 100) "100%" else "$from–${from + step}%"
    }

    private fun hours(value: String): String {
        val from = (value.drop(1).toIntOrNull() ?: return value) * ContextSources.HOUR_BUCKET
        return "$from:00–${from + ContextSources.HOUR_BUCKET}:00"
    }
}

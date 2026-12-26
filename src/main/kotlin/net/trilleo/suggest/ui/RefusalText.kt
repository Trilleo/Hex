package net.trilleo.suggest.ui

import net.minecraft.network.chat.Component
import net.trilleo.suggest.model.Refused
import net.trilleo.suggest.outcome.RefusalKind
import java.util.*

/** Puts a refusal into words, for every place that shows one. */
object RefusalText {
    fun reason(entry: Refused): Component {
        val kind = RefusalKind.of(entry.kind) ?: RefusalKind.BAD_ARGUMENT
        return Component.translatable("hex.suggest.refusal.${kind.name.lowercase(Locale.ROOT)}")
    }
}

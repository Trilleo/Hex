package net.trilleo.finder

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.trilleo.finder.model.PlaceGroup
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.StoredPlace
import java.util.*

/** What a place is called on screen. */
object PlaceNames {

    fun of(place: StoredPlace): Component {
        val key = place.key
        return when (key.kind) {
            // Hypixel's own name for it, which is what the menu says in every language.
            PlaceKind.SACK -> Component.literal(key.name)
            PlaceKind.CHEST, PlaceKind.MINION, PlaceKind.MINION_CHEST ->
                Component.translatable("hex.find.place.at", short(place), coordinates(place))
            PlaceKind.BACKPACK -> Component.translatable("hex.find.place.slot", short(place), key.page)
            PlaceKind.ENDER_CHEST, PlaceKind.RIFT_STORAGE, PlaceKind.ARMOR_SETS, PlaceKind.EQUIPMENT_SETS -> paged(place)
            else -> if (key.page > 1) paged(place) else short(place)
        }
    }

    /** Without the page or the position. */
    fun short(place: StoredPlace): Component = when {
        place.label.isNotEmpty() -> Component.literal(place.label)
        place.key.kind == PlaceKind.CHEST -> block(place)
        // A backpack's size and a minion's type, as Hypixel writes them.
        place.title.isNotEmpty() -> Component.literal(place.title)
        else -> Component.translatable("hex.find.place.${place.key.kind.id}")
    }

    private fun paged(place: StoredPlace): Component =
        Component.translatable("hex.find.place.page", short(place), place.key.page)

    private fun block(place: StoredPlace): Component {
        if (place.other != null && place.title == "minecraft:chest") return Component.translatable("container.chestDouble")
        val id = Identifier.tryParse(place.title)
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) return Component.translatable("hex.find.place.chest")
        return BuiltInRegistries.BLOCK.getValue(id).name
    }

    fun coordinates(place: StoredPlace): String = place.key.pos?.let { "${it.x} ${it.y} ${it.z}" }.orEmpty()

    fun group(group: PlaceGroup): Component =
        Component.translatable("hex.find.group.${group.name.lowercase(Locale.ROOT)}")

    /** How long ago something was, in one unit. */
    fun age(millis: Long): Component {
        val minutes = millis / 60_000
        return when {
            minutes < 1 -> Component.translatable("hex.find.age.now")
            minutes < 60 -> Component.translatable("hex.find.age.minutes", minutes)
            minutes < 24 * 60 -> Component.translatable("hex.find.age.hours", minutes / 60)
            else -> Component.translatable("hex.find.age.days", minutes / (24 * 60))
        }
    }

    fun number(value: Long): String = String.format(Locale.ROOT, "%,d", value)
}

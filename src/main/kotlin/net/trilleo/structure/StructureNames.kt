package net.trilleo.structure

import net.minecraft.network.chat.Component
import net.trilleo.color.ColorValue
import net.trilleo.structure.scan.Find
import net.trilleo.structure.scan.Spot
import net.trilleo.structure.scan.StructureKind
import net.trilleo.structure.scan.Subject
import net.trilleo.structure.scan.Zone

/** What structures are called and coloured. */
object StructureNames {

    fun of(kind: StructureKind): Component = Component.translatable("hex.structures.kind.${kind.id}")

    /** A sentence on what it is and why one would go there. */
    fun about(kind: StructureKind): Component = Component.translatable("hex.structures.kind.${kind.id}.about")

    fun of(zone: Zone): Component = Component.translatable("hex.structures.zone.${zone.id}")

    fun of(subject: Subject): Component = when (subject) {
        is Subject.Known -> of(subject.kind)
        is Subject.Taught -> TaughtConfig.byId(subject.id)?.let { Component.literal(it.name) } ?: unknown()
        Subject.Unknown -> unknown()
    }

    fun coordinates(spot: Spot): String = "${spot.x} ${spot.y} ${spot.z}"

    /** The colour of [find], opaque. */
    fun color(find: Find): Int {
        val s = StructureConfig.settings
        val value = when (val subject = find.subject) {
            is Subject.Known -> s.style(subject.kind).color
            is Subject.Taught -> s.taughtColor
            Subject.Unknown -> s.unknownColor
        }
        return ColorValue.withAlpha(ColorValue.resolve(value, WHITE, s.chromaSeconds), 0xFF)
    }

    /** Whether the player wants to know about [find] at all. */
    fun wanted(find: Find): Boolean {
        val s = StructureConfig.settings
        return when (val subject = find.subject) {
            is Subject.Known -> s.style(subject.kind).show
            is Subject.Taught -> true
            Subject.Unknown -> s.unknown
        }
    }

    private fun unknown(): Component = Component.translatable("hex.structures.unknown")

    private const val WHITE = 0xFFFFFFFF.toInt()
}

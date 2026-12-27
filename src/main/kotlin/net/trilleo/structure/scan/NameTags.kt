package net.trilleo.structure.scan

import net.trilleo.util.TextClean
import java.util.*

/**
 * Knows a structure by who lives in it.
 *
 * A name over someone's head is proof where a pattern of blocks is only very good evidence, and it goes on working when
 * Hypixel rebuilds the place. The two are used together: blocks are seen from much further away.
 */
object NameTags {

    /**
     * @property stays whether whoever it is never moves from the spot a player wants to go to, so that where they stand is a
     *   better mark than anything the blocks say.
     */
    class Resident(val kind: StructureKind, val stays: Boolean)

    private val residents: Map<String, Resident> = buildMap {
        fun stays(kind: StructureKind, vararg names: String) = names.forEach { put(it, Resident(kind, true)) }
        fun roams(kind: StructureKind, vararg names: String) = names.forEach { put(it, Resident(kind, false)) }

        roams(StructureKind.KEY_GUARDIAN, "key guardian")
        roams(StructureKind.CORLEONE, "boss corleone", "corleone")
        stays(StructureKind.ODAWA, "odawa")
        stays(StructureKind.XALX, "xalx")
        stays(StructureKind.THREE_BEARS, "ede", "keith", "pete")
        stays(StructureKind.KING_YOLKAR, "king yolkar")
        stays(StructureKind.DRAGONS_LAIR, "golden dragon")
        roams(StructureKind.JUNGLE_TEMPLE, "kalhuiki door guardian")
        roams(
            StructureKind.MINES_OF_DIVAN,
            "keeper of diamond", "keeper of emerald", "keeper of gold", "keeper of lapis",
        )
        stays(StructureKind.LOST_PRECURSOR_CITY, "professor robot")
        roams(StructureKind.KHAZAD_DUM, "bal")
    }

    /** Whose name tag [raw] is, or null when it is nobody who gives a structure away. */
    fun read(raw: String): Resident? {
        val text = TextClean.strip(raw)
        // A pet, not the dragon: "[Lvl 100] Golden Dragon".
        if (text.contains("[Lvl ") || text.length > LONGEST) return null
        val name = HEALTH.replace(PREFIX.replace(text, ""), "")
            .trim { !it.isLetter() }
            .lowercase(Locale.ROOT)
        return residents[name]
    }

    /** `[Lv120] `, `[NPC] `, and any symbols among them. */
    private val PREFIX = Regex("""^([^\p{L}\[]*\[[^]]*])+\s*""")

    /** ` 1,200/6M❤`. */
    private val HEALTH = Regex("""\s+[\d.,]+[kKmMbB]?(/[\d.,]+[kKmMbB]?)?\s*❤.*$""")

    private const val LONGEST = 64
}

package net.trilleo.suggest.model

import net.trilleo.repo.LiveWarp
import net.trilleo.repo.SkyblockData

/**
 * Brings the bundled catalogue's `/warp` list up to date with the live one.
 *
 * Laid over the bundled list rather than put in its place. The bundled one has been checked by hand and knows things
 * the live one does not, such as which name to offer first; the live one knows about last week. So:
 *
 *  - a name the live list has and the catalogue does not is added, to its place if the catalogue has that place;
 *  - a place the live list has not heard of stays and sinks. It may have been removed, or whoever keeps the list may
 *    have missed it. Someone who types it still finds it.
 *
 * Pure, and unit tested.
 */
object LiveCommands {
    private const val WARP = "warp"

    /** Changes [file] in place. Leaves it alone when [data] has no warps, or none that look right. */
    fun merge(file: CatalogFile, data: SkyblockData) {
        val warp = file.commands.firstOrNull { it.name == WARP } ?: return
        val known = data.warpNames
        val bundled = warp.places.flatMap { it.names }
        // A list that has never heard of half of what works today is not a list of warps.
        if (bundled.count { it in known } * 2 < bundled.size) return

        warp.places.forEach { place ->
            val (current, gone) = place.names.partition { it in known }
            place.names = (current + gone).toMutableList()
            place.doubtful = current.isEmpty()
        }

        val placeOf = warp.places.flatMap { place -> place.names.map { it to place } }.toMap(HashMap())
        data.warps.forEach { live ->
            val place = live.names.mapNotNull(placeOf::get).groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                ?: CatalogPlace().also(warp.places::add)
            live.names.forEach { name -> if (placeOf.putIfAbsent(name, place) == null) place.names.add(name) }
            arrive(place, live)
        }
    }

    /** Notes what the island is called now. The names it had before stay, since the server may still be using one. */
    private fun arrive(place: CatalogPlace, live: LiveWarp) {
        val island = live.island ?: return
        if (!live.arrival && place.islands.isEmpty()) return
        if (island !in place.islands) place.islands.add(island)
    }
}

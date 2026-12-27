package net.trilleo.structure.scan

/** How a find's position is known, from least to most exact. */
enum class Source {
    /** The sidebar named the place while the player was in it. */
    AREA,

    /** Someone who belongs there walked past. */
    ROAMER,

    /** Its blocks. */
    BLOCKS,

    /** The one the player is looking for stands there. */
    RESIDENT,
}

/**
 * One structure in the present lobby.
 *
 * @property id a number of its own within the lobby, for a command to name it by.
 * @property confirmed whether more than blocks speaks for it: someone who lives there, or its name in the sidebar.
 * @property visited whether the player has been there.
 * @property hidden whether the player does not want to see it.
 */
class Find(val subject: Subject, spot: Spot, source: Source) {
    var id: Int = 0
        internal set
    var spot: Spot = spot
        internal set
    var source: Source = source
        internal set
    var confirmed: Boolean = source != Source.BLOCKS
        internal set
    var visited: Boolean = false
    var hidden: Boolean = false

    internal var lasting: Boolean = true
}

/**
 * What has been found in the present lobby.
 *
 * Everything that is learned about a lobby comes together here: what the [Scanner] sees in the blocks, whose names the
 * player has walked past, and what the sidebar called the place. Its job is to know when two of those are the same
 * structure, so that each is listed, marked and announced once.
 */
class Ledger {
    private val list = ArrayList<Find>()
    private var lastId = 0

    val finds: List<Find> get() = list

    /**
     * Takes in everything the scanner sees at the moment, and returns what is new. Finds that rested on blocks which are no
     * longer there are dropped, unless the player has been there or hidden them.
     */
    fun see(sightings: List<Sighting>): List<Find> {
        val fresh = ArrayList<Find>()
        val backed = HashSet<Find>()
        for ((subject, group) in sightings.groupBy { it.subject }) {
            val left = group.sortedByDescending { it.weight }.toMutableList()
            for (find in list.filter { it.subject == subject }) {
                val same = left.filter { together(subject, it.spot, find.spot) }.minByOrNull { it.spot.distanceSq(find.spot) }
                    ?: continue
                left -= same
                backed += find
                find.lasting = find.lasting && same.lasting
                refine(find, same.spot, Source.BLOCKS)
            }
            for (sighting in left) {
                if (count(subject) >= subject.most) break
                if (subject == Subject.Unknown && explained(sighting.spot)) continue
                val find = add(Find(subject, sighting.spot, Source.BLOCKS).also { it.lasting = sighting.lasting })
                backed += find
                fresh += find
            }
        }
        list.removeAll { find ->
            find.source == Source.BLOCKS && find !in backed && !find.lasting && !find.confirmed && !find.visited && !find.hidden
        }
        return fresh
    }

    /** Someone who gives a [kind] away was seen at [spot], or the sidebar said so. Returns the find when it is a new one. */
    fun meet(kind: StructureKind, spot: Spot, source: Source): Find? {
        val subject = Subject.Known(kind)
        val known = list.filter { it.subject == subject && together(subject, spot, it.spot) }
            .minByOrNull { it.spot.distanceSq(spot) }
        if (known != null) {
            known.confirmed = true
            if (source > known.source) refine(known, spot, source)
            return null
        }
        if (count(subject) >= subject.most) {
            // One of the others cannot be what it looked like. If every one of them has been confirmed, this is a stray.
            val wrong = list.firstOrNull { it.subject == subject && !it.confirmed && !it.visited } ?: return null
            list -= wrong
        }
        return add(Find(subject, spot, source))
    }

    /** The player says that there is a [subject] at [spot]. Whatever was unknown there has a name now. */
    fun adopt(subject: Subject, spot: Spot): Find {
        list.removeAll { it.subject == subject && together(subject, it.spot, spot) }
        return add(Find(subject, spot, Source.RESIDENT).also { it.visited = true })
    }

    /** Marks whatever the player at [here] has reached as visited. Returns what they had not been to before. */
    fun arrive(here: Spot): List<Find> {
        val reached = list.filter { !it.visited && it.spot.within(here, it.subject.arrival) }
        reached.forEach { it.visited = true }
        return reached
    }

    /**
     * Takes over what an earlier visit to this same lobby had come to: where the player had been, what they had hidden, and
     * anything that has not turned up again yet.
     */
    fun recall(earlier: Ledger) {
        for (old in earlier.list) {
            val now = list.filter { it.subject == old.subject && together(it.subject, it.spot, old.spot) }
                .minByOrNull { it.spot.distanceSq(old.spot) }
            if (now != null) {
                now.visited = now.visited || old.visited
                now.hidden = now.hidden || old.hidden
                now.confirmed = now.confirmed || old.confirmed
                refine(now, old.spot, old.source)
            } else if (count(old.subject) < old.subject.most && !(old.subject == Subject.Unknown && explained(old.spot))) {
                add(old)
            }
        }
    }

    /** Forgets every find of [subject], when the player has made Hex forget what it looks like. */
    fun forget(subject: Subject) {
        list.removeAll { it.subject == subject }
    }

    fun remove(find: Find) {
        list -= find
    }

    /** What is accounted for, and so cannot be an unknown structure. */
    fun claimed(): List<Claimed> = list.filter { it.subject != Subject.Unknown }.map { Claimed(it.spot, it.subject.reach) }

    private fun add(find: Find): Find {
        if (find.subject != Subject.Unknown) {
            // It has a name now.
            list.removeAll { it.subject == Subject.Unknown && it.spot.within(find.spot, find.subject.reach) }
        }
        find.id = ++lastId
        list += find
        return find
    }

    private fun refine(find: Find, spot: Spot, source: Source) {
        if (source < find.source) return
        find.spot = spot
        find.source = source
    }

    private fun count(subject: Subject) = list.count { it.subject == subject }

    private fun explained(spot: Spot) =
        list.any { it.subject != Subject.Unknown && it.spot.within(spot, it.subject.reach) }

    /** Whether two spots are of the same one. Where a lobby has only one, they always are. */
    private fun together(subject: Subject, a: Spot, b: Spot) = subject.most == 1 || a.within(b, subject.reach)
}

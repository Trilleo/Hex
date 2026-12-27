package net.trilleo.structure.scan

import net.trilleo.worldcache.SectionGrid
import net.trilleo.worldcache.SectionStore

/**
 * Something the blocks say is there.
 *
 * @property weight how much speaks for it, for choosing between two sightings of something a lobby has one of.
 * @property lasting whether it stays true when its blocks are gone. A signature that matched exactly was not there by
 *   chance; a cluster of gemstones that has been mined out is no longer worth a visit.
 */
class Sighting(val subject: Subject, val spot: Spot, val weight: Int, val lasting: Boolean)

/** A spot that is already spoken for: nothing within [reach] of it is an unknown structure. */
class Claimed(val spot: Spot, val reach: Int)

/**
 * What one run of the [Scanner] came to.
 *
 * @property explored the chunk columns with any record, by [Hollows.columnIndex].
 * @property terrain for each part of the Hollows, the classes that turn up all over it and so are part of the ground.
 */
class ScanResult(val sightings: List<Sighting>, val explored: BooleanArray, val terrain: Map<Zone, Set<Int>>)

/**
 * Finds structures in the blocks the world cache has recorded.
 *
 * Works a section at a time: whatever was found in a section is kept until that section, or one close enough to be part of
 * the same structure, changes. A run after a few new chunks therefore only looks at those chunks, however much of the
 * Hollows is recorded by then.
 *
 * Four things are looked for:
 *  - **[templates]**, wherever one of their anchors is. This is how nearly everything with a name is found.
 *  - **Jasper**, which only grows in Fairy Grottos, so any real amount of it is one.
 *  - **Open lava high up in the Precursor Remnants**, where worms can be fished.
 *  - **Anything else that was built.** See [unknown].
 *
 * Belongs to one thread. Reads the cache while the client thread writes it, which [SectionStore] allows: at worst a block
 * is missed that the next run, prompted by that very change, will see.
 */
class Scanner(private val grid: SectionGrid, templates: List<Template>) {

    private class Hit(val template: Template, val spot: Spot)

    /** Blocks of one sort in a section: how many, and where on average. */
    private class Patch(val count: Int, val spot: Spot)

    /** Which built classes a section has, and how many blocks of each. */
    private class Census(val types: IntArray, val counts: IntArray, val spot: Spot)

    private class Record(val hits: List<Hit>, val jasper: Patch?, val lava: Patch?, val census: Census?)

    private class Seeker(val template: Template, val anchor: Cell)

    private val records = HashMap<Long, Record>()

    /** How many recorded sections each chunk column has. */
    private val columns = IntArray(Hollows.CHUNKS * Hollows.CHUNKS)

    /** By class, the templates that are looked for wherever a block of it is. */
    private val seekers: Array<List<Seeker>?> = arrayOfNulls(Palette.size)

    // How many sections away from a change an anchor can be whose template covers it.
    private val above: Int
    private val below: Int
    private val beside: Int

    init {
        var up = 0
        var down = 1
        var side = 0
        for (template in templates) for (anchor in template.anchors) {
            seekers[anchor.type] = seekers[anchor.type].orEmpty() + Seeker(template, anchor)
            for (cell in template.cells) {
                up = maxOf(up, anchor.dy - cell.dy)
                down = maxOf(down, cell.dy - anchor.dy)
                side = maxOf(side, kotlin.math.abs(cell.dx - anchor.dx), kotlin.math.abs(cell.dz - anchor.dz))
            }
        }
        above = sections(up)
        below = sections(down)
        beside = sections(side)
    }

    /** Looks at the [changed] sections again and says what there is now. [claimed] spots are never reported as unknown. */
    fun update(changed: LongArray, claimed: List<Claimed>): ScanResult {
        val due = HashSet<Long>(changed.size * 2)
        for (key in changed) {
            val x = SectionStore.sectionX(key)
            val y = SectionStore.sectionY(key)
            val z = SectionStore.sectionZ(key)
            for (dx in -beside..beside) for (dz in -beside..beside) for (dy in -below..above) {
                val near = SectionStore.keyOf(x + dx, y + dy, z + dz)
                if (near == key || near in records) due += near
            }
        }
        for (key in due) look(key)

        val terrain = terrain()
        return ScanResult(
            sightings = signatures() + grottos() + fishing() + unknown(claimed, terrain),
            explored = BooleanArray(columns.size) { columns[it] > 0 },
            terrain = terrain,
        )
    }

    // ---- one section -----------------------------------------------------------------------------------------------

    private fun look(key: Long) {
        val sectionX = SectionStore.sectionX(key)
        val sectionZ = SectionStore.sectionZ(key)
        val column = Hollows.columnIndex(sectionX, sectionZ)
        // Outside the square there is only the backdrop.
        if (column < 0) return
        val blocks = grid.section(key)
        if (blocks == null) {
            if (records.remove(key) != null) columns[column]--
            return
        }
        val record = if (blocks.size == 1 && blocks[0].toInt() == Palette.PLAIN) EMPTY else read(key, blocks)
        if (records.put(key, record) == null) columns[column]++
    }

    private fun read(key: Long, blocks: ByteArray): Record {
        val x0 = SectionStore.sectionX(key) shl 4
        val y0 = SectionStore.sectionY(key) shl 4
        val z0 = SectionStore.sectionZ(key) shl 4
        val centre = Hollows.zoneAt(x0 + 8, y0 + 8, z0 + 8)
        val nucleus = centre == Zone.CRYSTAL_NUCLEUS
        val fishable = centre == Zone.PRECURSOR_REMNANTS

        val counts = IntArray(Palette.size)
        val hits = ArrayList<Hit>(0)
        val jasper = Average()
        val lava = Average()
        val built = Average()
        val uniform = blocks.size == 1

        for (i in 0 until SectionStore.SECTION_BLOCKS) {
            val type = (if (uniform) blocks[0] else blocks[i]).toInt() and 0xFF
            if (type <= Palette.PLAIN || type >= Palette.size) continue
            val x = x0 + (i and 15)
            val y = y0 + (i shr 8)
            val z = z0 + ((i shr 4) and 15)
            seekers[type]?.forEach { seek(it, x, y, z, hits) }
            when {
                type == Palette.JASPER -> if (!nucleus) jasper.add(x, y, z)
                type == Palette.LAVA -> if (fishable && grid.classAt(x, y + 1, z) == Palette.PLAIN) lava.add(x, y, z)
                Palette.isBuilt(type) -> {
                    counts[type]++
                    built.add(x, y, z)
                }
            }
        }

        val census = built.patch()?.takeIf { !nucleus }?.let { patch ->
            val types = counts.indices.filter { counts[it] > 0 }.toIntArray()
            Census(types, IntArray(types.size) { counts[types[it]] }, patch.spot)
        }
        return Record(hits, jasper.patch(), lava.patch(), census)
    }

    private fun seek(seeker: Seeker, x: Int, y: Int, z: Int, hits: MutableList<Hit>) {
        val template = seeker.template
        val ox = x - seeker.anchor.dx
        val oy = y - seeker.anchor.dy
        val oz = z - seeker.anchor.dz
        if (template.zone != null && !Hollows.near(template.zone, ox, oy, oz)) return
        if (Hollows.inNucleus(ox, oy, oz) || !template.matches(grid, ox, oy, oz)) return
        hits += Hit(template, Spot(ox + template.mark.x, oy + template.mark.y, oz + template.mark.z))
    }

    /** Adds up positions. */
    private class Average {
        private var count = 0
        private var x = 0L
        private var y = 0L
        private var z = 0L

        fun add(x: Int, y: Int, z: Int, times: Int = 1) {
            count += times
            this.x += x.toLong() * times
            this.y += y.toLong() * times
            this.z += z.toLong() * times
        }

        fun patch(): Patch? = if (count == 0) null else Patch(count, Spot((x / count).toInt(), (y / count).toInt(), (z / count).toInt()))
    }

    // ---- all of it -------------------------------------------------------------------------------------------------

    /** The template hits, with those of one structure brought together. */
    private fun signatures(): List<Sighting> {
        val found = ArrayList<Sighting>()
        val bySubject = records.values.flatMap { it.hits }.groupBy { it.template.subject }
        for ((subject, hits) in bySubject) {
            val left = hits.sortedWith(compareBy({ it.spot.y }, { it.spot.x }, { it.spot.z })).toMutableList()
            while (left.isNotEmpty()) {
                val first = left.first()
                val same = left.filter { it.spot.within(first.spot, subject.reach) }
                left.removeAll(same.toSet())
                found += Sighting(subject, first.spot, same.size, same.any { it.template.misses == 0 })
            }
        }
        return found
    }

    private fun grottos(): List<Sighting> =
        groups { it.jasper != null }.mapNotNull { keys ->
            val all = Average()
            for (key in keys) records.getValue(key).jasper?.let { all.add(it.spot.x, it.spot.y, it.spot.z, it.count) }
            all.patch()?.takeIf { it.count >= LEAST_JASPER }
                ?.let { Sighting(Subject.Known(StructureKind.FAIRY_GROTTO), it.spot, it.count, lasting = false) }
        }

    /** Marked where the most lava is, since the middle of a winding lake is likely to be rock. */
    private fun fishing(): List<Sighting> =
        groups { (it.lava?.count ?: 0) >= LEAST_LAVA }.map { keys ->
            val patches = keys.mapNotNull { records.getValue(it).lava }
            val best = patches.maxBy { it.count }
            Sighting(Subject.Known(StructureKind.WORM_FISHING), best.spot, patches.sumOf { it.count }, lasting = false)
        }

    /**
     * What the ground is made of in each part of the Hollows: the classes that turn up in many of its sections.
     *
     * Worked out from what has been seen rather than listed, so that it holds when Hypixel changes the terrain. A part with
     * little seen of it is left out: there is no telling yet what is common there.
     */
    private fun terrain(): Map<Zone, Set<Int>> {
        val sections = HashMap<Zone, Int>()
        val having = HashMap<Zone, IntArray>()
        for ((key, record) in records) {
            val zone = zoneOf(key)
            sections.merge(zone, 1, Int::plus)
            val census = record.census ?: continue
            val counts = having.getOrPut(zone) { IntArray(Palette.size) }
            for (type in census.types) counts[type]++
        }
        val terrain = HashMap<Zone, Set<Int>>()
        for ((zone, total) in sections) {
            if (total < LEAST_SECTIONS || zone == Zone.CRYSTAL_NUCLEUS) continue
            val most = (total * COMMON).toInt()
            terrain[zone] = having[zone]?.let { counts -> counts.indices.filterTo(HashSet()) { counts[it] > most } }.orEmpty()
        }
        return terrain
    }

    /**
     * Places where somebody has been building, that nothing else explains.
     *
     * A section counts when it has a fair number of blocks that are placed by hand and rare in its part of the Hollows.
     * Sections next to each other are one structure, which has to be of several kinds of block — a vein or a patch of moss is
     * not — and not so large that it must be terrain after all.
     */
    private fun unknown(claimed: List<Claimed>, terrain: Map<Zone, Set<Int>>): List<Sighting> {
        fun rare(key: Long, census: Census): List<Int> {
            val ground = terrain[zoneOf(key)] ?: return emptyList()
            return census.types.indices.filter { census.types[it] !in ground }
        }

        val groups = groups { key, record ->
            val census = record.census ?: return@groups false
            if (claimed.any { it.spot.within(census.spot, it.reach) }) return@groups false
            val rare = rare(key, census)
            rare.size >= 2 && rare.sumOf { census.counts[it] } >= LEAST_BUILT_SECTION
        }
        return groups.mapNotNull { keys ->
            if (keys.size > MOST_BUILT_SECTIONS) return@mapNotNull null
            val types = HashSet<Int>()
            val all = Average()
            for (key in keys) {
                val census = records.getValue(key).census ?: continue
                for (i in rare(key, census)) {
                    types += census.types[i]
                    all.add(census.spot.x, census.spot.y, census.spot.z, census.counts[i])
                }
            }
            all.patch()?.takeIf { it.count >= LEAST_BUILT && types.size >= LEAST_BUILT_TYPES }
                ?.let { Sighting(Subject.Unknown, it.spot, it.count, lasting = false) }
        }
    }

    private fun groups(picks: (Record) -> Boolean) = groups { _, record -> picks(record) }

    /** The sections [picks] chooses, sorted into groups that touch each other, corners included. */
    private fun groups(picks: (Long, Record) -> Boolean): List<List<Long>> {
        val left = records.entries.filterTo(ArrayList()) { picks(it.key, it.value) }.mapTo(HashSet()) { it.key }
        val groups = ArrayList<List<Long>>()
        while (left.isNotEmpty()) {
            val first = left.first()
            left -= first
            val group = arrayListOf(first)
            var next = 0
            while (next < group.size) {
                val key = group[next++]
                val x = SectionStore.sectionX(key)
                val y = SectionStore.sectionY(key)
                val z = SectionStore.sectionZ(key)
                for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) {
                    val near = SectionStore.keyOf(x + dx, y + dy, z + dz)
                    if (left.remove(near)) group += near
                }
            }
            groups += group
        }
        return groups
    }

    private fun zoneOf(key: Long): Zone = Hollows.zoneAt(
        (SectionStore.sectionX(key) shl 4) + 8,
        (SectionStore.sectionY(key) shl 4) + 8,
        (SectionStore.sectionZ(key) shl 4) + 8,
    )

    private companion object {
        val EMPTY = Record(emptyList(), null, null, null)

        /** How many sections [blocks] blocks can reach into. */
        fun sections(blocks: Int): Int = (blocks + 15) / 16

        /** One vein, more or less. */
        const val LEAST_JASPER = 8

        /** Open lava blocks a section needs to be worth casting into. */
        const val LEAST_LAVA = 16

        /** How much of a part of the Hollows has to be seen before saying what is common in it: some 20 chunks. */
        const val LEAST_SECTIONS = 160

        /** The share of sections a block is in when it is part of the ground. */
        const val COMMON = 0.08

        const val LEAST_BUILT_SECTION = 16
        const val LEAST_BUILT = 80
        const val LEAST_BUILT_TYPES = 4
        const val MOST_BUILT_SECTIONS = 60
    }
}

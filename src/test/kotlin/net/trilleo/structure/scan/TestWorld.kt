package net.trilleo.structure.scan

import net.trilleo.worldcache.SectionGrid
import net.trilleo.worldcache.SectionStore

/** A recorded piece of the Hollows to build in, all [Palette.PLAIN] until something is placed. */
class TestWorld : SectionGrid {
    private val store = SectionStore()

    override fun classAt(x: Int, y: Int, z: Int): Int = store.classAt(x, y, z)
    override fun section(key: Long): ByteArray? = store.section(key)

    /** Records the ground from ([x0], [z0]) to ([x1], [z1]), all the way up. */
    fun ground(x0: Int, z0: Int, x1: Int, z1: Int): TestWorld {
        for (x in (x0 shr 4)..(x1 shr 4)) for (z in (z0 shr 4)..(z1 shr 4)) for (y in 0..11) {
            store.putRaw(SectionStore.keyOf(x, y, z), byteArrayOf(Palette.PLAIN.toByte()))
        }
        return this
    }

    fun put(x: Int, y: Int, z: Int, name: String): LongArray {
        val key = SectionStore.keyOf(x shr 4, y shr 4, z shr 4)
        check(store.containsSection(key)) { "no ground at $x $y $z" }
        store.set(x, y, z, requireNotNull(Palette.named(name)) { "no block class called $name" })
        return longArrayOf(key)
    }

    /** Places [names] from the bottom up. A null leaves what is there. */
    fun column(x: Int, y: Int, z: Int, vararg names: String?): LongArray =
        names.withIndex().filter { it.value != null }.flatMap { (i, name) -> put(x, y + i, z, name!!).asList() }.toLongArray()

    fun remove(key: Long) {
        store.removeSection(key)
    }

    val all: LongArray get() = store.keys()
}

fun Collection<Sighting>.of(kind: StructureKind): List<Sighting> = filter { it.subject == Subject.Known(kind) }

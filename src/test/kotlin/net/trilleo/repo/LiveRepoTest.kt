package net.trilleo.repo

import net.trilleo.blockhighlight.BlockPresets
import net.trilleo.suggest.correct.*
import net.trilleo.suggest.model.CatalogList
import net.trilleo.suggest.model.Catalogue
import net.trilleo.suggest.model.CommandCatalog
import net.trilleo.suggest.model.LiveCommands
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable

/**
 * Hex against the repositories as they are today. Downloads about 25 MB, so it only runs when asked to:
 *
 *     HEX_REPO_LIVE=1 ./gradlew test --rerun --tests '*LiveRepoTest*'
 *
 * Worth doing before a release, and first of all when somebody reports that live data has stopped working.
 */
@EnabledIfEnvironmentVariable(named = "HEX_REPO_LIVE", matches = "1")
class LiveRepoTest {
    private companion object {
        val snapshots = RepoSource.entries.associateWith { RepoFetcher.fetch(it, null, RepoFetcher.latest(it)) }
        val data = RepoParser.parse(snapshots)
    }

    @Test
    fun `everything still reads`() {
        println(
            "${data.items.size} items, ${data.recipes.size} recipes, ${data.sackItems.size} in sacks, ${data.warpNames.size} warps, " +
                    "${data.islands.size} islands, ${data.shards.size} shards, ${data.entities.size} mobs, ${data.contacts.size} contacts, " +
                    "${data.materials.size} materials, ${snapshots.getValue(RepoSource.NEU).files.values.sumOf { it.size } / 1024} KiB kept",
        )
        assertEquals(emptyList<String>(), data.problems)
        assertTrue(CatalogList.entries.all { it.values(data).isNotEmpty() })
    }

    @Test
    fun `the warps fit the ones that ship`() {
        val file = CommandCatalog.read()!!
        val before = file.commands.single { it.name == "warp" }.places.flatMap { it.names }.toSet()
        LiveCommands.merge(file, data)
        val places = file.commands.single { it.name == "warp" }.places
        val after = places.flatMap { it.names }
        println("new: ${after - before}; no longer listed: ${before - data.warpNames}; sunk: ${places.filter { it.doubtful }.map { it.names }}")
        assertEquals(after.size, after.toSet().size)
        assertTrue(after.containsAll(before))
        val catalogue = Catalogue(file, data)
        for (bad in listOf("crimson_isle", "the_end", "dwarven_mines", "deep_caverns", "gold_mine", "arena", "magma", "stronghold")) {
            assertFalse(catalogue.knows("warp $bad"), bad)
        }
    }

    @Test
    fun `the block presets that ship are all known`() {
        val keys = data.materials.map { it.key }.toSet()
        println("only here: ${BlockPresets.bundled.map { it.key } - keys}; only there: ${keys - BlockPresets.bundled.map { it.key }.toSet()}")
        assertTrue("mithril" in keys && "ruby" in keys)
    }

    @Test
    fun `no name in the data is taken for a misspelled word`() {
        val file = Vocabulary.file()
        val corrector = Corrector(Vocabulary.words(), file.typos, HandsOff(file.special + file.slang))
        val names = corrector.unusual(data.names())
        fun changed(): List<String> = names.filter { name ->
            corrector.check("i think that the $name is really good now", ChatFixes.MISTAKES, null, 0.9, null) != null
        }
        println("${changed().size} of ${names.size} names would be changed without the data")
        corrector.handsOff.know(names)
        assertEquals(emptyList<String>(), changed())
    }

    @Test
    fun `a small update comes to the same as a full download`() {
        val source = RepoSource.NEU
        val latest = snapshots.getValue(source)
        val old = RepoFetcher.fetch(source, null, RepoFetcher.latest(source, "${latest.commit}~4"))
        // Not through fetch, which would hide a failure here by downloading everything.
        val updated = RepoFetcher.changes(source, old, latest.commit)!!
        val differing = latest.files.keys.filter { path -> !latest.files[path].contentEquals(old.files[path]) }
        println("${differing.size} files differ after four commits")
        assertEquals(latest.commit, updated.commit)
        assertEquals(latest.files.keys, updated.files.keys)
        assertEquals(emptyList<String>(), latest.files.keys.filter { !latest.files[it].contentEquals(updated.files[it]) })
    }
}

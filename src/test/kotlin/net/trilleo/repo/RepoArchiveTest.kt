package net.trilleo.repo

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** What is taken out of a download, how it is kept, and how a small update is put on top of it. */
class RepoArchiveTest {

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
            }
        }
        return out.toByteArray()
    }

    private fun text(content: ByteArray?): String? = content?.let { String(it) }

    // ---- downloads -------------------------------------------------------------------------------------

    @Test
    fun `only what Hex reads is kept`() {
        val files = RepoArchive.unpack(
            zip(
                "SkyHanni-REPO-abc/" to "",
                "SkyHanni-REPO-abc/constants/Warps.json" to "{}",
                "SkyHanni-REPO-abc/constants/Garden.json" to "{}",
                "SkyHanni-REPO-abc/README.md" to "hello",
            ).inputStream(),
            RepoSource.SKYHANNI,
        )
        assertEquals(setOf("constants/Warps.json"), files.keys)
    }

    @Test
    fun `an archive of something else is refused`() {
        assertThrows(IOException::class.java) { RepoArchive.unpack(zip("x/readme" to "").inputStream(), RepoSource.NEU) }
        assertThrows(IOException::class.java) { RepoArchive.unpack("<html>".byteInputStream(), RepoSource.NEU) }
        assertThrows(IOException::class.java) {
            RepoArchive.unpack(zip("x/../../items/EVIL.json" to "{}").inputStream(), RepoSource.NEU)
        }
    }

    @Test
    fun `a file far past any sane size is refused, whatever it says its size is`() {
        val huge = zip("x/constants/Warps.json" to "0".repeat(9 * 1024 * 1024))
        assertThrows(IOException::class.java) { RepoArchive.unpack(huge.inputStream(), RepoSource.SKYHANNI) }
    }

    // ---- the stored copy -------------------------------------------------------------------------------

    @Test
    fun `what is stored comes back`(@TempDir dir: Path) {
        val store = RepoStore(dir.resolve("repo"))
        assertNull(store.load(RepoSource.NEU))
        assertEquals(0L, store.checked(RepoSource.NEU))

        store.save(RepoSource.NEU, RepoFixtures.snapshot(RepoFixtures.neu))
        val back = store.load(RepoSource.NEU)!!
        assertEquals(RepoFixtures.COMMIT, back.commit)
        assertEquals(RepoFixtures.neu.keys, back.files.keys)
        assertEquals(text(RepoFixtures.neu.getValue(RepoSource.SHARDS)), back.text(RepoSource.SHARDS))
        assertTrue(store.checked(RepoSource.NEU) > 0)
        assertEquals(listOf("neu.zip"), Files.list(dir.resolve("repo")).use { files -> files.map { "${it.fileName}" }.toList() })
    }

    @Test
    fun `a damaged copy, or one from a newer build, counts as none`(@TempDir dir: Path) {
        val store = RepoStore(dir)
        Files.writeString(dir.resolve("neu.zip"), "half a zi")
        assertNull(store.load(RepoSource.NEU))
        Files.write(dir.resolve("neu.zip"), zip(".hex.json" to """{"format": 9999, "commit": "abc"}"""))
        assertNull(store.load(RepoSource.NEU))
    }

    @Test
    fun `a copy from an older build is read, but known for what it is`(@TempDir dir: Path) {
        val store = RepoStore(dir)
        Files.write(dir.resolve("neu.zip"), zip(".hex.json" to """{"format": 1, "commit": "abc"}""", "items/A.json" to """{"id": "A", "name": "Ay"}"""))
        val old = store.load(RepoSource.NEU)!!
        assertTrue(old.outdated)
        assertEquals("Ay", RepoParser.parse(mapOf(RepoSource.NEU to old)).items["A"]!!.name)
        store.save(RepoSource.NEU, RepoFixtures.snapshot(RepoFixtures.neu))
        assertFalse(store.load(RepoSource.NEU)!!.outdated)
    }

    @Test
    fun `new needs of one source don't make the other's copy an old one`(@TempDir dir: Path) {
        val store = RepoStore(dir)
        for (source in RepoSource.entries) {
            Files.write(dir.resolve("${source.name.lowercase()}.zip"), zip(".hex.json" to """{"format": 2, "commit": "abc"}"""))
        }
        assertTrue(store.load(RepoSource.SKYHANNI)!!.outdated, "it has no areas yet")
        assertFalse(store.load(RepoSource.NEU)!!.outdated, "and the large one stays as it is")
    }

    @Test
    fun `an island's graph is kept as the names of its areas`() {
        val graph = """{"1": {"Position": "0:0:0", "Name": "Village", "Tags": ["area"]}}"""
        val files = RepoArchive.unpack(zip("x/constants/island_graphs/HUB.json" to graph, "x/constants/Warps.json" to "{}").inputStream(), RepoSource.SKYHANNI)
        assertEquals("""{"areas":["Village"],"small":[]}""", text(files["constants/island_graphs/HUB.json"]))
    }

    // ---- small updates ---------------------------------------------------------------------------------

    private fun delta(status: String, vararg files: String): RepoDelta? = RepoDelta.parse(
        JsonParser.parseString("""{"status": "$status", "files": [${files.joinToString()}]}""").asJsonObject, RepoSource.NEU,
    )

    private fun file(name: String, status: String, before: String? = null) =
        """{"filename": "$name", "status": "$status"${before?.let { """, "previous_filename": "$it"""" } ?: ""}}"""

    @Test
    fun `an update says what to fetch and what to drop`() {
        val delta = delta(
            "ahead",
            file("items/NEW.json", "added"), file("items/OLD.json", "modified"), file("items/GONE.json", "removed"),
            file("items/B.json", "renamed", "items/A.json"), file("README.md", "modified"), file("items/A.json", "added"),
        )!!
        assertEquals(setOf("items/NEW.json", "items/OLD.json", "items/B.json", "items/A.json"), delta.changed)
        assertEquals(setOf("items/GONE.json"), delta.removed, "A was renamed, and then there was another A")

        val before = RepoSnapshot("old", mapOf("items/OLD.json" to "1".toByteArray(), "items/GONE.json" to "1".toByteArray(), "x" to "1".toByteArray()))
        val after = delta.apply(before, "new", delta.changed.associateWith { "2".toByteArray() })
        assertEquals("new", after.commit)
        assertEquals(setOf("items/OLD.json", "x", "items/NEW.json", "items/B.json", "items/A.json"), after.files.keys)
        assertEquals("2", after.text("items/OLD.json"))
        assertThrows(IllegalStateException::class.java) { delta.apply(before, "new", emptyMap()) }
    }

    @Test
    fun `when an update cannot be trusted or is not worth it, everything is fetched`() {
        assertNull(delta("diverged", file("items/A.json", "modified")))
        assertNull(delta("behind"))
        assertNull(delta("ahead", *Array(300) { file("other/$it.txt", "modified") }), "GitHub stops listing at 300")
        assertNull(delta("ahead", *Array(RepoDelta.MOST_FILES + 1) { file("items/$it.json", "modified") }))
        assertNotNull(delta("ahead", *Array(299) { file("other/$it.txt", "modified") }))
        assertTrue(delta("identical")!!.changed.isEmpty())
    }
}

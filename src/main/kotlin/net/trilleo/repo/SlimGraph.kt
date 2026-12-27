package net.trilleo.repo

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.*

/**
 * Cuts one of SkyHanni's island graphs down to the names of the areas in it, before it is stored.
 *
 * A graph is thousands of points to walk between, for finding a way across an island. Some of the points carry the name
 * of the area they are in, which makes the graphs the one place that lists every area of every island.
 *
 * [RepoParser] reads what this writes. A change here means raising [RepoSource.format].
 */
internal object SlimGraph {
    /** What the walls between two areas are called. */
    private const val NOWHERE = "no_area"
    private const val AREA = "area"
    private const val SMALL_AREA = "small_area"

    /** A graph that does not parse comes back empty, so that it costs its own island's areas and nothing else. */
    fun cut(content: ByteArray): ByteArray = runCatching {
        cut(JsonParser.parseString(String(content, Charsets.UTF_8)).asJsonObject)
    }.getOrElse { JsonObject() }.toString().toByteArray(Charsets.UTF_8)

    private fun cut(graph: JsonObject): JsonObject {
        val areas = TreeSet<String>()
        val small = TreeSet<String>()
        graph.entrySet().forEach { (_, value) ->
            val point = value.takeIf { it.isJsonObject }?.asJsonObject ?: return@forEach
            val name = (point["Name"] ?: point["name"])?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
            if (name.isEmpty() || name == NOWHERE) return@forEach
            val tags = (point["Tags"] ?: point["tags"])?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.asString }.orEmpty()
            if (AREA in tags) areas += name else if (SMALL_AREA in tags) small += name
        }
        return JsonObject().apply {
            add("areas", array(areas))
            add("small", array(small - areas))
        }
    }

    private fun array(names: Collection<String>) = JsonArray().apply { names.forEach { add(it) } }
}

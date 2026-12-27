package net.trilleo.repo

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** What is kept of an island's graph: the names of its areas. */
class SlimGraphTest {
    private fun cut(text: String) = JsonParser.parseString(String(SlimGraph.cut(text.toByteArray()))).asJsonObject
    private fun names(text: String, key: String) = cut(text)[key].asJsonArray.map { it.asString }

    private val graph = """{
        "1": {"Position": "1:2:3", "Neighbours": {"2": 1.5}},
        "2": {"Position": "1:2:4", "Name": "Village", "Tags": ["area"]},
        "3": {"Position": "1:2:5", "Name": "Bank", "Tags": ["small_area"]},
        "4": {"Position": "1:2:6", "Name": "Village", "Tags": ["small_area"]},
        "5": {"Position": "1:2:7", "Name": "Kat", "Tags": ["npc"]},
        "6": {"Position": "1:2:8", "Name": "no_area", "Tags": ["area"]}
    }"""

    @Test
    fun `only the names of areas are kept`() {
        assertEquals(listOf("Village"), names(graph, "areas"))
        assertEquals(listOf("Bank"), names(graph, "small"), "an area that is both is the larger one")
        assertEquals(setOf("areas", "small"), cut(graph).keySet())
    }

    @Test
    fun `a graph that makes no sense is an empty one`() {
        assertEquals(0, cut("nonsense").size())
        assertEquals(emptyList<String>(), names("{}", "areas"))
    }
}

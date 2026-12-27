package net.trilleo.repo

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.trilleo.util.TextClean
import java.util.*

/**
 * Cuts one of NotEnoughUpdates' item files down to what Hex reads, before it is stored.
 *
 * Most of such a file is NBT from Minecraft 1.8, and most of that is the signature of a head's skin. What is taken out
 * of it is what the item looks like, in the few words that takes. Recipes come in one shape per kind upstream, and
 * leave here in one shape for all.
 *
 * [RepoParser] reads what this writes. A change here means raising [RepoArchive.FORMAT].
 */
internal object SlimItem {
    private const val BOOK = "Enchanted Book"
    private const val PET_NAME = "[Lvl "
    private val GRID = listOf("A1", "A2", "A3", "B1", "B2", "B3", "C1", "C2", "C3")

    private val MODEL = Regex("""ItemModel:"([a-z0-9_:/.\-]+)"""")
    private val SKIN = Regex("""Value:"([A-Za-z0-9+/=]+)"""")
    private val SKIN_HASH = Regex("""/texture/([0-9a-fA-F]{20,64})""")
    private val COLOR = Regex("""[{,]color:(\d+)""")
    private val GLINT = Regex("""[{,]ench:\[""")
    private val NEEDS = Regex("""^Requires:?\s*""")

    /**
     * A file that does not parse comes back as an empty object rather than failing the download. One typo upstream must
     * not cost the other nine thousand items.
     */
    fun cut(content: ByteArray): ByteArray = runCatching {
        cut(JsonParser.parseString(String(content, Charsets.UTF_8)).asJsonObject)
    }.getOrElse { JsonObject() }.toString().toByteArray(Charsets.UTF_8)

    private fun cut(item: JsonObject): JsonObject {
        val slim = JsonObject()
        slim.addProperty("id", item["internalname"].asString)
        val lore = item.list("lore").map { it.asString }
        val plain = lore.map(TextClean::strip)
        val name = TextClean.strip(item["displayname"].asString)
        // Every enchanted book is called that. Which one it is stands below the line about the anvil.
        val book = if (name == BOOK) plain.firstOrNull { it.isNotEmpty() && !it.startsWith("Combinable") } else null
        slim.addProperty("name", book ?: name)
        plain.lastOrNull()?.let { slim.addProperty("type", it) }
        // A pet's lore has gaps in it for the numbers of its level. Without them only the ends make sense.
        val shown = if (name.startsWith(PET_NAME)) listOfNotNull(lore.firstOrNull(), lore.lastOrNull()).distinct() else lore
        if (shown.isNotEmpty()) slim.add("lore", JsonArray().apply { shown.forEach { add(it) } })
        item.list("info").firstOrNull { it.asString.startsWith("https://") }?.let { slim.addProperty("wiki", it.asString) }
        item.text("crafttext")?.let { slim.addProperty("needs", TextClean.strip(it).replace(NEEDS, "")) }
        look(item)?.let { slim.add("look", it) }

        val recipes = recipes(item)
        if (recipes.any { it["k"].asString == LiveRecipe.Kind.CRAFT.id }) slim.addProperty("crafted", true)
        if (recipes.isNotEmpty()) slim.add("recipes", JsonArray().apply { recipes.forEach { add(it) } })
        return slim
    }

    private fun look(item: JsonObject): JsonObject? {
        val look = JsonObject()
        look.addProperty("item", item.text("itemid") ?: return null)
        item["damage"]?.asInt?.takeIf { it != 0 }?.let { look.addProperty("damage", it) }
        val tag = item.text("nbttag").orEmpty()
        MODEL.find(tag)?.let { look.addProperty("model", it.groupValues[1]) }
        SKIN.find(tag)?.let { skin ->
            val json = runCatching { String(Base64.getDecoder().decode(skin.groupValues[1]), Charsets.UTF_8) }.getOrDefault("")
            SKIN_HASH.find(json)?.let { look.addProperty("skin", it.groupValues[1].lowercase(Locale.ROOT)) }
        }
        COLOR.find(tag)?.let { look.addProperty("color", it.groupValues[1].toInt()) }
        if (GLINT.containsMatchIn(tag)) look.addProperty("glint", true)
        return look
    }

    // ---- recipes -----------------------------------------------------------------------------------------

    private fun recipes(item: JsonObject): List<JsonObject> {
        // The older of the two ways to write a crafting recipe. A few items have both, saying the same.
        val old = item["recipe"]?.takeIf { it.isJsonObject }?.asJsonObject?.let { listOf(it) }.orEmpty()
        return (old + item.list("recipes").filter { it.isJsonObject }.map { it.asJsonObject })
            .mapNotNull { runCatching { recipe(it) }.getOrNull() }.distinct()
    }

    private fun recipe(json: JsonObject): JsonObject? = when (json.text("type") ?: "crafting") {
        "crafting" -> recipe(LiveRecipe.Kind.CRAFT, GRID.map { json.text(it).orEmpty() }, json["count"]?.asLong ?: 1)
            ?.apply { json.text("overrideRecipeId")?.let { addProperty("menu", it) } }

        "forge" -> recipe(LiveRecipe.Kind.FORGE, json.list("inputs").map { it.asString }, json["count"]?.asLong ?: 1)
            ?.apply { addProperty("s", json["duration"]?.asLong ?: 0) }

        "katgrade" -> recipe(
            LiveRecipe.Kind.KAT,
            listOf(json["input"].asString) + json.list("items").map { it.asString } + "${Ingredient.COINS}:${json["coins"].asLong}",
            1,
        )?.apply { addProperty("s", json["time"]?.asLong ?: 0) }

        // How much is asked for varies from day to day, so this is the most it can be.
        "trade" -> recipe(LiveRecipe.Kind.TRADE, listOf(json["max"]?.let { "${json["cost"].asString}:${it.asLong}" } ?: json["cost"].asString), 1)
            ?.apply { addProperty("out", json["result"].asString) }

        "npc_shop" -> recipe(LiveRecipe.Kind.SHOP, json.list("cost").map { it.asString }, 1)
            ?.apply { addProperty("out", json["result"].asString) }

        else -> null
    }

    private fun recipe(kind: LiveRecipe.Kind, slots: List<String>, count: Long): JsonObject? {
        if (slots.all { it.isBlank() }) return null
        return JsonObject().apply {
            addProperty("k", kind.id)
            add("in", JsonArray().apply { slots.forEach { add(it) } })
            if (count > 1) addProperty("n", count)
        }
    }

    private fun JsonObject.list(key: String): List<com.google.gson.JsonElement> = this[key]?.takeIf { it.isJsonArray }?.asJsonArray?.toList().orEmpty()

    private fun JsonObject.text(key: String): String? =
        this[key]?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
}

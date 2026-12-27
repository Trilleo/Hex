package net.trilleo.finder.model

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import net.trilleo.skyblock.item.ItemType
import net.trilleo.skyblock.item.Upgrades
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * One profile's places on disk: gzipped JSON, with each distinct item written once and referred to by number.
 *
 * A place that does not read is left out rather than failing the file. A file from a newer Hex throws [TooNew], so the
 * caller can leave it alone instead of overwriting it.
 */
object LedgerFile {
    const val VERSION: Int = 1

    class TooNew(version: Int) : IOException("version $version, but this Hex reads at most $VERSION")

    private val GSON = Gson()

    fun write(places: Collection<StoredPlace>, out: OutputStream) {
        val faces = LinkedHashMap<ItemFace, Int>()
        val placeArray = JsonArray()
        for (place in places) {
            val items = JsonArray()
            for (item in place.items) {
                items.add(JsonArray().apply {
                    add(faces.getOrPut(item.face) { faces.size })
                    add(item.slot)
                    add(item.count)
                    item.uuid?.let { add(it) }
                })
            }
            placeArray.add(JsonObject().apply {
                addProperty("key", place.key.encode())
                addProperty("read_at", place.readAt)
                if (place.updatedAt != 0L) addProperty("updated_at", place.updatedAt)
                if (place.title.isNotEmpty()) addProperty("title", place.title)
                if (place.label.isNotEmpty()) addProperty("label", place.label)
                place.other?.let { addProperty("other", it.toString()) }
                if (place.unsure) addProperty("unsure", true)
                add("items", items)
            })
        }
        val faceArray = JsonArray()
        for (face in faces.keys) {
            faceArray.add(JsonObject().apply {
                face.id?.let { addProperty("id", it) }
                addProperty("name", face.name)
                if (face.detail.isNotEmpty()) addProperty("detail", face.detail)
                if (face.lore.isNotEmpty()) add("lore", JsonArray().apply { face.lore.forEach { add(it) } })
                if (face.look.isNotEmpty()) addProperty("look", face.look)
                // Most items are what their id says.
                if (face.type != null && face.type != ItemType.ofId(face.id)) addProperty("type", face.type)
                if (!face.upgrades.isEmpty) add("upgrades", GSON.toJsonTree(face.upgrades))
            })
        }
        val root = JsonObject().apply {
            addProperty("version", VERSION)
            add("items", faceArray)
            add("places", placeArray)
        }
        GZIPOutputStream(out).writer().use { GSON.toJson(root, it) }
    }

    fun read(input: InputStream): List<StoredPlace> {
        val root = GZIPInputStream(input).reader().use { JsonParser.parseReader(it) }.asJsonObject
        val version = root.get("version")?.asInt ?: throw IOException("no version")
        if (version > VERSION) throw TooNew(version)
        val faces = root.getAsJsonArray("items").map { runCatching { face(it.asJsonObject) }.getOrNull() }
        return root.getAsJsonArray("places").mapNotNull { runCatching { place(it.asJsonObject, faces) }.getOrNull() }
    }

    private fun face(json: JsonObject) = ItemFace(
        id = json.text("id"),
        name = json.get("name").asString,
        detail = json.text("detail").orEmpty(),
        lore = json.getAsJsonArray("lore")?.map { it.asString }.orEmpty(),
        look = json.text("look").orEmpty(),
        type = json.text("type") ?: ItemType.ofId(json.text("id")),
        upgrades = json.getAsJsonObject("upgrades")?.let(::upgrades) ?: Upgrades.NONE,
    )

    private fun upgrades(json: JsonObject) = Upgrades(
        reforge = json.text("reforge").orEmpty(),
        stars = json["stars"]?.asInt ?: 0,
        recombobulated = json["recombobulated"]?.asBoolean ?: false,
        potatoBooks = json["potatoBooks"]?.asInt ?: 0,
        enchantments = json["enchantments"]?.asInt ?: 0,
        gemstones = json["gemstones"]?.asInt ?: 0,
        others = json["others"]?.asInt ?: 0,
        trained = json["trained"]?.asBoolean ?: false,
    )

    private fun place(json: JsonObject, faces: List<ItemFace?>): StoredPlace? {
        val key = PlaceKey.decode(json.get("key").asString) ?: return null
        val items = json.getAsJsonArray("items").mapNotNull { element ->
            val item = element.asJsonArray
            val face = faces.getOrNull(item[0].asInt) ?: return@mapNotNull null
            StoredItem(face, item[1].asInt, item[2].asInt, if (item.size() > 3) item[3].asString else null)
        }
        return StoredPlace(
            key = key,
            items = items,
            readAt = json.get("read_at").asLong,
            updatedAt = json.get("updated_at")?.asLong ?: 0,
            title = json.text("title").orEmpty(),
            label = json.text("label").orEmpty(),
            other = json.text("other")?.let(BlockSpot::parse),
            unsure = json.get("unsure")?.asBoolean ?: false,
        )
    }

    private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.asString
}

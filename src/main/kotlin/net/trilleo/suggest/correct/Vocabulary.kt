package net.trilleo.suggest.correct

import com.google.gson.reflect.TypeToken
import net.trilleo.config.JsonConfig
import java.io.InputStream

/** `vocabulary.json`: what corrections know beyond the dictionary. The file says what each list is for. */
class VocabularyFile {
    var special: MutableList<String> = mutableListOf()
    var slang: MutableList<String> = mutableListOf()
    var typos: MutableMap<String, String> = mutableMapOf()
}

/**
 * Reads the two bundled files corrections work from.
 *
 * From the classpath rather than the resource manager, for the reasons [net.trilleo.suggest.model.CommandCatalog]
 * gives. Takes a few tenths of a second, so it is not for the game's own thread.
 */
object Vocabulary {
    private const val WORDS = "/assets/hex/suggest/words.txt"
    private const val VOCABULARY = "/assets/hex/suggest/vocabulary.json"

    fun words(): WordList = open(WORDS).bufferedReader().useLines(WordList::parse)

    fun file(): VocabularyFile = open(VOCABULARY).bufferedReader().use { reader ->
        JsonConfig.GSON.fromJson(reader, object : TypeToken<VocabularyFile>() {}.type)
    }

    private fun open(path: String): InputStream =
        checkNotNull(javaClass.getResourceAsStream(path)) { "$path is missing from the mod" }
}

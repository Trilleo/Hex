package net.trilleo.suggest.model

import com.google.gson.reflect.TypeToken
import net.trilleo.config.JsonConfig
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.SkyblockEvents
import net.trilleo.suggest.context.ChatCues
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.ContextSources
import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.outcome.RefusalKind
import net.trilleo.suggest.outcome.Refusals
import org.slf4j.LoggerFactory
import java.io.InputStreamReader
import java.util.*

/**
 * One command the catalogue describes.
 *
 * @property name the command word, without its slash.
 * @property aliases other names for the same command, sharing everything below.
 * @property slots what each argument position holds, by name (`"enum"`, `"player"`, `"text"`). The last
 *   entry repeats for every remaining position, so `["player", "text"]` is "one name then a message".
 * @property values known values for the **first** argument only — subcommands, mostly. Deeper
 *   positions are left to what the player actually types, because the useful values there are personal
 *   (which players you message, which items you look up) rather than universal.
 * @property places the same, for a command that takes you somewhere.
 * @property from where the rest of its values come from: a list too long, or too often out of date, to be written down
 *   here. See [CatalogList].
 * @property open which of [values] need something after them. `"*"` for every value out of [from].
 * @property prior how strongly to suggest this before the player has ever used it, from 0 to 1.
 * @property bare whether the command on its own is a thing anyone runs. False for the likes of `/warp`,
 *   which is never useful without a destination and would otherwise sit at the top of the list doing nothing.
 */
class CatalogCommand {
    var name: String = ""
    var aliases: MutableList<String> = mutableListOf()
    var slots: MutableList<String> = mutableListOf()
    var values: MutableList<String> = mutableListOf()

    /** Further words the command knows that are not worth offering, listed only so they are not taken for a name. */
    var words: MutableList<String> = mutableListOf()

    /** Whether a player's name may stand where a subcommand would: `/party Notch` for `/party invite Notch`. */
    var direct: Boolean = false
    var places: MutableList<CatalogPlace> = mutableListOf()
    var from: String = ""
    var open: MutableList<String> = mutableListOf()
    var prior: Double = 0.5
    var bare: Boolean = true
}

/**
 * Somewhere a command goes, under every name it has.
 *
 * @property names the first is the one to offer; the rest are recognised and rank behind it.
 * @property islands the island this is the way onto, under each name Hypixel has given it. Empty for a spot *within*
 *   an island, which is worth warping to from that same island.
 * @property doubtful whether it may be gone. Set by [LiveCommands], never in the file.
 */
class CatalogPlace {
    var names: MutableList<String> = mutableListOf()
    var islands: MutableList<String> = mutableListOf()

    @Transient
    var doubtful: Boolean = false
}

/** The lists a command can draw its values [CatalogCommand.from], as they stand in the live repositories. */
enum class CatalogList(val values: (SkyblockData) -> List<String>) {
    /** Items a sack can hold. */
    SACKS({ it.sackItems }),

    /** Items that can be crafted. */
    RECIPES({ it.recipes }),

    /** People on the Abiphone. */
    CONTACTS({ it.contacts });

    companion object {
        fun of(name: String): CatalogList? = entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    }
}

/** A slot layout for a command *and its first argument*, for subcommands that change the shape. */
class CatalogSubcommand {
    var name: String = ""
    var sub: String = ""
    var slots: MutableList<String> = mutableListOf()
}

/** A chat cue: the tag to raise, the phrases that raise it, and the lines that answer it. */
class CatalogCue {
    var tag: String = ""
    var phrases: MutableList<String> = mutableListOf()
    var answers: MutableList<String> = mutableListOf()
}

/** One more wording for a refusal. See [Refusals.Rule]. */
class CatalogRefusal {
    var kind: String = ""
    var starts: String = ""
    var commands: MutableList<String> = mutableListOf()
}

class CatalogFile {
    var version: Int = 1

    /** The servers these commands belong to, as [Servers.canonical] names them. */
    var servers: MutableList<String> = mutableListOf()

    /** Commands mods send by themselves, which must not be taken for the player's. */
    var automatic: MutableList<String> = mutableListOf()
    var commands: MutableList<CatalogCommand> = mutableListOf()
    var subcommands: MutableList<CatalogSubcommand> = mutableListOf()

    /** Whole lines that do the same thing. */
    var same: MutableList<MutableList<String>> = mutableListOf()
    var refusals: MutableList<CatalogRefusal> = mutableListOf()

    /** Items carried for something other than what they are, as `kind -> parts of the Skyblock id`. Asked first. */
    var itemNames: MutableMap<String, MutableList<String>> = mutableMapOf()

    /** Broad item classes, as `kind -> what Hypixel calls such an item at the end of its lore`. */
    var itemCategories: MutableMap<String, MutableList<String>> = mutableMapOf()

    /**
     * The same from the id alone, as `kind -> substrings matched against the uppercase Skyblock id`, for an item
     * whose category is not known: one newer than the repository, or any at all without it.
     *
     * Substrings rather than a list of ids, because Skyblock has hundreds of pickaxes and will have more next
     * month. `"PICKAXE"` and `"DRILL"` between them cover every mining tool that exists or will exist, in two
     * entries, with nothing to maintain when a new one ships.
     */
    var itemKinds: MutableMap<String, MutableList<String>> = mutableMapOf()

    var cues: MutableList<CatalogCue> = mutableListOf()

    /**
     * Extra Skyblock event names to recognise on the scoreboard sidebar, on top of the built-in ones.
     *
     * Here rather than in code because Hypixel adds and renames events far faster than a mod ships, and an
     * event name is exactly the kind of thing that should be a data edit.
     */
    var events: MutableList<String> = mutableListOf()
}

/**
 * The bundled knowledge of what Hypixel Skyblock's commands are, so day one is not blank.
 *
 * **Everything here is a weak prior and nothing here is a fact the model defends.** A catalogue entry the
 * player never uses decays out of the shortlist; one they use becomes a real learned key with a real count,
 * at which point the catalogue's opinion is a rounding error against their own behaviour. That is what makes
 * it safe to ship a list that is inevitably a little wrong: Hypixel renames warps and adds commands, and the
 * cost of a stale entry is one suggestion nobody picks rather than a wrong answer anybody is stuck with. The
 * **Command Suggestions** tab can switch the priors off entirely for anyone who would rather start clean.
 *
 * Read from the **classpath** rather than through the resource manager, for the reasons
 * [net.trilleo.reminder.preset.ReminderPresets] sets out: it is needed at feature init, before the first
 * resource reload, and a resource pack must not be able to override it.
 *
 * Installing itself into [CommandParser], [ContextSources] and [ChatCues] through their hooks — rather than
 * having them import this — is what keeps those three usable before any asset has loaded, and testable
 * without one.
 */
object CommandCatalog {
    private val LOGGER = LoggerFactory.getLogger("hex/suggest")

    private const val RESOURCE = "/assets/hex/suggest/commands.json"

    /** The catalogue as the ranker sees it. Empty until [load]. */
    @Volatile
    var lexicon: Lexicon = Lexicon.Empty
        private set

    /** Commands that are never the player's own. */
    @Volatile
    var automatic: Set<String> = setOf("locraw")
        private set

    val size: Int get() = lexicon.lines.size

    /** Reads the catalogue, installs it, and does so again whenever there is newer Skyblock data to go with it. */
    fun load() {
        SkyblockRepo.onChange { data -> prepare(data) ?: {} }
        prepare(SkyblockRepo.data)?.invoke()
    }

    /**
     * Reads the catalogue and brings it up to date with [data]. Returns what installs it into everything that consumes
     * it, which has to happen on the client thread, or null when there is no catalogue.
     *
     * A failure here is logged and otherwise ignored. The player's own model is the part that matters and it
     * lives in a different file entirely; a broken catalogue costs cold-start suggestions and nothing else.
     */
    private fun prepare(data: SkyblockData): (() -> Unit)? {
        val file = runCatching { read() }
            .onFailure { LOGGER.error("Failed to read the bundled command catalogue", it) }
            .getOrNull()
        if (file == null) {
            LOGGER.warn("No bundled command catalogue found; suggestions will start from scratch")
            return null
        }
        LiveCommands.merge(file, data)
        val catalogue = Catalogue(file, data)
        return { install(file, catalogue) }
    }

    private fun install(file: CatalogFile, catalogue: Catalogue) {
        lexicon = catalogue
        automatic = file.automatic.mapTo(HashSet(), ::fold)

        CommandParser.slotProvider = catalogue::slotsFor
        Ranker.lexicon = catalogue
        Refusals.install(refusalRules(file))
        ContextSources.kindProvider = catalogue::kindOf
        ChatCues.install(file.cues.filter { it.tag.isNotBlank() && it.phrases.isNotEmpty() }
            .map { ChatCues.Cue(it.tag, it.phrases.map { phrase -> phrase.lowercase(Locale.ROOT) }) })
        SkyblockEvents.installEvents(file.events)

        LOGGER.info("Loaded {} catalogued command line(s)", size)
    }

    /** Parses the bundled file, or returns null when it is not there. Touches nothing outside this object. */
    fun read(): CatalogFile? {
        val stream = javaClass.getResourceAsStream(RESOURCE) ?: return null
        return InputStreamReader(stream, Charsets.UTF_8).use { reader ->
            JsonConfig.GSON.fromJson<CatalogFile>(reader, object : TypeToken<CatalogFile>() {}.type)
        }
    }

    /** Rules naming a kind this build does not know are dropped, since there is no safe guess at what one means. */
    private fun refusalRules(file: CatalogFile): List<Refusals.Rule> = file.refusals.mapNotNull { entry ->
        val kind = RefusalKind.of(entry.kind) ?: return@mapNotNull null
        val starts = entry.starts.trim().lowercase(Locale.ROOT).ifEmpty { return@mapNotNull null }
        Refusals.Rule(kind, starts, entry.commands.mapTo(HashSet(), ::fold).ifEmpty { null })
    }

    internal fun fold(raw: String): String = raw.trim().removePrefix("/").lowercase(Locale.ROOT)
}

/**
 * [CatalogFile] turned inside out: from a list of commands into the questions the rest of the feature asks.
 *
 * Built once, reads nothing, and depends on no part of the game, so the shipped file itself can be tested.
 */
class Catalogue(file: CatalogFile, private val data: SkyblockData = SkyblockData.EMPTY) : Lexicon {

    override val lines: Map<String, String>
    override val commands: Set<String> get() = families.keys
    private val priors = HashMap<String, Double>()

    /** Slot layouts, keyed by `name` and by `"name sub"`. */
    private val slots = HashMap<String, List<SlotKind>>()
    private val canonical = HashMap<String, String>()
    private val families = HashMap<String, List<String>>()
    private val arrivals = HashMap<String, Set<String>>()
    private val open = HashSet<String>()

    /** The subcommands of each command that also takes a name in their place. */
    private val direct = HashMap<String, Set<String>>()
    private val servers = file.servers.mapTo(HashSet(), Servers::canonical)
    private val answers = HashMap<String, List<String>>()

    /** What follows each command, by command. See [arguments]. */
    private val following = HashMap<String, List<Argument>>()
    private val travelling = HashSet<String>()

    /** The commands whose values come out of a list. See [completions]. */
    private val listed = HashMap<String, Listed>()

    /** `substring -> kind`, scanned linearly; a handful of entries, checked once per context snapshot. */
    private val itemNames = kinds(file.itemNames)
    private val itemCategories: Map<String, String> = kinds(file.itemCategories).toMap()
    private val itemKinds = kinds(file.itemKinds)

    init {
        val spelled = LinkedHashMap<String, String>()
        fun offer(line: String, prior: Double) {
            val key = line.lowercase(Locale.ROOT)
            spelled.putIfAbsent(key, line)
            priors.merge(key, prior, ::maxOf)
        }

        file.commands.forEach { command ->
            val name = CommandCatalog.fold(command.name).ifEmpty { return@forEach }
            val names = listOf(name) + command.aliases.map(CommandCatalog::fold).filter { it.isNotEmpty() }
            val prior = command.prior.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.5
            val kinds = command.slots.mapNotNull(::slotKind)
            val words = (command.values + command.words).mapTo(HashSet(), CommandCatalog::fold)
            names.forEach { called ->
                if (command.direct) direct[called] = words
                if (kinds.isNotEmpty()) slots[called] = kinds
                families[called] = names
                canonical[called] = name
                if (command.bare) offer(called, prior) else open += called
                command.values.map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { i, value ->
                    offer("$called $value", prior * EXPANSION * (1.0 - IN_ORDER * i))
                }
                command.places.forEach { place ->
                    val first = place.names.firstOrNull()?.let(CommandCatalog::fold) ?: return@forEach
                    place.names.forEachIndexed { i, raw ->
                        val line = "$called ${CommandCatalog.fold(raw)}"
                        offer(line, prior * if (i == 0 && !place.doubtful) EXPANSION else OTHER_NAME)
                        canonical[line] = "$name $first"
                        if (place.islands.isNotEmpty()) {
                            arrivals[line] = place.islands.mapTo(HashSet()) { it.trim().lowercase(Locale.ROOT) }
                        }
                    }
                }
                command.open.forEach { open += "$called ${CommandCatalog.fold(it)}" }
                CatalogList.of(command.from)?.values?.invoke(data)?.takeIf { it.isNotEmpty() }?.let { values ->
                    listed[called] = Listed(values.associateBy { it.lowercase(Locale.ROOT) }, EVERYTHING in command.open)
                }
                following[called] = following(command)
                if (command.places.isNotEmpty()) travelling += called
            }
        }
        lines = spelled

        file.same.forEach { group ->
            val folded = group.map(CommandCatalog::fold).filter { it.isNotEmpty() }
            val first = canonical(folded.firstOrNull() ?: return@forEach)
            val islands = folded.firstNotNullOfOrNull { arrivals[it] }
            // Everything that already meant one of these means the whole group now: `warp island` with `warp home`.
            val meant = folded.mapTo(HashSet(), ::canonical)
            val everything = folded + spelled.keys.filter { canonical(it) in meant }
            everything.forEach { line ->
                canonical[line] = first
                if (islands != null) arrivals[line] = islands
            }
        }

        file.subcommands.forEach { entry ->
            val sub = CommandCatalog.fold(entry.sub)
            val kinds = entry.slots.mapNotNull(::slotKind)
            if (sub.isEmpty() || kinds.isEmpty()) return@forEach
            family(CommandCatalog.fold(entry.name)).forEach { slots["$it $sub"] = kinds }
        }
        file.cues.forEach { cue ->
            if (cue.answers.isNotEmpty()) answers[cue.tag] = cue.answers.map(CommandCatalog::fold)
        }
    }

    private fun kinds(byKind: Map<String, List<String>>): List<Pair<String, String>> = byKind.flatMap { (kind, patterns) ->
        patterns.mapNotNull { pattern ->
            pattern.trim().uppercase(Locale.ROOT).takeIf { it.isNotEmpty() }?.let { it to kind }
        }
    }

    /**
     * Values out of a list, by how they are typed.
     *
     * @property more whether the command wants something after one.
     */
    private class Listed(val values: Map<String, String>, val more: Boolean)

    /**
     * Prefixes first, then a word further in, then anything that has it anywhere: `/gfs coal` is after `COAL` and only
     * then `ENCHANTED_COAL`.
     */
    override fun completions(typed: String): Collection<String> {
        val name = typed.substringBefore(' ').lowercase(Locale.ROOT)
        val list = listed[name] ?: return emptyList()
        val asked = typed.substringAfter(' ', "").trimStart().lowercase(Locale.ROOT)
        if (asked.length < WORTH_LOOKING || ' ' in asked) return emptyList()
        return list.values.entries.filter { asked in it.key }
            .sortedWith(
                compareBy(
                    { (form, _) -> if (form.startsWith(asked)) 0 else if ("_$asked" in form) 1 else 2 },
                    { (form, _) -> form.length },
                    { (form, _) -> form },
                ),
            )
            .take(MOST_LISTED).map { "$name ${it.value}" }
    }

    override fun prior(key: String): Double = priors[key] ?: 0.0

    override fun canonical(key: String): String {
        canonical[key]?.let { return it }
        // Not a line listed whole, but `p kick foo` is still `party kick foo`.
        val name = key.substringBefore(' ')
        val real = families[name]?.first() ?: return key
        return if (real == name) key else real + key.substring(name.length)
    }

    override fun family(name: String): Collection<String> = families[name] ?: listOf(name)

    override fun leadsTo(key: String, island: String): Boolean = arrivals[key]?.contains(island) == true

    override fun open(key: String): Boolean {
        if (key in open) return true
        val list = listed[key.substringBefore(' ')] ?: return false
        return list.more && key.substringAfter(' ', "") in list.values
    }

    /**
     * Unknown counts as yes: before the server has been identified there is nothing to rule the commands out. So does
     * any island at all, because only Skyblock's scoreboard names one, whatever address it was reached by.
     */
    override fun appliesTo(context: ContextSnapshot): Boolean =
        servers.isEmpty() || !context.known(ContextSnapshot.SERVER) || context.known(ContextSnapshot.ISLAND) ||
                context[ContextSnapshot.SERVER] in servers

    override fun arguments(name: String): Collection<Argument> = following[name].orEmpty()

    override fun travels(name: String): Boolean = name in travelling

    override fun takesNames(name: String): Boolean = name in direct

    /**
     * Every word a command takes, and for a place the names of the island it is the way onto as well.
     *
     * The island's own name is what a player knows it by and very often not what the command wants: the Dwarven Mines
     * are `/warp mines`, and nothing about the spelling of either says so. Its first word alone counts too, where that
     * is not a word the command takes for something else.
     */
    private fun following(command: CatalogCommand): List<Argument> {
        val right = (command.values + command.words + command.places.flatMap { it.names })
            .map { it.trim() }.filter { it.isNotEmpty() }.associateBy(CommandCatalog::fold)
        val wrong = LinkedHashMap<String, String>()
        command.places.forEach { place ->
            val target = place.names.firstOrNull()?.let(CommandCatalog::fold) ?: return@forEach
            place.islands.map { it.trim().lowercase(Locale.ROOT) }.forEach { island ->
                listOf(island, island.replace("'", ""), island.substringBefore(' '))
                    .filter { it.length >= TELLING && it !in right }
                    .forEach { wrong.putIfAbsent(it, target) }
            }
        }
        return right.map { (form, spelled) -> Argument(form, spelled, right = true) } +
                wrong.map { (form, target) -> Argument(form, target, right = false) }
    }

    override fun answers(cue: String): Collection<String> = answers[cue].orEmpty()

    fun slotsFor(name: String, firstArg: String?): List<SlotKind>? {
        if (firstArg != null) {
            slots["$name $firstArg"]?.let { return it }
            // Not one of its subcommands, so it is somebody, or the beginning of either.
            if (direct[name]?.contains(firstArg) == false) return DIRECT
        }
        return slots[name]
    }

    /**
     * The broad class of a Skyblock item id, or null.
     *
     * What Hypixel says an item is settles it, down to its being none of these. A Golden Dragon is a pet, whatever
     * its id has in common with a rod. Only an item nothing is known about is judged by its id.
     */
    fun kindOf(id: String): String? {
        val folded = id.uppercase(Locale.ROOT)
        itemNames.firstOrNull { folded.contains(it.first) }?.let { return it.second }
        val category = data.items[folded]?.category.orEmpty()
        if (category.isNotEmpty()) return itemCategories[category]
        return itemKinds.firstOrNull { folded.contains(it.first) }?.second
    }

    /**
     * A slot kind by name, or null when the catalogue names one this build does not know.
     *
     * Dropping the entry rather than guessing is the safe direction: an unrecognised layout falls back to
     * [CommandParser]'s built-in default, which learns one argument and treats everything after it as text.
     * Guessing `enum` for an unknown word could put a message body in the model.
     */
    private fun slotKind(raw: String): SlotKind? = when (raw.trim().lowercase(Locale.ROOT)) {
        "enum" -> SlotKind.ENUM
        "player" -> SlotKind.PLAYER
        "text" -> SlotKind.TEXT
        else -> null
    }

    private companion object {
        /**
         * How much of a command's prior each of its known arguments inherits.
         *
         * A fraction, so that with nothing learned the bare `/party` still leads its own subcommands.
         */
        const val EXPANSION = 0.6

        /** The same for a place's second and further names. Enough to be found when typed, never to lead. */
        const val OTHER_NAME = 0.2

        /** What each step down a command's list of values costs. Only enough to settle a tie in the listed order. */
        const val IN_ORDER = 0.01

        /** In [CatalogCommand.open]: every value out of the command's list. */
        const val EVERYTHING = "*"

        /** Letters of a value before its list is looked through. One letter is in most of a few thousand items. */
        const val WORTH_LOOKING = 2

        /** Values out of a list to pass on. More than are ever on screen, so that habit can still reorder them. */
        const val MOST_LISTED = 40

        /** The shortest name of an island that says which one. "The" does not. */
        const val TELLING = 4

        /** `/party Notch`, and nothing after the name is known to be safe. */
        val DIRECT = listOf(SlotKind.PLAYER, SlotKind.TEXT)
    }
}

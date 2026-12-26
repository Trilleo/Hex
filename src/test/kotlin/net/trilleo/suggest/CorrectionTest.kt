package net.trilleo.suggest

import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.correct.*
import net.trilleo.suggest.model.*
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.function.Executable
import java.time.Duration

/**
 * Corrections in the chat box, against the shipped dictionary and catalogue.
 *
 * What stays untouched matters more here than what gets fixed: a typo that is missed costs the player nothing they had
 * before, and a good word called a mistake is the feature being wrong out loud.
 */
class CorrectionTest {
    private companion object {
        val words = Vocabulary.words()
        val file = Vocabulary.file()
        val catalogue = Catalogue(CommandCatalog.read()!!)
    }

    private val now = System.currentTimeMillis()
    private val handsOff = HandsOff(file.special + file.slang).apply { meet(listOf("Notch", "Steve", "Technoblade", "Refraction")) }
    private val corrector = Corrector(words, file.typos, handsOff)

    @BeforeEach
    fun setUp() {
        SuggestModel.adopt(ModelData())
        CommandParser.slotProvider = catalogue::slotsFor
    }

    @AfterEach
    fun tearDown() {
        SuggestModel.adopt(ModelData())
        CommandParser.slotProvider = { _, _ -> null }
    }

    private fun check(
        line: String, level: ChatFixes = ChatFixes.MISTAKES, cursor: Int? = null, lexicon: Lexicon = catalogue,
        server: String = Servers.HYPIXEL,
    ): Correction? =
        corrector.check(line, level, CommandCorrector(lexicon, Outline.Empty, handsOff, server, now, 0.9), 0.9, cursor)

    private fun fixed(line: String, level: ChatFixes = ChatFixes.MISTAKES): String = check(line, level)?.fixed ?: line

    private fun assertFixes(vararg pairs: Pair<String, String>, level: ChatFixes = ChatFixes.MISTAKES) =
        assertAll(pairs.map { (typed, meant) -> Executable { assertEquals(meant, fixed(typed, level), typed) } })

    private fun assertUntouched(vararg lines: String, level: ChatFixes = ChatFixes.MISTAKES) =
        assertAll(lines.map { line -> Executable { assertEquals(line, fixed(line, level)) } })

    // ---- commands --------------------------------------------------------------------------------------

    @Test
    fun `a mistyped command is put right`() = assertFixes(
        "/wrap hub" to "/warp hub",
        "/wrap dungeon_hub" to "/warp dungeon_hub",
        "/pary list" to "/party list",
        "/WRAP hub" to "/warp hub",
    )

    @Test
    fun `so is what follows it`() = assertFixes(
        "/warp crystal hollows" to "/warp crystals",
        "/warp dungoen_hub" to "/warp dungeon_hub",
        "/party invtie Notch" to "/party invite Notch",
    )

    @Test
    fun `a missing space is put back`() = assertFixes(
        "/warphub" to "/warp hub",
        "/pinvite Notch" to "/p invite Notch",
    )

    @Test
    fun `a slash that is missing or is something else`() {
        assertFixes(
            "warp hub" to "/warp hub",
            ".warp hub" to "/warp hub",
            "、warp hub" to "/warp hub",
            "／warp hub" to "/warp hub",
        )
        assertEquals(Mistake.SLASH, check("warp hub")!!.edits.single().mistake)
        assertUntouched("party in the hub", "warp me please", "party warp soon", "...", ". warp hub", "trade me later")
    }

    @Test
    fun `a command that exists is never changed`() = assertUntouched(
        "/warp hub", "/party list", "/p Notch", "/ah", "/bz", "/pc hello there", "/sbmenu", "/msg Notch hello",
    )

    @Test
    fun `commands of a server Hex knows nothing about are left alone`() {
        for (line in listOf("/wrap hub", "/spwan", "/homee set")) {
            assertNull(check(line, lexicon = Lexicon.Empty, server = "example.net"), line)
        }
    }

    // ---- names and made-up words -----------------------------------------------------------------------

    @Test
    fun `players' names are nobody's to correct, spelled right or not`() = assertUntouched(
        "/msg Noch", "/party Ntoch", "/party invite Setve", "/visit Tecnoblade", "/trade Refracton",
        "Stvee", "hi Stvee", "is Tecnoblade on", "gg Ntoch",
    )

    @Test
    fun `only the message of a whisper is read`() = assertFixes(
        "/msg Noch teh dungeon is full" to "/msg Noch the dungeon is full",
        "/pc im at teh hub" to "/pc im at the hub",
        "/gc becuase of lag" to "/gc because of lag",
    )

    @Test
    fun `skyblock's own words stay, and so do slips of them`() = assertUntouched(
        "selling hyperion", "selling hyperoin", "anyone got a necron handle", "need f7 carry", "lf healer cata 40",
        "/viewrecipe HYPERINO", "bazaar flipping is dead", "my reforge is withered",
    )

    @Test
    fun `a word read off an item is known from then on`() {
        val typed = "selling my zorblatter now"
        corrector.learn("Zorblatter of the Deep")
        assertEquals(typed, fixed(typed))
        assertEquals("selling my zorblater now", fixed("selling my zorblater now"), "a slip of it")
    }

    @Test
    fun `learning from the game never hides a real word`() {
        corrector.learn("Because The Dungeon")
        assertFixes("becuase i can" to "because i can", "the dungoen is full" to "the dungeon is full")
    }

    @Test
    fun `skyblock's names are known without having been seen`() {
        assertFixes("the manticore is close" to "the manicure is close")
        handsOff.know(corrector.unusual(sequenceOf("Manticore", "Because The Dungeon")))
        assertUntouched("the manticore is close", "two manticores are close")
        assertFixes("becuase i can" to "because i can")
        handsOff.know(emptySet())
        assertFixes("the manticore is close" to "the manicure is close")
    }

    @Test
    fun `the player's own words count`() {
        assertEquals("i definitely can", fixed("i definately can"))
        corrector.own = setOf("definately")
        assertUntouched("i definately can")
    }

    // ---- messages --------------------------------------------------------------------------------------

    @Test
    fun `misspelled words are put right with their capitals`() = assertFixes(
        "teh boss is almost dead" to "the boss is almost dead",
        "Becuase i was afk" to "Because i was afk",
        "TEH boss" to "THE boss",
        "i beleive you, definately" to "i believe you, definitely",
        "waiting for my freind to join" to "waiting for my friend to join",
    )

    @Test
    fun `the wrong word for the place it is in`() {
        assertFixes(
            "i should of known" to "i should have known",
            "your welcome" to "you're welcome",
            "its better then mine" to "its better than mine",
            "way faster then the boss" to "way faster than the boss",
            "cheaper then usual" to "cheaper than usual",
            "other then that its fine" to "other than that its fine",
            "a bit better then mine" to "a bit better than mine",
            "didnt went well" to "didnt go well",
            "thats a easy boss" to "thats an easy boss",
        )
        assertEquals(Mistake.GRAMMAR, check("i should of known")!!.edits.single().mistake)
    }

    @Test
    fun `casual typing is a style, not a mistake`() = assertUntouched(
        "im afk brb", "u rdy?", "dont do that lol", "gg wp", "ty m8", "nooooo", "lmaooo", "ez", "idk tbh", "hahahaha",
        "i cant rn", "WHAT IS THAT", "omg sooo good",
    )

    @Test
    fun `right words that look like wrong ones`() = assertUntouched(
        "is that your dungeon", "then we go to the hub", "might of the dragon", "they lost their way", "the changelog's wrong",
        "its too late", "2 more then the boss", "one more then me", "kill the other then this one", "it gets slower then the boss dies",
        "do more then this is done", "wait longer then the door opens", "whose turn is it", "of course", "he used to play", "more than i thought and then some",
    )

    @Test
    fun `another language is not a page of mistakes`() = assertUntouched(
        "hola como estas amigo", "ich habe keine zeit heute", "je suis pas la demain", "wo men yi qi wan ba", "你好 有人吗",
        "kto idzie na dungeon dzisiaj",
    )

    @Test
    fun `numbers, links and codes are not words`() = assertUntouched(
        "10m each", "1.5b coins", "https://example.com/teh", "@everyone", "x3", "f7/m7", ":thier:",
    )

    @Test
    fun `each level does what it says`() {
        val line = "teh boss should of died, dont worry"
        assertEquals(line, fixed(line, ChatFixes.OFF))
        assertEquals("the boss should of died, dont worry", fixed(line, ChatFixes.SPELLING))
        assertEquals("the boss should have died, dont worry", fixed(line, ChatFixes.MISTAKES))
        assertEquals("the boss should have died, don't worry", fixed(line, ChatFixes.EVERYTHING))
        assertEquals("/warp hub", fixed("/wrap hub", ChatFixes.OFF), "commands have a switch of their own")
    }

    @Test
    fun `messages are still read when commands are not`() {
        fun fixed(line: String) = corrector.check(line, ChatFixes.MISTAKES, null, 0.9, null)?.fixed ?: line
        assertEquals("/wrap hub", fixed("/wrap hub"))
        assertEquals("warp hub", fixed("warp hub"))
        assertEquals("/pc the boss", fixed("/pc teh boss"))
    }

    // ---- while typing ----------------------------------------------------------------------------------

    @Test
    fun `the word under the cursor is still being written`() {
        assertNull(check("i saw teh", cursor = 9))
        assertNotNull(check("i saw teh ", cursor = 10))
        assertNotNull(check("i saw teh", cursor = null))
        assertNull(check("i saw teh boss", cursor = 8), "gone back into it")
        assertNull(check("/wrap", cursor = 5))
    }

    @Test
    fun `a rule about the next word waits for it`() {
        fun typing(line: String) = check(line, cursor = line.length)?.fixed
        assertNull(typing("their is"), "their island")
        assertEquals("there is ", typing("their is "))
        assertNull(typing("come hear "), "come hear this")
        assertEquals("come here!", typing("come hear!"))
        assertEquals("come here", check("come hear")?.fixed)
        assertNull(typing("a us"), "a user")
    }

    @Test
    fun `the cursor stays with the word it was in`() {
        val fix = check("teh boss becuase lag")!!
        assertEquals("the boss because lag", fix.fixed)
        assertEquals(fix.fixed.length, fix.moved(fix.line.length))
        assertEquals(4, fix.moved(4))
        assertEquals(0, fix.moved(0))
        val slash = check("warp hub")!!
        assertEquals(9, slash.moved(8))
        val longer = check("i should of known")!!
        assertEquals("i should have ".length, longer.moved("i should of ".length))
        for (position in 0..longer.line.length) assertTrue(longer.moved(position) in 0..longer.fixed.length)
    }

    @Test
    fun `a correction that was turned down does not come back`() {
        corrector.decline(check("/wrap hub")!!)
        assertUntouched("/wrap hub", "/wrap dungeon_hub")
        assertFixes("/pary list" to "/party list")
        corrector.decline(check("teh boss")!!)
        assertUntouched("Teh end")
    }

    @Test
    fun `a corrected line has nothing left to correct`() {
        for (line in listOf(
            "/wrap hub", "/warp crystal hollows", "/pinvite Notch", "warp hub", "teh boss should of died", "your welcome",
            "/pc becuase of teh lag", "i beleive you, definately",
        )) assertUntouched(fixed(line))
    }

    // ---- the shipped files -----------------------------------------------------------------------------

    @Test
    fun `every known typo leads to a word there is`() {
        val speller = Speller(words, file.typos, handsOff)
        // Real words all of them, and never the one that was meant: a wether is a sheep, and a preform a lump of plastic.
        val overruled = setOf("calender", "incase", "payed", "preform", "surprize", "wether")
        assertEquals(overruled, file.typos.keys.filterTo(HashSet()) { words.level(it) != null })
        file.typos.forEach { (typo, meant) ->
            assertEquals(typo, typo.lowercase())
            meant.split(' ').forEach { assertTrue(speller.knows(it), "$typo leads to $it, which is not one") }
        }
    }

    @Test
    fun `no word is listed twice, and none is both a typo and a word to keep`() {
        val kept = file.special + file.slang
        assertEquals(emptySet<String>(), kept.groupBy { it.lowercase() }.filter { it.value.size > 1 }.keys)
        assertEquals(emptySet<String>(), file.typos.keys intersect kept.map { it.lowercase() }.toSet())
    }

    @Test
    fun `the catalogue has nothing to say about itself`() {
        val flagged = CommandCatalog.read()!!.commands
            .flatMap { command -> (listOf(command.name) + command.aliases).map { "/$it" } + command.values.map { "/${command.name} $it" } }
            .filter { check(it) != null }
        assertEquals(emptyList<String>(), flagged)
    }

    /** Runs on every letter typed, so it has to be nothing next to a frame. The bound is loose for slow build machines. */
    @Test
    fun `a full line is checked in no time`() {
        val line = "teh boss is almsot dead becuase we definately had teh best healer in teh hole party today ".repeat(3).trim().take(256)
        repeat(20) { check(line) }
        assertTimeout(Duration.ofSeconds(2)) { repeat(50) { check(line) } }
    }
}

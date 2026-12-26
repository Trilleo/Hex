package net.trilleo.suggest

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.input.KeyEvent
import net.trilleo.config.KeyCombo
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import net.trilleo.suggest.context.CommandTree
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.Surroundings
import net.trilleo.suggest.correct.*
import net.trilleo.suggest.model.CommandCatalog
import net.trilleo.suggest.model.Lexicon
import net.trilleo.suggest.ui.FixOverlay
import org.slf4j.LoggerFactory

/**
 * Offers corrections in the chat box: when to look, what to show, and what the key does.
 *
 * What is wrong with a line is decided by [Corrector]. [SuggestSession] calls in here from the chat screen's own
 * hooks, and like it this catches everything and switches itself off after the first failure, on its own: the list of
 * suggestions carries on without corrections.
 *
 * **Nothing is changed unasked, and nothing is sent.** A line goes out exactly as it stands in the box, underlined or
 * not. The key puts a correction in, and the same key takes it straight out again.
 */
object FixSession {
    private val LOGGER = LoggerFactory.getLogger("hex/suggest")

    /** Null until the dictionary has been read, which the first chat screen that needs it sets off. */
    @Volatile
    private var corrector: Corrector? = null
    private var loading = false

    private var box: EditBox? = null
    private var context: ContextSnapshot = ContextSnapshot.EMPTY

    /** What is on offer for the line in the box. */
    private var offer: Correction? = null

    /** What the key has just put in, for as long as the line has not been touched since. */
    private var undo: Correction? = null

    /** When the line last changed, and whether that is long enough ago for its last word to count as finished. */
    private var typedAt = 0L
    private var settled = false

    /** What the line was last checked with, to check again once the dictionary arrives. */
    private var checkedWith: Corrector? = null

    /** True while a correction is being written to the box, so that the edit is not taken for typing. */
    private var writing = false

    /** Whether the key that was last acted on is still down. Holding it would fix and undo several times a second. */
    private var held = false

    /** Whether the letter the key types is still on its way and has to be stopped. */
    private var swallowing = false

    private var panicked = false

    // ---- lifecycle -------------------------------------------------------------------------------------

    fun open(box: EditBox, context: ContextSnapshot) = guarded {
        this.box = box
        this.context = context
        undo = null
        held = false
        swallowing = false
        typedAt = 0L
        settled = true
        if (!wanted()) return@guarded clear()
        load()
        corrector?.let(::lookAround)
        check()
    }

    fun close() {
        box = null
        undo = null
        held = false
        swallowing = false
        clear()
    }

    /** The line changed. [finished] when it came out of history, whole, rather than from the keyboard. */
    fun edited(finished: Boolean) = guarded {
        if (writing) return@guarded
        undo = null
        typedAt = System.currentTimeMillis()
        settled = finished
        check()
    }

    /** The player sent [line]. If they could see a correction for it, they did not want it. */
    fun sent(line: String) = guarded {
        val seen = offer ?: return@guarded
        // Other mods send commands of their own, and may well do it while the player is still typing.
        if (!same(seen.line, line)) return@guarded
        corrector?.decline(seen)
        clear()
    }

    /**
     * A line of chat arrived. What the server announces is mostly items and players, `RARE DROP! Necron's Handle`, and
     * those are written with a capital. Everything else in the line is left out, in case it was a player after all.
     */
    fun heard(line: String) = guarded {
        if (Surroundings.spoke(line)) return@guarded
        corrector?.learn(CAPITALISED.findAll(line).joinToString(" ") { it.value })
    }

    // ---- input -----------------------------------------------------------------------------------------

    /** Returns true when the key was the one for corrections and there was something for it to do. */
    fun keyPressed(event: KeyEvent): Boolean = guarded(false) {
        swallowing = false
        if (!matches(event, SuggestConfig.fixKey)) return@guarded false
        if (!held && !act()) return@guarded false
        held = true
        swallowing = true
        true
    }

    /** Whether [box] should ignore a letter, because the key that typed it has already been put to use. */
    fun swallows(box: EditBox): Boolean = !panicked && swallowing && box === this.box

    fun clicked(x: Double, y: Double): Boolean = guarded(false) { showing() && FixOverlay.contains(x, y) && act() }

    private fun matches(event: KeyEvent, combo: KeyCombo): Boolean =
        combo.scancode != InputConstants.UNKNOWN.value && event.key() == combo.scancode &&
                event.hasControlDown() == combo.ctrl && event.hasShiftDown() == combo.shift && event.hasAltDown() == combo.alt

    /** Puts the correction in, or takes the last one out. */
    private fun act(): Boolean {
        val box = box ?: return false
        offer?.takeIf { it.line == box.value }?.let { fix ->
            write(box, fix.fixed, fix.moved(box.cursorPosition))
            undo = fix
            // Whoever reaches for the key has stopped typing, so the last word gets looked at now if it had not been.
            settled = true
            check()
            if (offer == null) FixOverlay.offerUndo(SuggestConfig.fixKey)
            return true
        }
        undo?.takeIf { it.fixed == box.value }?.let { fix ->
            write(box, fix.line, fix.line.length)
            corrector?.decline(fix)
            undo = null
            settled = true
            check()
            return true
        }
        return false
    }

    private fun write(box: EditBox, line: String, cursor: Int) {
        writing = true
        try {
            box.value = line
            box.moveCursorTo(cursor, false)
        } finally {
            writing = false
        }
    }

    // ---- drawing ---------------------------------------------------------------------------------------

    /** Whether anything is on screen above the box. */
    fun showing(): Boolean = !panicked && (offer != null || undo != null)

    /** Draws the correction [above] that many pixels of whatever else stands on top of the box. */
    fun draw(extractor: GuiGraphicsExtractor, above: Int) = guarded {
        val box = box ?: return@guarded
        if (held && !InputConstants.isKeyDown(SuggestConfig.fixKey.scancode)) held = false
        if (!held) swallowing = false

        val paused = !settled && System.currentTimeMillis() - typedAt >= PAUSE_MS
        if (paused || corrector !== checkedWith) {
            settled = settled || paused
            check()
        }
        if (showing()) FixOverlay.draw(extractor, box, offer, above)
    }

    // ---- looking for mistakes --------------------------------------------------------------------------

    private fun wanted(): Boolean =
        SuggestConfig.active && (SuggestConfig.fixCommands || SuggestConfig.fixChat != ChatFixes.OFF)

    private fun check() {
        val box = box ?: return
        val corrector = corrector
        checkedWith = corrector
        if (corrector == null || !wanted()) return clear()

        corrector.own = SuggestConfig.ownWords
        val sure = SuggestConfig.settings.fixCertainty
        val commands = if (SuggestConfig.fixCommands) commands(corrector, sure) else null
        val cursor = if (settled) null else box.cursorPosition
        val found = corrector.check(box.value, SuggestConfig.fixChat, commands, sure, cursor)
        // The server cuts a longer line short, and losing its end is worse than a typo.
        if (found == null || found.fixed.length > LONGEST_LINE) return clear()
        offer = found
        FixOverlay.offer(found, SuggestConfig.fixKey, box.innerWidth)
    }

    private fun commands(corrector: Corrector, sure: Double): CommandCorrector {
        val lexicon = CommandCatalog.lexicon.takeIf { it.appliesTo(context) } ?: Lexicon.Empty
        return CommandCorrector(
            lexicon, CommandTree, corrector.handsOff, context[ContextSnapshot.SERVER], System.currentTimeMillis(), sure,
        )
    }

    private fun clear() {
        offer = null
        FixOverlay.clear()
    }

    /** Takes in the names and words that are around, once per chat screen: nothing changes hands while one is open. */
    private fun lookAround(corrector: Corrector) {
        val client = Minecraft.getInstance()
        corrector.handsOff.meet(Surroundings.people(client))
        Surroundings.writing(client).forEach(corrector::learn)
    }

    private fun load() {
        if (corrector != null || loading) return
        loading = true
        Thread({
            try {
                val file = Vocabulary.file()
                val loaded = Corrector(Vocabulary.words(), file.typos, HandsOff(file.special + file.slang))
                val takeNames = { data: SkyblockData ->
                    val names = loaded.unusual(data.names());
                    { loaded.handsOff.know(names) }
                }
                SkyblockRepo.onChange(takeNames)
                val known = takeNames(SkyblockRepo.data)
                Minecraft.getInstance().execute {
                    guarded {
                        known()
                        lookAround(loaded)
                        corrector = loaded
                    }
                }
            } catch (e: Exception) {
                LOGGER.error("Could not read the dictionary; chat corrections are off", e)
            }
        }, "Hex dictionary").apply { isDaemon = true }.start()
    }

    /** Compared the way the game sends it, with runs of spaces made one. */
    private fun same(a: String, b: String): Boolean {
        fun plain(line: String) = line.trim().removePrefix("/").split(' ').filter { it.isNotEmpty() }
        return plain(a) == plain(b)
    }

    // ---- the panic guard -------------------------------------------------------------------------------

    private inline fun <T> guarded(otherwise: T, block: () -> T): T {
        if (panicked) return otherwise
        return try {
            block()
        } catch (e: Exception) {
            panicked = true
            offer = null
            undo = null
            writing = false
            swallowing = false
            LOGGER.error("Corrections hit an error and are off for this session; chat is unaffected", e)
            otherwise
        }
    }

    private inline fun guarded(block: () -> Unit) = guarded(Unit, block)

    private val CAPITALISED = Regex("\\b[A-Z][A-Za-z']+")

    /** How long after the last letter a word counts as finished. Long enough not to flicker while typing. */
    private const val PAUSE_MS = 400L

    /** Vanilla's own limit on a line of chat. */
    private const val LONGEST_LINE = 256
}

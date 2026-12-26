package net.trilleo.suggest

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.suggestion.Suggestions
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.CommandSuggestions
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.trilleo.mixin.CommandSuggestionsAccessor
import net.trilleo.suggest.SuggestSession.panicked
import net.trilleo.suggest.SuggestSession.refresh
import net.trilleo.suggest.SuggestSession.restoreVanilla
import net.trilleo.suggest.SuggestSession.suppressVanilla
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.ContextSources
import net.trilleo.suggest.context.OnlinePlayers
import net.trilleo.suggest.input.ArrowAction
import net.trilleo.suggest.input.HistoryWalk
import net.trilleo.suggest.input.ListKeys
import net.trilleo.suggest.model.Candidate
import net.trilleo.suggest.model.ModelStore
import net.trilleo.suggest.model.People
import net.trilleo.suggest.model.Ranker
import net.trilleo.suggest.model.SlotKind
import net.trilleo.suggest.outcome.Lesson
import net.trilleo.suggest.ui.GhostText
import net.trilleo.suggest.ui.OverlayRow
import net.trilleo.suggest.ui.SuggestOverlay
import org.slf4j.LoggerFactory
import java.util.concurrent.CompletableFuture

/**
 * Everything the chat screen does, in one place.
 *
 * `ChatScreenMixin` is a set of one-line delegations to this object and holds no logic of its own, so the
 * whole feature's interaction with vanilla is auditable by reading one file rather than by reading injections.
 *
 * **The panic guard is the most important thing here.** These methods run inside `ChatScreen.keyPressed`,
 * `onEdited` and `extractRenderState` — the paths for typing in chat and drawing it. An exception escaping
 * any of them does not degrade suggestions, it breaks chat. So every entry point catches, and the first one
 * that fires sets [panicked] for the rest of the session: the feature switches itself off, logs once, and the
 * chat screen carries on as vanilla. This is the same call [net.trilleo.reminder.ChatMatcher] makes about a
 * bad pattern — diagnose once, disable, never retry — and for the same reason. `Exception` and not
 * `Throwable`, also for the same reason: continuing after an `Error` means continuing on a damaged stack.
 *
 * **What put the text there decides whether there is a list.** The edit box reports every change the same way, whether
 * the player typed it, accepted it or pulled it out of history, and answering all three with a list is what used to
 * make history unreachable: the first ↑ filled the box, the list opened on it, and the second ↑ went to the list. So
 * the box is always in one of three [Mode]s, and only [Mode.LIVE] shows anything.
 *
 * **Handing the box back and forth.** While Hex has something to offer it calls
 * [CommandSuggestions.setAllowSuggestions]`(false)`, which both blanks vanilla's list and makes vanilla's own
 * async callback decline to re-show it when the server replies. When Hex has nothing, the flag goes back and
 * `updateCommandInfo()` re-asks — once, on the transition, never per keystroke, since vanilla already asks on
 * every edit of its own accord. The `suppressing` flag exists purely so that handing back happens once.
 *
 * **Suppression has to be re-asserted, restoring does not.** `ChatScreen.onEdited` sets the flag back to true
 * and re-asks on *every* keystroke, before this class is given the edit, and a completion that resolves
 * without asking the server — a command name, which is most of what gets typed — resolves inside that call,
 * so vanilla has rebuilt its popup by the time Hex is asked to refresh. Suppressing only on the transition
 * therefore suppresses the first keystroke and leaves both popups drawn over each other for every keystroke
 * after it. Vanilla's `showSuggestions` does not consult the flag either, so a Tab that reaches vanilla
 * rebuilds the list whatever Hex has said. Hence [suppressVanilla] runs on every refresh — it is two field
 * writes — while [restoreVanilla], which costs a suggestion request, keeps its guard.
 */
object SuggestSession {
    private val LOGGER = LoggerFactory.getLogger("hex/suggest")

    private enum class Mode {
        /** The player is writing this line. Suggestions follow it. */
        LIVE,

        /** The line came out of history. Nothing is suggested until it is edited, or until Tab asks. */
        BROWSING,

        /** The player is done with the list for this line: dismissed it, or took a finished line from it. */
        QUIET,
    }

    private var input: EditBox? = null
    private var vanilla: CommandSuggestions? = null

    /** Taken when chat opens and again after anything that could have changed it; see [ContextSources]. */
    private var context: ContextSnapshot = ContextSnapshot.EMPTY

    /** Set when [context] is out of date, so that it is taken again only if it is needed again. */
    private var stale: Boolean = false

    private var mode: Mode = Mode.LIVE

    /** The mode to go back to when a trip through history ends where it began. */
    private var modeBeforeHistory: Mode = Mode.LIVE

    /** Hex's own walk through matching lines, while one is under way. Vanilla's keeps its own place. */
    private var walk: HistoryWalk? = null

    /** True while a history step is writing the box, by either walk, so the edit it causes is recognised as one. */
    private var steppingHistory: Boolean = false

    /** True while an accepted suggestion is being written, for the same reason. */
    private var accepting: Boolean = false

    /** Everything on offer, best first, of which the list shows a few at a time. */
    private var ranked: List<Candidate> = emptyList()

    /** The part of [ranked] the player has seen, ready to draw. Grows as they scroll, so most of it costs nothing. */
    private var rows: List<OverlayRow> = emptyList()
    private var selected: Int = 0

    /** The topmost row on screen. */
    private var first: Int = 0

    /** Set while the player has asked, with Tab, for the names that could go into a message. See [askForNames]. */
    private var asking: Boolean = false
    private var typed: String = ""

    /**
     * Whether the player moved the highlight, as opposed to it resting on the leader.
     *
     * Decides whose the selection is when the list changes. One the player made is followed to wherever that line went;
     * one they did not make belongs to whatever is now on top.
     */
    private var pointed: Boolean = false

    /** Where the pointer was last frame, so that only moving it onto a row selects the row. */
    private var pointerX: Int = Int.MIN_VALUE
    private var pointerY: Int = Int.MIN_VALUE

    /**
     * Every list the player has been shown while writing the current line, oldest first.
     *
     * These are the training examples. *These* were the options and what was finally sent was the answer, and it is the
     * only honest evidence there is, because the player can only have passed over what they could see. The oldest list
     * that held the answer is the one used: that is where the ranker could have saved the most typing.
     */
    private val trail = ArrayDeque<List<Candidate>>()

    /** What was taken from a list, and the list it was taken from. */
    private var taken: Lesson? = null

    /**
     * The last server suggestion future folded into a ranking.
     *
     * Vanilla asks the server for completions asynchronously, so on the keystroke that triggers the request
     * the answer is not there yet. Comparing the future by identity each frame is how the ranking gets redone
     * exactly once when the reply lands, rather than being permanently one keystroke stale or being recomputed
     * every frame on the off chance.
     */
    private var lastServerFuture: CompletableFuture<Suggestions>? = null

    /** Whether vanilla's popup is currently switched off by us. */
    private var suppressing: Boolean = false

    /** Set by the first exception out of any entry point. Disables the feature for the rest of the session. */
    private var panicked: Boolean = false

    // ---- lifecycle -------------------------------------------------------------------------------------

    /** The chat screen opened, or was laid out again after the window changed size. */
    fun open(box: EditBox, suggestions: CommandSuggestions) = guarded {
        // Vanilla rebuilds the box on a resize and starts its history over with it, so a walk cannot survive one. What
        // was recalled is still not something the player typed.
        val recalled = input != null && mode == Mode.BROWSING && box.value == input?.value
        input = box
        vanilla = suggestions
        context = ContextSources.snapshot(Minecraft.getInstance())
        stale = false
        mode = if (recalled) Mode.BROWSING else Mode.LIVE
        modeBeforeHistory = Mode.LIVE
        walk = null
        asking = false
        selected = 0
        pointed = false
        pointerX = Int.MIN_VALUE
        suppressing = false
        trail.clear()
        taken = null
        lastServerFuture = null
        FixSession.open(box, context)
        refresh()
    }

    /** The chat screen closed. */
    fun close() {
        FixSession.close()
        try {
            input?.let { GhostText.clear(it) }
            // Deliberately *not* restoreVanilla(): that would re-ask the server for completions for a screen
            // that is going away, and the widget it would hand them to is about to be discarded. Dropping the
            // flag is enough — the next chat screen builds a fresh CommandSuggestions with its own.
            suppressing = false
            // The natural save point: the player has stopped typing and a hitch cannot be noticed.
            ModelStore.flush()
        } catch (e: Exception) {
            LOGGER.error("Command suggestions failed while closing the chat screen", e)
        } finally {
            input = null
            vanilla = null
            ranked = emptyList()
            rows = emptyList()
            trail.clear()
            taken = null
            walk = null
            mode = Mode.LIVE
            typed = ""
        }
    }

    /** Something the context is made of has changed while chat may be open. */
    fun invalidate() {
        stale = true
    }

    /** The text in the box changed. */
    fun onEdited() = guarded {
        when {
            // Whatever is browsing says what mode it leaves the box in.
            steppingHistory -> mode = Mode.BROWSING
            accepting -> Unit
            else -> {
                mode = Mode.LIVE
                walk = null
            }
        }
        asking = false
        selected = 0
        pointed = false
        FixSession.edited(finished = steppingHistory)
        refresh()
    }

    /** Vanilla is about to step through its history. Its write to the box is not the player's typing. */
    fun historyStep() = guarded {
        if (mode != Mode.BROWSING) modeBeforeHistory = mode
        steppingHistory = true
    }

    /** Vanilla has stepped. [atDraft] when that brought the player back to the line they were writing. */
    fun historyStepped(atDraft: Boolean) = guarded {
        steppingHistory = false
        if (atDraft && mode == Mode.BROWSING) endHistory()
    }

    /** Back at the line the player was writing, which gets back whatever it had. */
    private fun endHistory() {
        walk = null
        mode = modeBeforeHistory
        refresh()
    }

    // ---- input -----------------------------------------------------------------------------------------

    /** Returns true when Hex consumed the key and the chat screen should not act on it. */
    fun keyPressed(event: KeyEvent): Boolean = guarded(false) { handleKey(event) }

    private fun handleKey(event: KeyEvent): Boolean {
        val box = input ?: return false
        if (!SuggestConfig.active) return false
        if (FixSession.keyPressed(event)) return true

        return when (event.key()) {
            InputConstants.KEY_UP -> arrow(box, up = true)
            InputConstants.KEY_DOWN -> arrow(box, up = false)

            // Dismiss the list rather than the whole screen — the same thing Escape does to vanilla's own
            // popup, so the key means one consistent thing whichever list happens to be up.
            InputConstants.KEY_ESCAPE -> if (visible()) {
                quiet(); true
            } else false

            InputConstants.KEY_TAB -> tab(event.hasShiftDown())

            InputConstants.KEY_RIGHT -> {
                if (!arrowAccepts() || box.cursorPosition != box.value.length) return false
                if (visible()) {
                    accept(selected); true
                } else GhostText.showing() != null && acceptGhost()
            }

            else -> false
        }
    }

    private fun arrow(box: EditBox, up: Boolean): Boolean {
        // Vanilla's own list, up because Hex has nothing to say or because its list is switched off.
        if (vanilla?.isVisible == true) return false
        val action = ListKeys.arrow(
            up, listShowing = visible(), walking = mode == Mode.BROWSING, selected, SuggestConfig.historyArrows,
        )
        when (action) {
            ArrowAction.LIST_UP -> move(-1)
            ArrowAction.LIST_DOWN -> move(1)
            ArrowAction.HISTORY -> return browse(box, up)
        }
        return true
    }

    /**
     * Steps through the lines that begin with what is typed. Returns false for anything that is not Hex's to answer,
     * which leaves it to vanilla's history and to [historyStep].
     */
    private fun browse(box: EditBox, up: Boolean): Boolean {
        val current = walk
        if (current == null) {
            if (!up || mode == Mode.BROWSING || !SuggestConfig.historySearch) return false
            val sent = Minecraft.getInstance().gui.hud.chat.recentChat
            val started = HistoryWalk.from(box.value, sent) ?: return false
            modeBeforeHistory = mode
            walk = started
            recall(box, started.older())
            return true
        }
        recall(box, if (up) current.older() else current.newer())
        if (current.atDraft) endHistory()
        return true
    }

    private fun recall(box: EditBox, line: String) {
        if (box.value == line) return
        steppingHistory = true
        try {
            box.value = line
            box.moveCursorToEnd(false)
        } finally {
            steppingHistory = false
        }
    }

    private fun tab(backwards: Boolean): Boolean {
        // Asked for in as many words, so the list comes back for a line it had been keeping quiet about.
        if (mode != Mode.LIVE) {
            mode = Mode.LIVE
            walk = null
            refresh()
            return visible() || askForNames()
        }
        if (visible()) {
            // Consumed either way. Vanilla's own Tab handler rebuilds its suggestion list without consulting the flag
            // Hex switched off, so letting Tab through while Hex's popup is up puts a second list on screen underneath.
            when {
                backwards -> move(-1)
                tabAccepts() -> accept(selected)
                else -> move(1)
            }
            return true
        }
        // Reachable with the popup off as well, where a completion can be showing on its own.
        if (tabAccepts() && GhostText.showing() != null) return acceptGhost()
        return askForNames()
    }

    /**
     * Lists the players a message could mention, for Tab in the middle of `/pc` or `/msg Notch`.
     *
     * Vanilla does this for an ordinary message and only there, since to it a command's message is the server's to
     * complete. Only when asked: a list opening at every word of a message would be in the way of writing it.
     */
    private fun askForNames(): Boolean {
        val value = input?.value ?: return false
        if (!value.startsWith("/") || People.slotBeingTyped(value.substring(1)) != SlotKind.TEXT) return false
        asking = true
        refresh()
        asking = visible()
        return asking
    }

    /** Returns true when Hex consumed the click. */
    fun mouseClicked(event: MouseButtonEvent): Boolean = guarded(false) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return@guarded false
        if (FixSession.clicked(event.x(), event.y())) return@guarded true
        val row = rowAt(event.x(), event.y())
        if (row < 0) return@guarded false
        accept(row)
        true
    }

    /** Returns true when Hex consumed the scroll, which it does only over its own list. Anywhere else, chat scrolls. */
    fun mouseScrolled(x: Double, y: Double, delta: Double): Boolean = guarded(false) {
        if (delta == 0.0 || rowAt(x, y) < 0) return@guarded false
        move(if (delta > 0) -1 else 1)
        true
    }

    private fun rowAt(x: Double, y: Double): Int {
        val box = input ?: return -1
        return if (visible()) SuggestOverlay.rowAt(box, rows, first, height(), x, y) else -1
    }

    // ---- drawing ---------------------------------------------------------------------------------------

    /** Draws the popup, after vanilla has drawn everything else. */
    fun draw(extractor: GuiGraphicsExtractor, mouseX: Int, mouseY: Int) = guarded {
        adoptServerSuggestions()
        val box = input ?: return@guarded
        follow(mouseX, mouseY)
        if (visible()) SuggestOverlay.draw(extractor, box, rows, first, height(), selected, more = ranked.size > first + height())
        FixSession.draw(extractor, above = listHeight())
    }

    /** How many pixels over the box are taken by a list, Hex's or vanilla's. */
    private fun listHeight(): Int {
        if (visible()) return SuggestOverlay.heightOf(height())
        val cs = vanilla?.takeIf { it.isVisible } ?: return 0
        val offered = pendingOf(cs)?.takeIf { it.isDone && !it.isCompletedExceptionally }?.join()?.list?.size ?: 0
        return SuggestOverlay.heightOf(offered.coerceAtMost(VANILLA_ROWS))
    }

    /**
     * Whether vanilla should leave out its usage hint, because Hex's list or a correction stands where it would go.
     *
     * The hint is a line or more above the box, so without this it shows around the edges of a narrower list.
     */
    fun covers(suggestions: CommandSuggestions): Boolean =
        !panicked && suggestions === vanilla && (visible() || FixSession.showing())

    /** Highlights the row under the pointer, but only when the pointer has moved, or a resting mouse would hold it. */
    private fun follow(mouseX: Int, mouseY: Int) {
        val first = pointerX == Int.MIN_VALUE
        val moved = mouseX != pointerX || mouseY != pointerY
        pointerX = mouseX
        pointerY = mouseY
        if (first || !moved) return
        val row = rowAt(mouseX.toDouble(), mouseY.toDouble())
        if (row >= 0 && row != selected) select(row)
    }

    // ---- the model behind the list ---------------------------------------------------------------------

    private fun visible(): Boolean = mode == Mode.LIVE && rows.isNotEmpty()

    /** How many rows are on screen at once. */
    private fun height(): Int = SuggestConfig.settings.rows.coerceAtMost(ranked.size)

    /**
     * Recomputes the candidate list for whatever is in the box.
     *
     * Also runs when the server's completions arrive and reorder the list. A highlight the player placed stays on its
     * line then, wherever that has moved to: taking it out from under them would be the one way this feature could
     * actively cost someone a keystroke.
     */
    private fun refresh() {
        val box = input ?: return
        val value = box.value
        if (!SuggestConfig.active || !value.startsWith("/")) return standAside()
        // Vanilla stays switched off here too. It would otherwise answer a recalled line with a list of its own, and
        // the arrows would be lost to that one instead.
        if (mode != Mode.LIVE) return hush()

        typed = value.substring(1)
        val listed = if (typed.isBlank()) SuggestConfig.nextCommand else SuggestConfig.popup
        val completed = SuggestConfig.ghostText && (typed.isNotBlank() || SuggestConfig.nextCommand)
        if (!listed && !completed) return standAside()

        if (stale) {
            context = ContextSources.snapshot(Minecraft.getInstance())
            stale = false
        }
        val held = if (pointed) ranked.getOrNull(selected)?.key else null
        val now = System.currentTimeMillis()
        val size = SuggestConfig.settings.rows
        ranked = Ranker.rank(typed, context, serverSuggestions(), DEPTH, now, window = size, asking = asking)
        if (ranked.isEmpty()) return standAside()

        selected = ranked.indexOfFirst { it.key == held }.coerceAtLeast(0)
        pointed = held != null && ranked[selected].key == held

        // A list whose only entry is the line already in the box offers nothing, and takes the arrow keys to do it.
        val finished = ranked.size == 1 && ranked[0].text.equals(typed.trim(), ignoreCase = true)
        if (listed) {
            rows = emptyList()
            if (!finished) reveal()
            suppressVanilla()
            // What is in a message is not a lesson about commands, and not something to hold on to.
            if (!finished && !asking) remember(ranked.take(size))
        } else {
            rows = emptyList()
            restoreVanilla()
        }

        when {
            // Vanilla writes its own completion into the box while its list is up, and only one of the two can be there.
            !completed || vanilla?.isVisible == true -> GhostText.release(box, vanilla?.isVisible == true)
            pointed -> GhostText.show(box, typed, ranked[selected])
            else -> GhostText.apply(box, typed, ranked, Ranker.confidence(ranked.take(size)))
        }
    }

    /** Moves the window so that the highlight is in it, and prepares whatever rows that brings into view. */
    private fun reveal() {
        val size = height()
        if (rows.isEmpty()) first = 0
        first = first.coerceIn((selected - size + 1).coerceAtLeast(0), selected)
        val seen = maxOf(rows.size, first + size)
        if (seen == rows.size) return
        val box = input ?: return
        rows = SuggestOverlay.rows(ranked.take(seen), typed, context, System.currentTimeMillis(), box.innerWidth)
    }

    private fun remember(shown: List<Candidate>) {
        trail += shown
        while (trail.size > TRAIL) trail.removeFirst()
    }

    /** Nothing to offer: the box is vanilla's. */
    private fun standAside() {
        ranked = emptyList()
        rows = emptyList()
        input?.let { GhostText.release(it, vanilla?.isVisible == true) }
        restoreVanilla()
    }

    /** Nothing to be shown by anyone. */
    private fun hush() {
        ranked = emptyList()
        rows = emptyList()
        input?.let { GhostText.clear(it) }
        suppressVanilla()
    }

    /**
     * Blanks vanilla's popup for as long as Hex has one of its own. Runs on every refresh rather than once on
     * the transition — see this object's documentation for what puts vanilla's list back.
     */
    private fun suppressVanilla() {
        vanilla?.setAllowSuggestions(false)
        suppressing = true
    }

    private fun restoreVanilla() {
        if (!suppressing) return
        suppressing = false
        val cs = vanilla ?: return
        cs.setAllowSuggestions(true)
        // Once, on the transition. Vanilla re-asks on every edit of its own accord, so calling this on each
        // keystroke would double the suggestion requests sent to the server for no benefit at all.
        cs.updateCommandInfo()
    }

    /**
     * Re-ranks once when the server's completions arrive.
     *
     * Called per frame but does nothing on almost all of them — the guard is a reference comparison against
     * the future already folded in.
     */
    private fun adoptServerSuggestions() {
        val cs = vanilla ?: return
        val future = pendingOf(cs) ?: return
        if (future === lastServerFuture || !future.isDone) return
        lastServerFuture = future
        if (mode == Mode.LIVE && input?.value?.startsWith("/") == true) refresh()
    }

    /**
     * Vanilla's own completions for the current line, spliced back into whole command lines.
     *
     * Brigadier hands back the *token* to insert plus the range it replaces, so a raw suggestion is `hub`,
     * not `warp hub`. Splicing it onto the text before that range is what turns it into a candidate this
     * ranker can score against everything else — and folding it in rather than discarding it is the whole
     * reason hiding vanilla's popup is not a regression: a command Hypixel added last week, that no player
     * has typed yet and no bundled catalogue knows about, still appears, just ordered by habit instead of
     * alphabetically.
     */
    private fun serverSuggestions(): List<String> {
        val cs = vanilla ?: return emptyList()
        val future = pendingOf(cs) ?: return emptyList()
        if (!future.isDone || future.isCompletedExceptionally) return emptyList()

        val suggestions = runCatching { future.join() }.getOrNull() ?: return emptyList()
        if (suggestions.isEmpty) return emptyList()

        val value = input?.value ?: return emptyList()
        val start = suggestions.range.start.coerceIn(0, value.length)
        val head = value.substring(0, start)

        return suggestions.list.asSequence()
            .filterNot { OnlinePlayers.isFiller(it.text) }
            .take(MAX_SERVER_SUGGESTIONS)
            .map { (head + it.text).removePrefix("/").trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }

    private fun pendingOf(cs: CommandSuggestions): CompletableFuture<Suggestions>? =
        (cs as CommandSuggestionsAccessor).`hex$pendingSuggestions`()

    // ---- acting on a suggestion ------------------------------------------------------------------------

    private fun move(delta: Int) {
        if (rows.isEmpty()) return
        // Wraps, so holding Down cycles rather than sticking at the bottom.
        select(((selected + delta) % ranked.size + ranked.size) % ranked.size)
    }

    private fun select(row: Int) {
        selected = row
        pointed = true
        reveal()
        // The inline completion follows the highlight. Leaving it on the leader while the highlight is three
        // rows down puts two different answers on screen at once, and makes the accept key take the one that
        // is not highlighted.
        input?.let { GhostText.show(it, typed, ranked.getOrNull(selected)) }
    }

    private fun quiet() {
        mode = Mode.QUIET
        hush()
    }

    /**
     * Puts candidate [index] into the box.
     *
     * A finished line closes the list, since the next key is Enter and there is nothing left to choose. One that needs
     * more, `/party invite`, gets its space and keeps the list open for what comes next.
     */
    private fun accept(index: Int): Boolean {
        val box = input ?: return false
        val candidate = ranked.getOrNull(index) ?: return false
        // Only what was on screen was passed over. With the list switched off, that is the completion alone.
        val lesson = if (asking) null else Lesson(ranked.take(maxOf(rows.size, index + 1)), candidate)
        val unfinished = Ranker.lexicon.open(candidate.key)

        GhostText.clear(box)
        mode = if (unfinished) Mode.LIVE else Mode.QUIET
        walk = null
        accepting = true
        try {
            box.value = "/" + candidate.text + if (unfinished) " " else ""
            box.moveCursorToEnd(false)
        } finally {
            accepting = false
        }
        taken = lesson
        return true
    }

    /** Takes the inline completion, which is always the highlighted line's. */
    private fun acceptGhost(): Boolean = accept(selected)

    /**
     * A command was sent. Returns what there is to learn about the ranking from it, if anything.
     *
     * Taking a suggestion is the obvious lesson. The other is as good: a player who reads the list, ignores it and types
     * the command out in full has still said which of those options was right. Only when the line was actually *in* a
     * list, though, or there is nothing it was chosen over.
     *
     * The caller holds on to the lesson until the server has had its say. A suggestion that turned out to be wrong is
     * not one to have more of.
     */
    fun takeLesson(key: String): Lesson? = guarded(null) {
        stale = true
        val accepted = taken?.takeIf { key == it.chosen.key || key.startsWith(it.chosen.key + " ") }
        val lesson = accepted ?: trail.firstNotNullOfOrNull { shown ->
            shown.firstOrNull { it.key == key }?.let { Lesson(shown, it) }
        }
        taken = null
        trail.clear()
        lesson
    }

    private fun tabAccepts(): Boolean =
        SuggestConfig.settings.acceptKey == AcceptKey.TAB || SuggestConfig.settings.acceptKey == AcceptKey.BOTH

    private fun arrowAccepts(): Boolean =
        SuggestConfig.settings.acceptKey == AcceptKey.ARROW || SuggestConfig.settings.acceptKey == AcceptKey.BOTH

    // ---- the panic guard -------------------------------------------------------------------------------

    private inline fun <T> guarded(otherwise: T, block: () -> T): T {
        if (panicked) return otherwise
        return try {
            block()
        } catch (e: Exception) {
            panic(e)
            otherwise
        }
    }

    private inline fun guarded(block: () -> Unit) = guarded(Unit, block)

    private fun panic(e: Exception) {
        panicked = true
        ranked = emptyList()
        rows = emptyList()
        trail.clear()
        taken = null
        steppingHistory = false
        accepting = false
        runCatching {
            input?.let { GhostText.clear(it) }
            restoreVanilla()
        }
        LOGGER.error("Command suggestions hit an error and are off for this session; chat is unaffected", e)
    }

    /** Bounds a pathological server reply, which would otherwise dominate the shortlist. */
    private const val MAX_SERVER_SUGGESTIONS = 100

    /** How many rows vanilla's own list shows in the chat screen. */
    private const val VANILLA_ROWS = 10

    /** How far down the list can be scrolled: a full lobby's worth of names. */
    private const val DEPTH = 100

    /** More lists than anyone reads while writing one command. */
    private const val TRAIL = 32
}

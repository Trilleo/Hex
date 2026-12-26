package net.trilleo.suggest

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.*
import net.minecraft.network.chat.contents.TranslatableContents
import net.trilleo.chat.ChatChannels
import net.trilleo.skyblock.Sidebar
import net.trilleo.suggest.context.*
import net.trilleo.suggest.model.*
import net.trilleo.suggest.outcome.*
import net.trilleo.util.TextClean
import java.util.*
import kotlin.math.ln

/**
 * Follows each command from the moment it is sent to the moment it is known to have been right or wrong, and tells the
 * model which.
 *
 * The decisions are made elsewhere, by [Refusals] about what a reply means and by [CommandLedger] about whose it is.
 * What is here is everything that needs the running game to answer: which server this is, whether a mod handles the
 * command itself, and whether being off Skyblock is explanation enough.
 */
object SuggestRecorder : CommandLedger.Sink {

    private val ledger = CommandLedger(this)

    /** The last command that was wrong, kept for a moment to see what the player runs instead. */
    private class Mistake(val parsed: ParsedCommand, val line: String, val kind: RefusalKind, val server: String, val at: Long)

    private var mistake: Mistake? = null

    /** A "did you mean" waiting for the end of the tick, so that it lands under the error it is about. */
    private var proposal: Component? = null

    // ---- what the game reports -------------------------------------------------------------------------

    /**
     * A command is on its way out.
     *
     * The order here is load-bearing. The context snapshot is taken *before* [SessionMemory.note], so `prev1` names the
     * command before this one rather than this one — get that backwards and every transition the model learns is a
     * self-loop. And the session history is updated even when learning is paused, because pausing means "stop writing
     * to the file", not "stop knowing what I just did".
     */
    fun sent(command: String) {
        if (!SuggestConfig.active) return
        val parsed = CommandParser.parse(command, SuggestConfig.blocklist, SuggestConfig.learnPlayerNames) ?: return
        if (parsed.name in CommandCatalog.automatic) return

        val now = System.currentTimeMillis()
        val context = ContextSources.snapshot(Minecraft.getInstance())
        val lesson = SuggestSession.takeLesson(parsed.key)
        SessionMemory.note(parsed.key, now)
        ChatOffers.taken(parsed.key)

        val pending = PendingCommand(parsed, context, lesson, trust(parsed, context), now)
        when (CommandTree.verdict(parsed.raw)) {
            CommandTree.Verdict.HANDLED -> accepted(pending, proven = true)
            CommandTree.Verdict.MISTYPED -> refused(pending, Refusal(RefusalKind.BAD_ARGUMENT))
            CommandTree.Verdict.SENT -> ledger.submit(pending)
        }
    }

    /** A chat line arrived. It may be the answer to something, or a question in its own right. */
    fun heard(message: Component) {
        if (!SuggestConfig.active) return
        val now = System.currentTimeMillis()
        val line = TextClean.strip(message.string)
        ChatCues.offer(line)
        FixSession.heard(line)
        if (ChatChannels.of(line) == null) offersIn(message) { ChatOffers.accept(it, now) }
        SuggestSession.invalidate()

        if (ledger.idle) return
        // Line by line, because cleaning drops the line breaks and Hypixel frames its errors with rules above and below.
        val text = message.string.split('\n').joinToString("\n") { TextClean.strip(it) }
        val refusal = Refusals.read(text, startsRed(message), translationOf(message))
        if (refusal != null) ledger.onRefusal(refusal, now)
        else if (Refusals.confirms(text)) ledger.onConfirmed(now)
    }

    fun joined(client: Minecraft) {
        val now = System.currentTimeMillis()
        if (SessionMemory.join(ContextSources.host(client), now)) {
            ledger.onWorldChange()
        } else {
            ledger.settleAll()
            ChatCues.reset()
            ChatOffers.reset()
            mistake = null
        }
        SuggestSession.invalidate()
    }

    /** The end of a session: whatever has not been refused by now is not going to be. */
    fun settle() = ledger.settleAll()

    fun tick(client: Minecraft) {
        val now = System.currentTimeMillis()
        if (client.level != null) SessionMemory.tick(now)
        ledger.tick(now)
        proposal?.let {
            proposal = null
            client.gui.hud.chat.addClientSystemMessage(it)
        }
    }

    // ---- what became of it -----------------------------------------------------------------------------

    override fun accepted(command: PendingCommand, proven: Boolean) {
        if (!SuggestConfig.learning) return
        SuggestModel.record(command.parsed, command.context, command.sentAt)
        command.lesson?.let { Weights.train(it.shown, it.chosen) }
        learnFromMistake(command)
        if (!proven) doubt(command)
        ModelStore.markDirty()
    }

    override fun dropped(command: PendingCommand) {
        // It did not happen, so nothing follows on from it.
        SessionMemory.retract(command.parsed.key)
        SuggestSession.invalidate()
    }

    override fun refused(command: PendingCommand, refusal: Refusal) {
        dropped(command)
        val parsed = command.parsed
        val local = CommandTree.isClient(parsed.name)
        val kind = kindOf(command, refusal, local) ?: return

        val now = System.currentTimeMillis()
        val server = if (local) SuggestModel.EVERYWHERE else command.context[ContextSnapshot.SERVER]
        val unknown = kind == RefusalKind.UNKNOWN_COMMAND
        val line = if (unknown) parsed.name else parsed.key
        val lexicon = lexiconFor(command.context)

        val whole = Typos.correction(parsed.key, lexicon, server, now)
        val name = if (!unknown) null else
            whole?.substringBefore(' ') ?: Typos.command(parsed.name, lexicon, CommandTree.names(), server, now)

        if (SuggestConfig.learning) {
            SuggestModel.refuse(line, server, kind, now, if (unknown) name else whole)
            ModelStore.markDirty()
        }
        mistake = Mistake(parsed, line, kind, server, now)

        if (!SuggestConfig.didYouMean || kind == RefusalKind.LOCKED) return
        // Nobody by that name leaves nothing to propose, except where the name was really a subcommand: `/party lsit`.
        if (kind == RefusalKind.NO_PLAYER && (whole == null || !lexicon.knows(whole))) return
        if (whole != null && !parsed.truncated) propose(spelled(whole), spelled(whole))
        else if (name != null) {
            // The whole line goes back into the box, but only the part that is not message text is printed: chat is
            // written to the log.
            val shown = name + parsed.text.substring(parsed.name.length) + if (parsed.truncated) " …" else ""
            propose(shown, name + parsed.raw.removePrefix("/").substring(parsed.name.length))
        }
    }

    /**
     * What a refusal really says about the line, or null when it says nothing.
     *
     * Three things can make a perfectly good line look wrong. Hypixel's lobbies do not have Skyblock's commands. A
     * command that stops short is reported as unknown even though it exists. And when part of the line was not learned,
     * the part that was wrong may be exactly the part that is missing.
     */
    private fun kindOf(command: PendingCommand, refusal: Refusal, local: Boolean): RefusalKind? {
        val parsed = command.parsed
        if (refusal.kind == RefusalKind.UNKNOWN_COMMAND) {
            if (parsed.name in lexiconFor(command.context).commands && !Sidebar.onSkyblock) return null
            if (!local && !CommandTree.knows(parsed.name)) return RefusalKind.UNKNOWN_COMMAND
            return if (parsed.truncated) null else RefusalKind.BAD_ARGUMENT
        }
        if (parsed.truncated) return null
        if (refusal.kind == RefusalKind.NO_PLAYER && isFamiliar(parsed)) return null
        return refusal.kind
    }

    /** Someone the player deals with is a real person who happens to be offline. */
    private fun isFamiliar(parsed: ParsedCommand): Boolean {
        val name = People.nameIn(parsed.key)?.lowercase(Locale.ROOT) ?: return false
        val known = People.all(System.currentTimeMillis())[name] ?: return false
        return known.weight >= ln(1.0 + FAMILIAR)
    }

    /**
     * Holds back a line nobody refused but that looks like a slip of one the player already uses.
     *
     * Only the first time. Using it again is the player saying that they meant it.
     */
    private fun doubt(command: PendingCommand) {
        val key = command.parsed.key
        val stat = SuggestModel.stat(key) ?: return
        if (stat.uses != 1 || stat.pinned) return
        if (' ' !in key && CommandTree.knows(key)) return
        val now = System.currentTimeMillis()
        val meant = Typos.slipOf(key, stat.uses, lexiconFor(command.context), SuggestModel.data, now) ?: return
        SuggestModel.refuse(key, command.context[ContextSnapshot.SERVER], RefusalKind.SUSPECT, now, meant)
    }

    /**
     * Takes the command that worked right after one that did not as what the player had meant.
     *
     * Better than any guess from spelling: nothing about the letters says that `/warp dwarven` should have been
     * `/warp mines`.
     */
    private fun learnFromMistake(command: PendingCommand) {
        val wrong = mistake ?: return
        val right = command.parsed
        mistake = null
        if (command.sentAt - wrong.at !in 0..AFTERTHOUGHT_MS || right.truncated && !wrong.parsed.truncated) return

        if (wrong.kind == RefusalKind.UNKNOWN_COMMAND) {
            val near = Near.distance(wrong.line, right.name, Near.budget(right.name.length)) != null
            val rest = wrong.parsed.key.substringAfter(' ', "")
            if (near || rest.isNotEmpty() && rest == right.key.substringAfter(' ', "")) {
                SuggestModel.noteFix(wrong.line, wrong.server, right.name)
            }
        } else if (right.name == wrong.parsed.name && right.key != wrong.line) {
            SuggestModel.noteFix(wrong.line, wrong.server, right.key)
        }
    }

    // ---- helpers ---------------------------------------------------------------------------------------

    private fun lexiconFor(context: ContextSnapshot): Lexicon =
        CommandCatalog.lexicon.takeIf { it.appliesTo(context) } ?: Lexicon.Empty

    /** How much there is to say that a line is real, for telling whose refusal one is. See [CommandLedger]. */
    private fun trust(parsed: ParsedCommand, context: ContextSnapshot): Int {
        var trust = (SuggestModel.stat(parsed.key)?.uses ?: 0).coerceAtMost(10)
        if (lexiconFor(context).knows(parsed.key)) trust += 5
        if (CommandTree.knows(parsed.name)) trust++
        return trust
    }

    private fun spelled(key: String): String =
        SuggestModel.stat(key)?.text ?: CommandCatalog.lexicon.lines[key] ?: key

    /** Clicking it writes the line into the chat box. Like everything here, it is the player who sends it. */
    private fun propose(shown: String, line: String) {
        val answer = Component.literal("/$shown").withStyle {
            it.withColor(ChatFormatting.AQUA)
                .withClickEvent(ClickEvent.SuggestCommand("/$line"))
                .withHoverEvent(HoverEvent.ShowText(Component.translatable("hex.suggest.did_you_mean.hover")))
        }
        proposal = Component.translatable("hex.suggest.did_you_mean", answer).withStyle(ChatFormatting.GRAY)
    }

    /** Every command hung on a message, wherever in it. */
    private fun offersIn(message: Component, take: (String) -> Unit) {
        when (val click = message.style.clickEvent) {
            is ClickEvent.RunCommand -> take(click.command)
            is ClickEvent.SuggestCommand -> take(click.command)
            else -> Unit
        }
        message.siblings.forEach { offersIn(it, take) }
    }

    /** Whether the first thing in the message worth reading is red, by style or by an old-fashioned colour code. */
    private fun startsRed(message: Component): Boolean {
        val found = message.visit({ style, text ->
            var red = style.color == TextColor.RED || style.color == TextColor.DARK_RED
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (c == '§' && i + 1 < text.length) {
                    // Bold and the like leave the colour alone. Everything else sets it, or resets it.
                    val code = text[i + 1].lowercaseChar()
                    if (code !in 'k'..'o') red = code == 'c' || code == '4'
                    i += 2
                    continue
                }
                if (c.isLetterOrDigit()) return@visit Optional.of(red)
                i++
            }
            Optional.empty()
        }, Style.EMPTY)
        return found.orElse(false)
    }

    /** The translation key of a message, or of what it wraps: a vanilla error arrives inside an empty red one. */
    private fun translationOf(message: Component): String? =
        (message.contents as? TranslatableContents)?.key
            ?: message.siblings.firstNotNullOfOrNull { (it.contents as? TranslatableContents)?.key }

    /** How long after a mistake the next command still counts as its correction. */
    private const val AFTERTHOUGHT_MS = 30_000L

    /** Uses, after decay, that make a player's name one that is known to be right. */
    private const val FAMILIAR = 2.0
}

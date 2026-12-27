package net.trilleo.suggest

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.config.gui.ConfirmActionScreen
import net.trilleo.feature.Feature
import net.trilleo.suggest.context.CommandTree
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.ContextSources
import net.trilleo.suggest.context.OnlinePlayers
import net.trilleo.suggest.context.SessionMemory
import net.trilleo.suggest.correct.ChatFixes
import net.trilleo.suggest.model.*
import net.trilleo.suggest.outcome.RefusalKind
import net.trilleo.suggest.ui.ContextText
import net.trilleo.suggest.ui.RefusalText
import net.trilleo.suggest.ui.gui.SuggestScreen
import org.slf4j.LoggerFactory
import java.util.*
import kotlin.math.abs

/**
 * Learns which commands the player runs, where and after what, and offers them back in the chat box.
 *
 * Like [net.trilleo.reminder.ReminderFeature], this leaves [enabled] at `true` and gates behaviour on
 * [SuggestConfig.active] instead: [net.trilleo.feature.Features.categories] hides a disabled feature's tab,
 * so wiring the master switch to [enabled] would make it impossible to switch back on from the menu.
 *
 * **This feature never sends anything.** It writes into the player's own chat box and stops there; every
 * command that leaves the client is one the player pressed Enter on. That line is what keeps it on the
 * display-and-convenience side of the Hypixel rules the README commits to, and it is not a detail that may be
 * relaxed later for convenience.
 */
object SuggestFeature : Feature {
    private val LOGGER = LoggerFactory.getLogger("hex/suggest")

    override val id: String = "suggest"

    override fun onInit() {
        SuggestConfig.load()
        // Before the model, because loading it installs the slot layouts that decide what may be recorded —
        // and a command sent in the seconds before it landed would otherwise be parsed by the built-in
        // fallback rather than by the real rules.
        CommandCatalog.load()
        ModelStore.load()

        CommandParser.literals = CommandTree::literals
        Ranker.available = CommandTree::knows
        People.online = {
            if (SuggestConfig.active) OnlinePlayers.others(Minecraft.getInstance()) else emptyList()
        }

        // Recording needs no mixin: fabric-message-api fires this for every command the player executes,
        // client commands included, with the leading slash already stripped.
        ClientSendMessageEvents.COMMAND.register { command ->
            guard("record") { SuggestRecorder.sent(command) }
            FixSession.sent(command)
        }
        ClientSendMessageEvents.CHAT.register(FixSession::sent)
    }

    override fun onClientTick(client: Minecraft) {
        // Outside the master switch, and cheap by construction: a few comparisons and one countdown.
        // Session history has to keep flowing even while suggestions are off, or switching the feature back
        // on mid-session would leave it predicting from a history with a hole in it.
        guard("tick") { SuggestRecorder.tick(client) }
        ModelStore.tick()
    }

    /** Also every change of island, which on Hypixel is a change of server. [SessionMemory] tells the two apart. */
    override fun onWorldJoin(client: Minecraft) = guard("join") { SuggestRecorder.joined(client) }

    override fun onWorldLeave(client: Minecraft) {
        guard("leave") { SuggestRecorder.settle() }
        // The session that just ended is the natural save point, and it is the one moment a hitch cannot be
        // noticed.
        ModelStore.flush()
    }

    /**
     * Always returns `true`. This feature observes chat and never swallows it — the hook is shared with every
     * other feature, so refusing to interfere is the only safe contract.
     */
    override fun onChatReceive(message: Component): Boolean {
        guard("chat") { SuggestRecorder.heard(message) }
        return true
    }

    /** What vanilla should complete player names with, given the ones it [found] by itself. */
    fun playerNames(found: Collection<String>): Collection<String> {
        if (!SuggestConfig.active) return found
        return runCatching { OnlinePlayers.names(Minecraft.getInstance()) }.getOrDefault(found)
    }

    override fun onShutdown() {
        guard("shutdown") { SuggestRecorder.settle() }
        ModelStore.shutdown()
    }

    /**
     * Runs [block], swallowing anything it throws.
     *
     * Its callers sit on hooks shared with the rest of the mod — `ClientSendMessageEvents.COMMAND` and the
     * chat receive event — where a throw would break sending commands or receiving chat for *every* feature,
     * not just this one. The same reasoning [net.trilleo.reminder.ChatMatcher] documents at length: a
     * suggestion that fails to appear is a disappointment, and chat that stops working is a broken game.
     */
    private inline fun guard(what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            LOGGER.error("Command suggestions failed while handling {}", what, e)
        }
    }

    // ---- commands --------------------------------------------------------------------------------------

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("suggest")
                .executes { ctx ->
                    HELP.forEach { (usage, what) -> say(ctx.source, "help", usage, tr("help.$what")) }
                    1
                }
                .then(Commands.literal("stats").executes { ctx -> stats(ctx.source) })
                .then(withLine("why", "text", ::why))
                .then(withLine("forget", "command", ::forget))
                .then(Commands.literal("refused").executes { ctx -> refused(ctx.source) })
                .then(withLine("allow", "command", ::allow))
                .then(withLine("refuse", "command", ::refuse))
                .then(
                    Commands.literal("clear")
                        .executes { ctx ->
                            Commands.error(ctx.source, tr("clear.warning"))
                            0
                        }
                        .then(Commands.literal("confirm").executes { ctx -> clear(ctx.source) }),
                )
                .then(
                    Commands.literal("words")
                        .executes { ctx -> words(ctx.source) }
                        .then(withLine("add", "word", ::addWord))
                        .then(withLine("remove", "word", ::removeWord)),
                )
                .then(Commands.literal("pause").executes { ctx -> setLearning(ctx.source, false) })
                .then(Commands.literal("resume").executes { ctx -> setLearning(ctx.source, true) })
                // Deferred: opening a screen mid-command is undone when the chat screen that ran it closes.
                .then(
                    Commands.literal("dashboard").executes { ctx ->
                        val client = ctx.source.client
                        client.execute { client.gui.setScreen(SuggestScreen(null)) }
                        1
                    },
                ),
        )
    }

    /** Usage, which is typed as it stands, and what its explanation is called in the language files. */
    private val HELP = listOf(
        "/hexa suggest stats" to "stats",
        "/hexa suggest why <text>" to "why",
        "/hexa suggest forget <command>" to "forget",
        "/hexa suggest refused" to "refused",
        "/hexa suggest allow <command>" to "allow",
        "/hexa suggest refuse <command>" to "refuse",
        "/hexa suggest words" to "words",
        "/hexa suggest words add | remove <word>" to "words_change",
        "/hexa suggest clear confirm" to "clear",
        "/hexa suggest pause | resume" to "pause",
        "/hexa suggest dashboard" to "dashboard",
    )

    /** A subcommand taking the rest of the line, handed over lower-cased and without its slash. */
    private fun withLine(
        name: String,
        argument: String,
        run: (FabricClientCommandSource, String) -> Int,
    ): LiteralArgumentBuilder<FabricClientCommandSource> = Commands.literal(name).then(
        Commands.argument(argument, StringArgumentType.greedyString()).executes { ctx ->
            val line = StringArgumentType.getString(ctx, argument).trim().removePrefix("/").trim()
            run(ctx.source, line.lowercase(Locale.ROOT))
        },
    )

    private fun tr(key: String, vararg args: Any): Component = Component.translatable("hex.suggest.chat.$key", *args)

    private fun say(source: FabricClientCommandSource, key: String, vararg args: Any) =
        Commands.feedback(source, tr(key, *args))

    private fun number(value: Double, format: String = "%.1f"): String = String.format(Locale.ROOT, format, value)

    private fun stats(source: FabricClientCommandSource): Int {
        val summary = SuggestModel.summary(System.currentTimeMillis())
        if (summary.keys == 0) {
            say(source, "stats.empty", CommandCatalog.size)
            return 1
        }
        say(source, "stats", summary.keys, summary.names, number(summary.observations), summary.trainingSteps)
        summary.top.forEach { (key, weight) -> say(source, "stats.line", "/$key", number(weight)) }
        if (summary.refused > 0) say(source, "stats.refused", summary.refused)
        if (!SuggestConfig.learning) say(source, "stats.paused")
        return 1
    }

    /**
     * Prints what the ranker would suggest for [typed], and the arithmetic behind the leader.
     *
     * This exists as a command rather than only as a screen because it is the tool for the question "why on
     * earth did it offer me that", and that question is always asked *in* chat, about something that just
     * happened, with the context still live. Opening a menu to ask it would change the answer.
     */
    private fun why(source: FabricClientCommandSource, typed: String): Int {
        val now = System.currentTimeMillis()
        val context = ContextSources.snapshot(source.client)
        val ranked = Ranker.rank(typed, context, limit = SuggestConfig.settings.rows, now = now)

        SuggestModel.refusal(typed, context[ContextSnapshot.SERVER], now)?.let { entry ->
            say(source, "why.refused", "/$typed", RefusalText.reason(entry))
        }
        if (ranked.isEmpty()) {
            say(source, "why.nothing", "/$typed")
            return 1
        }

        ranked.forEachIndexed { index, candidate ->
            say(source, "why.row", index + 1, "/${candidate.text}", number(candidate.score, "%.2f"))
        }

        val best = Ranker.explain(ranked.first(), ranked, context, now)
        say(source, "why.leader", "/${ranked.first().text}", number(best.probability * 100, "%.0f%%"))
        best.terms.filter { abs(it.contribution) > 0.005 }.forEach { term ->
            say(
                source, "why.term", Component.translatable(Weights.labelKey(term.signal)),
                number(term.contribution, "%+.2f"), number(term.value, "%.2f"), number(term.weight, "%.2f"),
            )
        }
        best.routine?.let { (first, second) -> say(source, "why.routine", "/$first", "/$second") }
        best.context.take(TOP_CONTEXT).forEach { (feature, value) ->
            say(
                source, "why.context", Component.translatable(ContextSnapshot.labelKey(feature)),
                ContextText.value(feature, context[feature]), number(value, "%+.2f"),
            )
        }
        return 1
    }

    private fun forget(source: FabricClientCommandSource, wanted: String): Int {
        // The exact line first, then the command and everything under it — so `forget warp dungeon_hub`
        // removes one destination and `forget warp` removes the lot, which is what each phrasing means.
        val removed = if (' ' in wanted && SuggestModel.forget(wanted)) 1 else SuggestModel.forgetCommand(wanted)
        if (removed == 0) {
            Commands.error(source, tr("forget.nothing", "/$wanted"))
            return 0
        }
        ModelStore.saveNow()
        say(source, "forget.done", removed, "/$wanted")
        return 1
    }

    private fun refused(source: FabricClientCommandSource): Int {
        val lines = SuggestModel.refusals(System.currentTimeMillis()).filter { it.hidden }
        if (lines.isEmpty()) {
            say(source, "refused.none")
            return 1
        }
        say(source, "refused.count", lines.size)
        lines.take(TOP_REFUSED).forEach { line ->
            val fix = line.entry.fix
            if (fix == null) say(source, "refused.line", "/${line.line}", RefusalText.reason(line.entry))
            else say(source, "refused.line_fix", "/${line.line}", RefusalText.reason(line.entry), "/$fix")
        }
        if (lines.size > TOP_REFUSED) say(source, "refused.more", lines.size - TOP_REFUSED)
        return 1
    }

    private fun allow(source: FabricClientCommandSource, line: String): Int {
        if (!SuggestModel.allow(line)) {
            Commands.error(source, tr("allow.nothing", "/$line"))
            return 0
        }
        ModelStore.saveNow()
        say(source, "allow.done", "/$line")
        return 1
    }

    private fun refuse(source: FabricClientCommandSource, line: String): Int {
        SuggestModel.refuse(line, SuggestModel.EVERYWHERE, RefusalKind.BY_HAND, System.currentTimeMillis())
        ModelStore.saveNow()
        say(source, "refuse.done", "/$line")
        return 1
    }

    private fun words(source: FabricClientCommandSource): Int {
        val words = SuggestConfig.ownWords.sorted()
        if (words.isEmpty()) say(source, "words.none") else say(source, "words", words.size, words.joinToString(", "))
        return 1
    }

    private fun addWord(source: FabricClientCommandSource, word: String): Int {
        if (!SuggestConfig.addWord(word)) {
            Commands.error(source, tr("words.known", word))
            return 0
        }
        say(source, "words.added", word)
        return 1
    }

    private fun removeWord(source: FabricClientCommandSource, word: String): Int {
        if (!SuggestConfig.removeWord(word)) {
            Commands.error(source, tr("words.unknown", word))
            return 0
        }
        say(source, "words.removed", word)
        return 1
    }

    private fun clear(source: FabricClientCommandSource): Int {
        SuggestModel.clear()
        // Explicit rather than incidental: replacing the model object already makes Weights re-read and find
        // nothing, but a wipe that left a trained blend behind would be a wipe in name only.
        Weights.reset()
        ModelStore.saveNow()
        say(source, "clear.done")
        return 1
    }

    private fun setLearning(source: FabricClientCommandSource, learning: Boolean): Int {
        SuggestConfig.settings.learning = learning
        SuggestConfig.save()
        say(source, if (learning) "resumed" else "paused")
        return 1
    }

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("suggest", ConfigGroup.CHAT) {
        toggle(
            "enabled",
            default = true,
            get = { SuggestConfig.active },
            set = { SuggestConfig.settings.enabled = it; SuggestConfig.save() },
        )
        toggle(
            "learning",
            default = true,
            get = { SuggestConfig.learning },
            set = { SuggestConfig.settings.learning = it; SuggestConfig.save() },
        )

        action("dashboard") { screen -> Minecraft.getInstance().gui.setScreen(SuggestScreen(screen)) }

        toggle(
            "popup",
            default = true,
            get = { SuggestConfig.popup },
            set = { SuggestConfig.settings.popup = it; SuggestConfig.save() },
        )
        toggle(
            "ghost_text",
            default = true,
            get = { SuggestConfig.ghostText },
            set = { SuggestConfig.settings.ghostText = it; SuggestConfig.save() },
        )
        toggle(
            "next_command",
            default = true,
            get = { SuggestConfig.nextCommand },
            set = { SuggestConfig.settings.nextCommand = it; SuggestConfig.save() },
        )

        toggle(
            "history_arrows",
            default = true,
            get = { SuggestConfig.historyArrows },
            set = { SuggestConfig.settings.historyArrows = it; SuggestConfig.save() },
        )
        toggle(
            "history_search",
            default = true,
            get = { SuggestConfig.historySearch },
            set = { SuggestConfig.settings.historySearch = it; SuggestConfig.save() },
        )
        toggle(
            "did_you_mean",
            default = true,
            get = { SuggestConfig.didYouMean },
            set = { SuggestConfig.settings.didYouMean = it; SuggestConfig.save() },
        )

        toggle(
            "fix_commands",
            default = true,
            get = { SuggestConfig.fixCommands },
            set = { SuggestConfig.settings.fixCommands = it; SuggestConfig.save() },
        )
        enum(
            "fix_chat",
            default = ChatFixes.MISTAKES,
            get = { SuggestConfig.fixChat },
            set = { SuggestConfig.settings.fixChat = it; SuggestConfig.save() },
        )
        keybind(
            "fix_key",
            default = SuggestConfig.DEFAULT_FIX_KEY,
            get = { SuggestConfig.fixKey },
            set = { SuggestConfig.settings.fixKey = it; SuggestConfig.save() },
        )
        slider(
            "fix_certainty",
            min = SuggestConfig.CERTAINTY_MIN,
            max = SuggestConfig.CERTAINTY_MAX,
            step = 0.01,
            default = SuggestConfig.DEFAULT_CERTAINTY,
            get = { SuggestConfig.settings.fixCertainty },
            set = { SuggestConfig.settings.fixCertainty = it; SuggestConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f%%", it * 100) },
        )

        slider(
            "rows",
            min = SuggestConfig.ROWS_MIN.toDouble(),
            max = SuggestConfig.ROWS_MAX.toDouble(),
            step = 1.0,
            default = SuggestConfig.DEFAULT_ROWS.toDouble(),
            get = { SuggestConfig.settings.rows.toDouble() },
            set = { SuggestConfig.settings.rows = it.toInt(); SuggestConfig.markDirty() },
            format = { it.toInt().toString() },
        )
        slider(
            "confidence",
            min = 0.0,
            max = 1.0,
            step = 0.05,
            default = SuggestConfig.DEFAULT_CONFIDENCE,
            get = { SuggestConfig.settings.confidence },
            set = { SuggestConfig.settings.confidence = it; SuggestConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f%%", it * 100) },
        )

        enum(
            "adaptation",
            default = Adaptation.NORMAL,
            get = { SuggestConfig.settings.adaptation },
            set = { SuggestConfig.settings.adaptation = it; SuggestConfig.save() },
        )
        enum(
            "accept_key",
            default = AcceptKey.BOTH,
            get = { SuggestConfig.settings.acceptKey },
            set = { SuggestConfig.settings.acceptKey = it; SuggestConfig.save() },
        )

        toggle(
            "catalogue_priors",
            default = true,
            get = { SuggestConfig.cataloguePriors },
            set = { SuggestConfig.settings.cataloguePriors = it; SuggestConfig.save() },
        )
        toggle(
            "learn_player_names",
            default = true,
            get = { SuggestConfig.learnPlayerNames },
            set = { SuggestConfig.settings.learnPlayerNames = it; SuggestConfig.save() },
        )

        // Separate from the tab's reset button, and necessarily so: the reset below restores these settings,
        // which live in a config profile, while this wipes the learned model, which deliberately does not.
        // One button doing both would mean switching profiles could silently erase what has been learned.
        action("forget_all") { screen -> Minecraft.getInstance().gui.setScreen(wipePrompt(screen)) }

        resetsTo(SuggestConfig.handle)
    }

    /** The "forget everything" confirmation, shared by the settings tab and the dashboard's own button. */
    fun wipePrompt(parent: Screen?): Screen = ConfirmActionScreen(
        parent,
        Component.translatable("hex.suggest.forget_all"),
        Component.translatable("hex.suggest.forget_all.confirm"),
        Component.translatable("hex.suggest.forget_all.detail"),
        listOf(
            ConfirmActionScreen.Choice(Component.translatable("hex.suggest.forget_all.yes")) {
                SuggestModel.clear()
                Weights.reset()
                ModelStore.saveNow()
            },
            ConfirmActionScreen.Choice(Component.translatable("hex.suggest.forget_all.no"), null),
        ),
    )

    /** How many context features the `why` command names before it stops being an explanation. */
    private const val TOP_CONTEXT = 4

    /** How many refused lines chat gets before it is the dashboard's job. */
    private const val TOP_REFUSED = 10
}

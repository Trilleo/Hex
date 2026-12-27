package net.trilleo.sync

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.config.gui.ConfirmActionScreen
import net.trilleo.feature.Feature
import net.trilleo.privacy.HexNet
import net.trilleo.skyblock.SkyblockProfile
import net.trilleo.util.Notify
import net.trilleo.util.TextClean
import java.time.Duration

/**
 * trilleo.net sync: reads the player's attribute levels and Hunting Box in game and uploads them to their
 * trilleo.net account, per Skyblock profile.
 *
 * The pieces, in the order data flows through them:
 *
 *  - [net.trilleo.skyblock.SkyblockProfile] knows which profile the player is on;
 *  - [ShardReader] reads the Attribute Menu and Hunting Box while they are open, and [onChatReceive] reads the
 *    syphon reports Hypixel prints when shards are syphoned;
 *  - [SyncQueue] batches what was read and sends it;
 *  - [TrilleoAccount] holds the token and runs linking;
 *  - [TrilleoApi] makes the calls.
 *
 * Nothing is read until the player links an account: there is nobody to upload it to.
 */
object SyncFeature : Feature {
    override val id: String = "sync"

    override fun onInit() {
        SyncConfig.load()
        TrilleoAccount.load()
    }

    override fun onClientTick(client: Minecraft) {
        // Privacy mode reads nothing either: what is read is only ever read to be uploaded.
        if (!SyncConfig.settings.enabled || !TrilleoAccount.linked || HexNet.offline) {
            // Turned off, unlinked or gone private mid-visit: forget the visit, or the queue would wait for it to close.
            if (ShardReader.menuOpen) ShardReader.reset()
            return
        }
        ShardReader.tick(client)
    }

    /** When the last syphon report line arrived, for spotting the `and 7 more...` that may end it. */
    private var lastSyphonAt = 0L
    private var lastOverflowHintAt = 0L

    /**
     * Reads Hypixel's syphon report: one line per attribute syphoned into, each with its new level. This is
     * how most progress happens — syphoning from the Hunting Box — so it is the main way levels stay current;
     * the Attribute Menu is only needed for a full check. Observes only; never hides a message.
     */
    override fun onChatReceive(message: Component): Boolean {
        val settings = SyncConfig.settings
        if (!settings.enabled || !settings.readSyphons || !TrilleoAccount.linked || HexNet.offline) return true
        val lines = message.string.split('\n').map(TextClean::strip)
        val syphons = lines.mapNotNull(ShardText::syphonLine)
        val now = System.currentTimeMillis()
        if (syphons.isNotEmpty()) {
            lastSyphonAt = now
            ShardReader.onSyphoned(syphons.map { it.attribute })
            SyncQueue.submitSyphons(syphons)
        }
        val left = lines.firstNotNullOfOrNull(ShardText::syphonOverflow)
        if (left != null && now - lastSyphonAt < OVERFLOW_WINDOW_MILLIS) overflowHint(left, now)
        return true
    }

    /**
     * Hypixel lists only the first few attributes of a big syphon and sums up the rest, so their levels are not
     * in chat. Points the player at the Attribute Menu — at most once every few minutes, as a syphon spree
     * would otherwise repeat it.
     */
    private fun overflowHint(left: Int, now: Long) {
        if (now - lastOverflowHintAt < OVERFLOW_HINT_GAP_MILLIS) return
        lastOverflowHintAt = now
        val command = Component.literal("/attributemenu").withStyle {
            it.withColor(ChatFormatting.WHITE).withClickEvent(ClickEvent.RunCommand("attributemenu"))
                .withHoverEvent(HoverEvent.ShowText(Component.translatable("hex.sync.syphon.open_menu")))
        }
        Notify.chat(
            Minecraft.getInstance(),
            Component.translatable("hex.sync.syphon.overflow", left, command),
            ChatFormatting.GRAY,
        )
    }

    private const val OVERFLOW_WINDOW_MILLIS = 1_000L
    private const val OVERFLOW_HINT_GAP_MILLIS = 5 * 60_000L

    override fun onWorldJoin(client: Minecraft) {
        if (TrilleoAccount.linked && !HexNet.offline) TrilleoAccount.verifyOnce(client)
    }

    override fun onWorldLeave(client: Minecraft) {
        ShardReader.reset()
    }

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("sync")
                .executes { ctx -> status(ctx.source); 1 }
                .then(Commands.literal("status").executes { ctx -> status(ctx.source); 1 })
                .then(Commands.literal("link").executes { ctx -> TrilleoAccount.startLink(ctx.source.client); 1 })
                .then(Commands.literal("unlink").executes { ctx -> TrilleoAccount.unlink(ctx.source.client); 1 })
                .then(Commands.literal("now").executes { ctx -> SyncQueue.syncNow(ctx.source.client); 1 }),
        )
    }

    private val defaults = SyncSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("sync", ConfigGroup.GENERAL) {
        val client = Minecraft.getInstance()
        val name = TrilleoAccount.username()
        when {
            TrilleoAccount.linked -> action(
                if (name != null) Component.translatable("hex.config.sync.unlink_named", name)
                else Component.translatable("hex.config.sync.unlink"),
                Component.translatable("hex.config.sync.unlink.tooltip"),
            ) { screen -> client.gui.setScreen(unlinkPrompt(screen)) }

            else -> action(
                Component.translatable(if (TrilleoAccount.linking) "hex.config.sync.show_code" else "hex.config.sync.link"),
                Component.translatable("hex.config.sync.link.tooltip"),
            ) { _ ->
                TrilleoAccount.startLink(client)
                // Back to the game, where the code is shown in chat.
                client.gui.setScreen(null)
            }
        }
        toggle(
            "enabled",
            default = defaults.enabled,
            get = { SyncConfig.settings.enabled },
            set = { SyncConfig.settings.enabled = it; SyncConfig.save() },
        )
        toggle(
            "read_syphons",
            default = defaults.readSyphons,
            get = { SyncConfig.settings.readSyphons },
            set = { SyncConfig.settings.readSyphons = it; SyncConfig.save() },
        )
        toggle(
            "auto_sync",
            default = defaults.autoSync,
            get = { SyncConfig.settings.autoSync },
            set = { SyncConfig.settings.autoSync = it; SyncConfig.save() },
        )
        toggle(
            "chat_summary",
            default = defaults.chatSummary,
            get = { SyncConfig.settings.chatSummary },
            set = { SyncConfig.settings.chatSummary = it; SyncConfig.save() },
        )
        action("sync_now") { SyncQueue.syncNow(client) }
        text(
            "api_url",
            default = defaults.apiUrl,
            get = { SyncConfig.settings.apiUrl },
            set = { SyncConfig.settings.apiUrl = it.trim(); SyncConfig.save() },
            validate = {
                if (TrilleoApi.normalizeBase(it) == null) Component.translatable("hex.config.sync.api_url.invalid")
                else null
            },
        )
        resetsTo(SyncConfig.handle)
    }

    private fun unlinkPrompt(parent: Screen): Screen = ConfirmActionScreen(
        parent,
        Component.translatable("hex.config.sync.unlink"),
        Component.translatable("hex.sync.unlink.confirm"),
        Component.translatable("hex.sync.unlink.detail"),
        listOf(
            ConfirmActionScreen.Choice(Component.translatable("hex.sync.unlink.yes")) {
                TrilleoAccount.unlink(Minecraft.getInstance())
            },
            ConfirmActionScreen.Choice(Component.translatable("hex.sync.unlink.no"), null),
        ),
    )

    /** `/hexa sync`: who this install is linked to, which profile it would sync, and how the last sync went. */
    private fun status(source: FabricClientCommandSource) {
        val name = TrilleoAccount.username()
        val account = when {
            TrilleoAccount.linked && name != null ->
                Component.translatable("hex.sync.status.linked", name, TrilleoApi.base())

            TrilleoAccount.linked -> Component.translatable("hex.sync.status.linked_unnamed", TrilleoApi.base())
            TrilleoAccount.linking -> Component.translatable("hex.sync.status.linking")
            else -> Component.translatable("hex.sync.status.unlinked", TrilleoAccount.command("/hexa sync link"))
        }
        Commands.feedback(source, Notify.line(account, ChatFormatting.AQUA))

        val unknown = Component.translatable("hex.sync.status.unknown")
        val profileName: Component = SkyblockProfile.name?.let { Component.literal(it) } ?: unknown
        val mode: Component = SkyblockProfile.gameMode
            ?.let { Component.translatable("hex.sync.mode.${it.apiName}") } ?: unknown
        val profileId: Component = SkyblockProfile.id?.let { Component.literal(it) } ?: unknown
        Commands.feedback(
            source,
            Component.translatable("hex.sync.status.profile", profileName, mode, profileId).withStyle(ChatFormatting.GRAY),
        )

        val last = SyncQueue.lastSyncAt
        val lastText: Component = if (last == 0L) Component.translatable("hex.sync.status.never") else {
            val minutes = Duration.ofMillis(System.currentTimeMillis() - last).toMinutes()
            Component.translatable("hex.sync.status.minutes_ago", minutes)
        }
        Commands.feedback(
            source,
            Component.translatable("hex.sync.status.queue", SyncQueue.waiting, lastText).withStyle(ChatFormatting.GRAY),
        )
        if (!SyncConfig.settings.enabled) {
            Commands.feedback(source, Component.translatable("hex.sync.status.disabled").withStyle(ChatFormatting.YELLOW))
        }
    }
}

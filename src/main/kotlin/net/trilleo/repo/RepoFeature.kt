package net.trilleo.repo

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.feature.Feature
import net.trilleo.privacy.HexNet
import net.trilleo.util.Notify
import java.net.URI
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Live Skyblock data: the settings tab, `/hexa repo`, and starting [SkyblockRepo]. The data itself is used by other
 * features, which read [SkyblockRepo.data].
 */
object RepoFeature : Feature {
    override val id: String = "repo"

    private const val MOST_ITEMS = 8

    override fun onInit() {
        RepoConfig.load()
        SkyblockRepo.start()
    }

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("repo")
                .executes { context -> status(context.source); 1 }
                .then(Commands.literal("update").executes { updateNow(); 1 })
                .then(
                    Commands.literal("item").then(
                        Commands.argument("item", StringArgumentType.greedyString())
                            .suggests { _, builder ->
                                SkyblockRepo.data.items.search(builder.remaining, 20).map { it.name }.distinct()
                                    .forEach(builder::suggest)
                                builder.buildFuture()
                            }
                            .executes { context -> item(context.source, StringArgumentType.getString(context, "item")); 1 },
                    ),
                ),
        )
    }

    private val defaults = RepoSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("repo") {
        toggle(
            "enabled",
            default = defaults.enabled,
            get = { RepoConfig.settings.enabled },
            set = { value -> change { enabled = value } },
        )
        toggle(
            "auto_update",
            default = defaults.autoUpdate,
            get = { RepoConfig.settings.autoUpdate },
            set = { value -> change { autoUpdate = value } },
        )
        toggle(
            "neu",
            default = defaults.neu,
            get = { RepoConfig.settings.neu },
            set = { value -> change { neu = value } },
        )
        toggle(
            "skyhanni",
            default = defaults.skyhanni,
            get = { RepoConfig.settings.skyhanni },
            set = { value -> change { skyhanni = value } },
        )
        action("update_now") { updateNow() }
        resetsTo(RepoConfig.handle)
    }

    private fun change(edit: RepoSettings.() -> Unit) {
        RepoConfig.settings.edit()
        RepoConfig.save()
        SkyblockRepo.settingsChanged()
    }

    /** Shared by `/hexa repo update` and the button in the settings. */
    private fun updateNow() {
        val client = Minecraft.getInstance()
        if (HexNet.offline) {
            HexNet.notifyBlocked(client, "GitHub")
            return
        }
        if (RepoSource.entries.none(RepoConfig.settings::uses)) {
            Notify.chat(client, Component.translatable("hex.repo.off"), ChatFormatting.YELLOW)
            return
        }
        Notify.chat(client, Component.translatable("hex.repo.checking"), ChatFormatting.GRAY)
        SkyblockRepo.update { results -> results.forEach { report(client, it) } }
    }

    private fun report(client: Minecraft, result: SkyblockRepo.Result) {
        val color = when (result.outcome) {
            SkyblockRepo.Outcome.UPDATED, SkyblockRepo.Outcome.CURRENT -> ChatFormatting.GREEN
            else -> ChatFormatting.RED
        }
        val key = "hex.repo.result.${result.outcome.name.lowercase(Locale.ROOT)}"
        Notify.chat(client, Component.translatable(key, result.source.title, short(result.commit)), color)
    }

    private fun status(source: FabricClientCommandSource) {
        val data = SkyblockRepo.data
        Commands.feedback(source, Notify.line(Component.translatable("hex.repo.status")))
        RepoSource.entries.forEach { repo ->
            val commit = data.commits[repo]
            val line = when {
                !RepoConfig.settings.uses(repo) -> Component.translatable("hex.repo.status.off", repo.title)
                commit == null -> Component.translatable("hex.repo.status.missing", repo.title)
                else -> Component.translatable("hex.repo.status.source", repo.title, short(commit), age(SkyblockRepo.checked(repo)))
            }
            Commands.feedback(source, line.withStyle(ChatFormatting.GRAY))
        }
        if (data.commits.isEmpty()) return
        Commands.feedback(
            source,
            Component.translatable(
                "hex.repo.status.counts",
                data.items.size, data.warpNames.size, data.islands.size, data.shards.size, data.entities.size, data.materials.size,
            ).withStyle(ChatFormatting.GRAY),
        )
        data.problems.forEach {
            Commands.feedback(source, Component.translatable("hex.repo.status.problem", it).withStyle(ChatFormatting.YELLOW))
        }
    }

    private fun age(checked: Long): Component {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(System.currentTimeMillis() - checked).coerceAtLeast(0)
        return when {
            minutes < 1 -> Component.translatable("hex.repo.age.now")
            minutes < 60 -> Component.translatable("hex.repo.age.minutes", minutes)
            minutes < 60 * 24 -> Component.translatable("hex.repo.age.hours", minutes / 60)
            else -> Component.translatable("hex.repo.age.days", minutes / (60 * 24))
        }
    }

    private fun short(commit: String?): String = commit?.take(7) ?: "–"

    // ---- item lookup -------------------------------------------------------------------------------------

    private fun item(source: FabricClientCommandSource, typed: String) {
        val items = SkyblockRepo.data.items
        if (items.size == 0) {
            Commands.error(source, Component.translatable("hex.repo.item.no_data"))
            return
        }
        val found = items.search(typed, MOST_ITEMS)
        if (found.isEmpty()) {
            Commands.error(source, Component.translatable("hex.repo.item.none", typed))
            return
        }
        found.forEach { Commands.feedback(source, describe(it)) }
    }

    /** `Hyperion  HYPERION  Wiki`, the name in its rarity's colour, the id copied and the wiki opened by a click. */
    private fun describe(item: LiveItem): Component {
        val name = Component.literal(item.name).withStyle(rarityColor(item.rarity))
        if (item.rarity.isNotEmpty()) {
            val kind = "${item.rarity.uppercase(Locale.ROOT)} ${item.category}".trim()
            name.withStyle { it.withHoverEvent(HoverEvent.ShowText(Component.literal(kind).withStyle(rarityColor(item.rarity)))) }
        }
        val id = Component.literal(item.id).withStyle { style ->
            style.withColor(ChatFormatting.GRAY)
                .withClickEvent(ClickEvent.CopyToClipboard(item.id))
                .withHoverEvent(HoverEvent.ShowText(Component.translatable("hex.repo.item.copy")))
        }
        val line: MutableComponent = Component.empty().append(name).append("  ").append(id)
        item.wiki?.let { wiki ->
            line.append("  ").append(
                Component.translatable("hex.repo.item.wiki").withStyle { style ->
                    style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(ClickEvent.OpenUrl(URI.create(wiki)))
                        .withHoverEvent(HoverEvent.ShowText(Component.literal(wiki)))
                },
            )
        }
        return line
    }

    private fun rarityColor(rarity: String): ChatFormatting = when (rarity) {
        "common" -> ChatFormatting.WHITE
        "uncommon" -> ChatFormatting.GREEN
        "rare" -> ChatFormatting.BLUE
        "epic" -> ChatFormatting.DARK_PURPLE
        "legendary" -> ChatFormatting.GOLD
        "mythic" -> ChatFormatting.LIGHT_PURPLE
        "divine" -> ChatFormatting.AQUA
        "special", "very special" -> ChatFormatting.RED
        "supreme", "ultimate", "admin" -> ChatFormatting.DARK_RED
        else -> ChatFormatting.WHITE
    }
}

package net.trilleo.puzzle

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.DeltaTracker
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.BlockHitResult
import net.trilleo.Hex
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.feature.Feature
import net.trilleo.puzzle.water.WaterGuide
import net.trilleo.puzzle.water.WaterHud
import net.trilleo.puzzle.water.WaterRenderer
import net.trilleo.puzzle.water.WaterRoom
import net.trilleo.util.Chroma
import net.trilleo.util.Notify
import java.util.*

/**
 * Solvers for dungeon puzzles. The Water Board is the only one so far; see [WaterRoom] for how it is wired up and
 * [net.trilleo.puzzle.water.WaterCoach] for how it thinks. Another puzzle gets a package beside `water` and is called
 * from the same places here.
 *
 * Like the other world features, [enabled] stays true and the work is gated on the settings, so the tab never
 * disappears.
 */
object PuzzleFeature : Feature {
    override val id: String = "puzzle"

    private lateinit var restartKey: KeyMapping

    override fun onInit() {
        PuzzleConfig.load()
        restartKey = KeyMapping("key.hex.puzzle.restart", InputConstants.UNKNOWN.value, Hex.KEY_CATEGORY)
            .also { KeyMappingHelper.registerKeyMapping(it) }
    }

    override fun onClientTick(client: Minecraft) {
        while (restartKey.consumeClick()) if (WaterRoom.session != null) restart(client)
        WaterRoom.tick(client)
        WaterRenderer.tick(client)
        WaterHud.update()
    }

    override fun onHudRender(extractor: GuiGraphicsExtractor, delta: DeltaTracker) = WaterHud.draw(extractor)

    override fun onUseBlock(client: Minecraft, hit: BlockHitResult): Boolean = WaterRoom.onUse(client, hit.blockPos)

    override fun onWorldJoin(client: Minecraft) = WaterRoom.reset()

    override fun onWorldLeave(client: Minecraft) = WaterRoom.reset()

    private fun restart(client: Minecraft) {
        WaterRoom.reset()
        Notify.chat(client, Component.translatable("hex.puzzles.restarted"))
    }

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("puzzle")
                .executes { ctx ->
                    Commands.feedback(ctx.source, status())
                    1
                }
                .then(
                    Commands.literal("restart").executes { ctx ->
                        val client = ctx.source.client
                        client.execute { restart(client) }
                        1
                    },
                ),
        )
    }

    private fun status(): Component {
        if (!PuzzleConfig.settings.water) return Component.translatable("hex.puzzles.status.off")
        if (!WaterRoom.live()) return Component.translatable("hex.puzzles.status.away")
        val session = WaterRoom.session ?: return Component.translatable("hex.puzzles.status.none")
        val guide = session.guide
        val board = Component.translatable(
            if (session.coach.known) "hex.puzzles.status.known" else "hex.puzzles.status.unknown",
        )
        return when {
            guide == null || guide.phase == WaterGuide.Phase.READING ->
                Component.translatable("hex.puzzles.status.reading")

            guide.phase == WaterGuide.Phase.SOLVED ->
                Component.translatable("hex.puzzles.status.solved", board, guide.corrections)

            else -> Component.translatable(
                "hex.puzzles.status.solving", board, WaterRoom.doorNames(guide.shut), guide.steps.size, guide.corrections,
            )
        }
    }

    private val defaults = PuzzleSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("puzzles", ConfigGroup.ACTIVITIES) {
        val s = { PuzzleConfig.settings }
        toggle("water", defaults.water, get = { s().water }, set = { s().water = it; PuzzleConfig.save() })
        enum(
            "water_style",
            defaults.waterStyle,
            get = { s().waterStyle },
            set = { s().waterStyle = it; PuzzleConfig.markDirty(); WaterRoom.reset() },
        )
        toggle(
            "dungeons_only",
            defaults.dungeonsOnly,
            get = { s().dungeonsOnly },
            set = { s().dungeonsOnly = it; PuzzleConfig.markDirty() },
        )
        slider(
            "upcoming",
            min = PuzzleConfig.UPCOMING_MIN.toDouble(),
            max = PuzzleConfig.UPCOMING_MAX.toDouble(),
            step = 1.0,
            default = defaults.upcoming.toDouble(),
            get = { s().upcoming.toDouble() },
            set = { s().upcoming = it.toInt(); PuzzleConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f", it) },
        )
        toggle(
            "show_route",
            defaults.showRoute,
            get = { s().showRoute },
            set = { s().showRoute = it; PuzzleConfig.markDirty() },
        )
        toggle("show_hud", defaults.showHud, get = { s().showHud }, set = { s().showHud = it; PuzzleConfig.markDirty() })
        color(
            "ready_color",
            default = defaults.readyColor,
            chroma = true,
            get = { s().readyColor },
            set = { s().readyColor = it; PuzzleConfig.markDirty() },
        )
        color(
            "wait_color",
            default = defaults.waitColor,
            chroma = true,
            get = { s().waitColor },
            set = { s().waitColor = it; PuzzleConfig.markDirty() },
        )
        color(
            "later_color",
            default = defaults.laterColor,
            chroma = true,
            get = { s().laterColor },
            set = { s().laterColor = it; PuzzleConfig.markDirty() },
        )
        // The normalizer keeps a blank sound blank, so silence is a real choice for both.
        sound(
            "ready_sound",
            default = defaults.readySound,
            optional = true,
            get = { s().readySound },
            set = { s().readySound = it; PuzzleConfig.save() },
            defaultPitch = defaults.readyPitch,
            getPitch = { s().readyPitch },
            setPitch = { s().readyPitch = it; PuzzleConfig.markDirty() },
            defaultVolume = defaults.readyVolume,
            getVolume = { s().readyVolume },
            setVolume = { s().readyVolume = it; PuzzleConfig.markDirty() },
        )
        sound(
            "correction_sound",
            default = defaults.correctionSound,
            optional = true,
            get = { s().correctionSound },
            set = { s().correctionSound = it; PuzzleConfig.save() },
            defaultPitch = defaults.correctionPitch,
            getPitch = { s().correctionPitch },
            setPitch = { s().correctionPitch = it; PuzzleConfig.markDirty() },
            defaultVolume = defaults.correctionVolume,
            getVolume = { s().correctionVolume },
            setVolume = { s().correctionVolume = it; PuzzleConfig.markDirty() },
        )
        toggle("announce", defaults.announce, get = { s().announce }, set = { s().announce = it; PuzzleConfig.markDirty() })
        toggle(
            "block_wrong_clicks",
            defaults.blockWrongClicks,
            get = { s().blockWrongClicks },
            set = { s().blockWrongClicks = it; PuzzleConfig.markDirty() },
        )
        slider(
            "chroma_speed",
            min = Chroma.SECONDS_MIN,
            max = Chroma.SECONDS_MAX,
            step = Chroma.SECONDS_STEP,
            default = defaults.chromaSeconds,
            get = { s().chromaSeconds },
            set = { s().chromaSeconds = it; PuzzleConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.1fs", it) },
        )
        resetsTo(PuzzleConfig.handle)
    }
}

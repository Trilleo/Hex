package net.trilleo.ring

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.feature.Feature
import net.trilleo.ring.gui.RingsScreen
import net.trilleo.ring.model.CommandRing
import java.util.*

/**
 * Command rings: hold a key and a ring of commands appears around the crosshair; flick the mouse towards one and
 * let go to run it.
 *
 * The open ring lives in [RingState], the mouse mixin feeds it, and [RingRenderer] draws it. This owns the keys:
 * it notices a ring's key going down and coming back up, and closes the ring whenever anything else takes over
 * the screen.
 *
 * Each ring has its own key, stored with the ring rather than registered as a `KeyMapping` — the list of rings is
 * the player's to grow and shrink, and Options → Controls has no way to add or remove a row at runtime. So the
 * keys are polled, exactly as [net.trilleo.keybind.KeybindManager] polls the custom shortcuts, with exact modifier
 * matching so `Shift + R` and `R` can be two different rings.
 *
 * Like the other list features, [enabled] stays `true` and behaviour is gated on [RingConfig.active], so the tab
 * and its switch never disappear.
 */
object RingFeature : Feature {
    override val id: String = "ring"

    /** Rings whose combo was down last poll, so a ring opens on the press and not again on every poll after it. */
    private val held: MutableSet<CommandRing> = Collections.newSetFromMap(IdentityHashMap())

    override fun onInit() {
        RingConfig.load()
    }

    override fun onClientTick(client: Minecraft) {
        poll(client)
        RingState.tick(client)
    }

    /**
     * Opens a ring whose key has just gone down, or releases the open one whose key has come up.
     *
     * Called from the client tick and, once a frame, from the mouse mixin — see there for why. Idempotent, so
     * being called twice in one frame does nothing the second time.
     */
    fun poll(client: Minecraft) {
        if (!RingConfig.active || client.player == null || client.gui.screen() != null) {
            // A screen taking over mid-hold is not a choice: close without running anything. Forgetting what was
            // held means a key still down when the screen closes does not reopen the ring until it is pressed again.
            RingState.close(client)
            held.clear()
            return
        }

        val window = client.window
        val open = RingState.root
        if (RingState.active && open != null) {
            if (!InputConstants.isKeyDown(window, open.keyCode)) {
                held.remove(open)
                RingState.release(client)
            }
            return
        }

        val ctrl = InputConstants.isKeyDown(window, InputConstants.KEY_LCONTROL) ||
                InputConstants.isKeyDown(window, InputConstants.KEY_RCONTROL)
        val shift = InputConstants.isKeyDown(window, InputConstants.KEY_LSHIFT) ||
                InputConstants.isKeyDown(window, InputConstants.KEY_RSHIFT)
        val alt = InputConstants.isKeyDown(window, InputConstants.KEY_LALT) ||
                InputConstants.isKeyDown(window, InputConstants.KEY_RALT)

        for (ring in RingConfig.settings.rings) {
            if (!ring.enabled || !ring.isBound) {
                held.remove(ring)
                continue
            }
            val down = InputConstants.isKeyDown(window, ring.keyCode)
            if (!down) {
                held.remove(ring)
                continue
            }
            // Modifiers only matter on the press: letting go of Shift halfway through a Shift + R hold must not
            // close the ring.
            if (ring.ctrl == ctrl && ring.shift == shift && ring.alt == alt && held.add(ring)) {
                RingState.open(ring)
                return
            }
        }
    }

    override fun onHudRender(extractor: GuiGraphicsExtractor, delta: DeltaTracker) {
        RingRenderer.draw(extractor)
    }

    override fun onWorldLeave(client: Minecraft) {
        RingState.close(client)
        held.clear()
    }

    // ---- commands ----------------------------------------------------------------------------------------

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("ring")
                // Deferred: opening a screen mid-command is undone when the chat screen that ran it closes.
                .executes { ctx ->
                    val client = ctx.source.client
                    client.execute { client.gui.setScreen(RingsScreen(null)) }
                    1
                }
                .then(Commands.literal("list").executes { ctx -> list(ctx.source) }),
        )
    }

    private fun list(source: FabricClientCommandSource): Int {
        val rings = RingConfig.settings.rings
        if (rings.isEmpty()) Commands.feedback(source, Component.translatable("hex.ring.list.empty"))
        rings.forEach { ring ->
            Commands.feedback(
                source,
                Component.translatable(
                    "hex.ring.list.row",
                    ring.name,
                    keyLabel(ring),
                    ring.slices.size,
                    Component.translatable(if (ring.enabled) "hex.config.on" else "hex.config.off"),
                ),
            )
        }
        return 1
    }

    /** The ring's key as the player would say it, e.g. `Shift + R`, or "Unbound". */
    fun keyLabel(ring: CommandRing): Component {
        if (!ring.isBound) return Component.translatable("hex.config.unbound")
        val parts = buildList {
            if (ring.ctrl) add("Ctrl")
            if (ring.shift) add("Shift")
            if (ring.alt) add("Alt")
            add(InputConstants.Type.KEYSYM.getOrCreate(ring.keyCode).displayName.string)
        }
        return Component.literal(parts.joinToString(" + "))
    }

    // ---- settings ----------------------------------------------------------------------------------------

    private val defaults = RingSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("ring") {
        toggle(
            "enabled",
            default = true,
            get = { RingConfig.active },
            set = {
                RingConfig.settings.enabled = it
                RingConfig.save()
                if (!it) RingState.close(Minecraft.getInstance())
            },
        )
        action("edit_list") { screen -> Minecraft.getInstance().gui.setScreen(RingsScreen(screen)) }
        slider(
            "radius",
            min = RingConfig.RADIUS_MIN,
            max = RingConfig.RADIUS_MAX,
            step = 5.0,
            default = defaults.radius,
            get = { RingConfig.settings.radius },
            set = { RingConfig.settings.radius = it; RingConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f", it) },
        )
        // Both are drawn every frame, so chroma animates.
        color(
            "background",
            default = defaults.background,
            alpha = true,
            chroma = true,
            get = { RingConfig.settings.background },
            set = { RingConfig.settings.background = it; RingConfig.save() },
        )
        color(
            "highlight",
            default = defaults.highlight,
            alpha = true,
            chroma = true,
            get = { RingConfig.settings.highlight },
            set = { RingConfig.settings.highlight = it; RingConfig.save() },
        )
        toggle(
            "labels",
            default = true,
            get = { RingConfig.labels },
            set = { RingConfig.settings.labels = it; RingConfig.save() },
        )
        toggle(
            "tap_repeat",
            default = true,
            get = { RingConfig.tapRepeat },
            set = { RingConfig.settings.tapRepeat = it; RingConfig.save() },
        )
        slider(
            "dwell",
            min = RingConfig.DWELL_MIN,
            max = RingConfig.DWELL_MAX,
            step = 50.0,
            default = defaults.dwellMs,
            get = { RingConfig.settings.dwellMs },
            set = { RingConfig.settings.dwellMs = it; RingConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f ms", it) },
        )
        // The normalizer keeps a blank sound blank, so silence is a real choice for both.
        sound(
            "hover_sound",
            default = defaults.hoverSound,
            optional = true,
            get = { RingConfig.settings.hoverSound },
            set = { RingConfig.settings.hoverSound = it; RingConfig.save() },
            defaultPitch = defaults.hoverPitch,
            getPitch = { RingConfig.settings.hoverPitch },
            setPitch = { RingConfig.settings.hoverPitch = it; RingConfig.markDirty() },
            defaultVolume = defaults.hoverVolume,
            getVolume = { RingConfig.settings.hoverVolume },
            setVolume = { RingConfig.settings.hoverVolume = it; RingConfig.markDirty() },
        )
        sound(
            "run_sound",
            default = defaults.runSound,
            optional = true,
            get = { RingConfig.settings.runSound },
            set = { RingConfig.settings.runSound = it; RingConfig.save() },
            defaultPitch = defaults.runPitch,
            getPitch = { RingConfig.settings.runPitch },
            setPitch = { RingConfig.settings.runPitch = it; RingConfig.markDirty() },
            defaultVolume = defaults.runVolume,
            getVolume = { RingConfig.settings.runVolume },
            setVolume = { RingConfig.settings.runVolume = it; RingConfig.markDirty() },
        )

        resetsTo(RingConfig.handle)
    }
}

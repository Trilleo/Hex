package net.trilleo.scatha

import com.google.gson.reflect.TypeToken
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.util.Chroma

/**
 * Settings for the scatha tunnel finder, persisted at `config/hex/scatha.json`.
 *
 * @property enabled master switch. Off by default: it records the Hollows floor and draws through walls, which a
 *   player who is not scatha mining has no use for.
 * @property axis which ways a suggested tunnel may run. X by default — the scatha community's convention, so
 *   tunnels in a shared lobby run alongside each other instead of crossing.
 * @property tunnelLength how long a suggested tunnel is, in blocks.
 * @property maxGems how many gemstones a suggestion may have in it at most.
 * @property gemPenalty how many Hard Stone blocks' worth of time one gemstone costs to break.
 * @property maxY the highest block a tunnel's head-height row may reach. 64 is the top of the Magma Fields.
 * @property searchRadius how far, in blocks, to look around the player.
 * @property showPath outline the suggested tunnel, and the rest of the one being dug.
 * @property pathColor the outline's colour.
 * @property showBeacon a beam and label over where the next tunnel starts.
 * @property beaconColor the beam's colour.
 * @property markGemsAhead mark gemstones in line ahead of where the player faces, at feet and head height.
 * @property aheadDistance how far ahead to look.
 * @property gemColor the colour gemstones are marked in, both in a suggestion and ahead.
 * @property announce say in chat where the next tunnel is when one is finished.
 * @property chromaSeconds one trip round the rainbow, for any colour set to chroma.
 */
data class ScathaSettings(
    var enabled: Boolean = false,
    var axis: TunnelAxis = TunnelAxis.X,
    var tunnelLength: Int = 30,
    var maxGems: Int = 0,
    var gemPenalty: Double = 8.0,
    var maxY: Int = 64,
    var searchRadius: Int = 96,
    var showPath: Boolean = true,
    var pathColor: String = "#55FFFF",
    var showBeacon: Boolean = true,
    var beaconColor: String = "#FFAA00",
    var markGemsAhead: Boolean = true,
    var aheadDistance: Int = 16,
    var gemColor: String = "#FF5555",
    var announce: Boolean = true,
    var chromaSeconds: Double = Chroma.SECONDS_DEFAULT,
)

object ScathaConfig {
    const val LENGTH_MIN = 8
    const val LENGTH_MAX = 100
    const val GEMS_MAX = 10
    const val PENALTY_MIN = 1.0
    const val PENALTY_MAX = 30.0
    const val MAX_Y_MIN = 16
    const val MAX_Y_MAX = 79
    const val RADIUS_MIN = 32
    const val RADIUS_MAX = 160
    const val AHEAD_MIN = 4
    const val AHEAD_MAX = 48

    private val defaults = ScathaSettings()

    private val config = JsonConfig(
        name = "scatha",
        type = object : TypeToken<ScathaSettings>() {}.type,
        default = { ScathaSettings() },
        normalizer = { s ->
            // GSON leaves an absent field null despite the non-null Kotlin type.
            @Suppress("SENSELESS_COMPARISON")
            if (s.axis == null) s.axis = defaults.axis
            @Suppress("SENSELESS_COMPARISON")
            if (s.pathColor == null) s.pathColor = defaults.pathColor
            @Suppress("SENSELESS_COMPARISON")
            if (s.beaconColor == null) s.beaconColor = defaults.beaconColor
            @Suppress("SENSELESS_COMPARISON")
            if (s.gemColor == null) s.gemColor = defaults.gemColor
            s.tunnelLength = s.tunnelLength.coerceIn(LENGTH_MIN, LENGTH_MAX)
            s.maxGems = s.maxGems.coerceIn(0, GEMS_MAX)
            s.gemPenalty = s.gemPenalty.coerceIn(PENALTY_MIN, PENALTY_MAX)
            s.maxY = s.maxY.coerceIn(MAX_Y_MIN, MAX_Y_MAX)
            s.searchRadius = s.searchRadius.coerceIn(RADIUS_MIN, RADIUS_MAX)
            s.aheadDistance = s.aheadDistance.coerceIn(AHEAD_MIN, AHEAD_MAX)
            s.chromaSeconds = s.chromaSeconds.coerceIn(Chroma.SECONDS_MIN, Chroma.SECONDS_MAX)
        },
    )

    var settings: ScathaSettings = ScathaSettings()
        private set

    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it }, current = { settings }),
    )

    fun load() = handle.loadInitial()

    fun save() = handle.saveNow()

    fun markDirty() = handle.markDirty()
}

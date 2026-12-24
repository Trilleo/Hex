package net.trilleo.puzzle

import com.google.gson.reflect.TypeToken
import net.trilleo.color.ColorValue
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.sound.SoundValue
import net.trilleo.util.Chroma

/** Which kind of first solution the Water Board solver gives. Corrections are the same for both. */
enum class WaterStyle {
    /** One pour, with levers flipped at set moments while the water runs. */
    FAST,

    /** No tight timing: worked out the way corrections are. Slower, for a bad connection. */
    STEADY,
}

/**
 * Settings for the dungeon puzzle solvers, persisted at `config/hex/puzzles.json`.
 *
 * @property water whether the Water Board solver is on.
 * @property waterStyle the kind of first solution to give.
 * @property dungeonsOnly only look for puzzles in the Catacombs. Off for practising on another server or alone.
 * @property upcoming how many steps to show at once, the next one included.
 * @property showRoute a line from the next lever to the one after it.
 * @property showHud the panel under the crosshair.
 * @property readyColor the colour of a lever to click now.
 * @property waitColor the colour of the next lever while it is too early for it.
 * @property laterColor the colour of the levers after that.
 * @property readySound played when a lever that had to wait is due.
 * @property correctionSound played when the solution did not work out and a correction starts.
 * @property announce say in chat when a correction starts, and when every door is open.
 * @property blockWrongClicks refuse clicks on levers that are not the next step. Sneaking lets one through.
 * @property chromaSeconds one trip round the rainbow, for any colour set to chroma.
 */
data class PuzzleSettings(
    var water: Boolean = true,
    var waterStyle: WaterStyle = WaterStyle.FAST,
    var dungeonsOnly: Boolean = true,
    var upcoming: Int = 3,
    var showRoute: Boolean = true,
    var showHud: Boolean = true,
    var readyColor: String = "#55FF55",
    var waitColor: String = "#FFAA00",
    var laterColor: String = "#AAAAAA",
    var readySound: String = "minecraft:block.note_block.pling",
    var readyPitch: Double = 1.5,
    var readyVolume: Double = 1.0,
    var correctionSound: String = "minecraft:block.note_block.bass",
    var correctionPitch: Double = 1.0,
    var correctionVolume: Double = 1.0,
    var announce: Boolean = true,
    var blockWrongClicks: Boolean = false,
    var chromaSeconds: Double = Chroma.SECONDS_DEFAULT,
)

object PuzzleConfig {
    const val UPCOMING_MIN = 1
    const val UPCOMING_MAX = 8
    private const val PITCH_MIN = 0.5
    private const val PITCH_MAX = 2.0

    private val defaults = PuzzleSettings()

    private val config = JsonConfig(
        name = "puzzles",
        type = object : TypeToken<PuzzleSettings>() {}.type,
        default = { PuzzleSettings() },
        normalizer = { s ->
            // GSON leaves an absent field null despite the non-null Kotlin type.
            @Suppress("SENSELESS_COMPARISON")
            if (s.waterStyle == null) s.waterStyle = defaults.waterStyle
            s.readyColor = color(s.readyColor, defaults.readyColor)
            s.waitColor = color(s.waitColor, defaults.waitColor)
            s.laterColor = color(s.laterColor, defaults.laterColor)
            // Silence is a real choice for both sounds, so a blank survives; only a missing key takes the default.
            @Suppress("SENSELESS_COMPARISON")
            s.readySound = if (s.readySound == null) defaults.readySound else SoundValue.normalize(s.readySound)
            @Suppress("SENSELESS_COMPARISON")
            s.correctionSound =
                if (s.correctionSound == null) defaults.correctionSound else SoundValue.normalize(s.correctionSound)
            s.upcoming = s.upcoming.coerceIn(UPCOMING_MIN, UPCOMING_MAX)
            s.readyPitch = s.readyPitch.coerceIn(PITCH_MIN, PITCH_MAX)
            s.correctionPitch = s.correctionPitch.coerceIn(PITCH_MIN, PITCH_MAX)
            s.readyVolume = s.readyVolume.coerceIn(0.0, 1.0)
            s.correctionVolume = s.correctionVolume.coerceIn(0.0, 1.0)
            s.chromaSeconds = s.chromaSeconds.coerceIn(Chroma.SECONDS_MIN, Chroma.SECONDS_MAX)
        },
    )

    /** Every colour here draws something the player has to see, so none of them has a "none". */
    private fun color(value: String?, fallback: String): String =
        if (value == null || ColorValue.isNone(value)) fallback else ColorValue.normalize(value, alpha = false)

    var settings: PuzzleSettings = PuzzleSettings()
        private set

    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it }, current = { settings }),
    )

    fun load() = handle.loadInitial()

    fun save() = handle.saveNow()

    fun markDirty() = handle.markDirty()
}

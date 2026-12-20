package net.trilleo.privacy

import com.google.gson.reflect.TypeToken
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig

/**
 * Settings for privacy mode, persisted at `config/hex/privacy.json`.
 *
 * @property offline cut Hex off from every external service: no update checks, no downloads, no trilleo.net
 *   sync — nothing that leaves this computer. Enforced by [HexNet], the one way out of the mod.
 */
data class PrivacySettings(
    var offline: Boolean = false,
)

/** Loads and holds the singleton [PrivacySettings]. Call [load] once, before any other feature initialises. */
object PrivacyConfig {
    private val config = JsonConfig(
        name = "privacy",
        type = object : TypeToken<PrivacySettings>() {}.type,
        default = { PrivacySettings() },
    )

    @Volatile
    var settings: PrivacySettings = PrivacySettings()
        private set

    /**
     * Registered as `global`: a player who asked for no network traffic must never have it switched back on by
     * loading a profile that was saved before they did, or that someone else shared with them.
     */
    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it }, current = { settings }, global = true),
    )

    fun load() = handle.loadInitial()

    fun save() = handle.saveNow()
}

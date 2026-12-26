package net.trilleo.repo

import com.google.gson.reflect.TypeToken
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig

/**
 * Settings for live Skyblock data, persisted at `config/hex/repo.json`.
 *
 * @property enabled use the repositories at all. Off means every feature goes by what this build of Hex ships with.
 * @property autoUpdate look for newer data now and then. Off keeps using what has been downloaded.
 */
data class RepoSettings(
    var enabled: Boolean = true,
    var autoUpdate: Boolean = true,
    var neu: Boolean = true,
    var skyhanni: Boolean = true,
) {
    fun uses(source: RepoSource): Boolean = enabled && when (source) {
        RepoSource.NEU -> neu
        RepoSource.SKYHANNI -> skyhanni
    }
}

/** Loads and holds the singleton [RepoSettings]. Call [load] once at feature init. */
object RepoConfig {
    private val config = JsonConfig(
        name = "repo",
        type = object : TypeToken<RepoSettings>() {}.type,
        default = { RepoSettings() },
    )

    var settings: RepoSettings = RepoSettings()
        private set

    /** `global` for the reason [net.trilleo.update.UpdateConfig] is: what this installation downloads is not a loadout. */
    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it; SkyblockRepo.settingsChanged() }, current = { settings }, global = true),
    )

    fun load() = handle.loadInitial()

    fun save() = handle.saveNow()
}

package net.trilleo.privacy

import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.feature.Feature

/**
 * Privacy mode: one switch that cuts Hex off from every external service. The switch is [PrivacyConfig]; the
 * enforcement is [HexNet]. This feature only loads the one and shows the other in `/hexa config`.
 */
object PrivacyFeature : Feature {
    override val id: String = "privacy"

    override fun onInit() {
        PrivacyConfig.load()
    }

    private val defaults = PrivacySettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("privacy", ConfigGroup.GENERAL) {
        toggle(
            "offline",
            default = defaults.offline,
            get = { PrivacyConfig.settings.offline },
            set = { PrivacyConfig.settings.offline = it; PrivacyConfig.save() },
        )
        resetsTo(PrivacyConfig.handle)
    }
}

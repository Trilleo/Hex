package net.trilleo.chatshare

import com.google.gson.reflect.TypeToken
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig

/**
 * Settings for the share-to-chat panel, persisted at `config/hex/chat_share.json`.
 *
 * The panel's own choices — which pieces are ticked, which channel, whom to message — live here too, so the
 * panel opens the way it was last left. Someone who always pings their party with coordinates should not have
 * to tick the same boxes every time.
 *
 * @property enabled master switch for the button, the keybind and the command.
 * @property showButton draw the share button on the player inventory.
 * @property pieces ids of the [SharePiece]s that are ticked, in [SharePiece] order once normalized.
 * @property channel the [ShareChannel] id last sent to.
 * @property target the player name a private message goes to.
 */
data class ChatShareSettings(
    var enabled: Boolean = true,
    var showButton: Boolean = true,
    var pieces: MutableList<String> = mutableListOf(SharePiece.COORDS.id, SharePiece.LOCATION.id),
    var channel: String = ShareChannel.PARTY.id,
    var target: String = "",
)

/** Loads and holds the singleton [ChatShareSettings]. Call [load] once at feature init. */
object ChatShareConfig {
    private val config = JsonConfig(
        name = "chat_share",
        type = object : TypeToken<ChatShareSettings>() {}.type,
        default = { ChatShareSettings() },
        normalizer = ::normalize,
    )

    var settings: ChatShareSettings = ChatShareSettings()
        private set

    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it }, current = { settings }),
    )

    val active: Boolean get() = settings.enabled

    /** The ticked pieces, in panel order. Unknown ids — from a newer or hand-edited file — are dropped. */
    val pieces: Set<SharePiece>
        get() = SharePiece.entries.filterTo(LinkedHashSet()) { it.id in settings.pieces }

    val channel: ShareChannel get() = ShareChannel.byId(settings.channel)

    fun load() = handle.loadInitial()

    fun save() = handle.saveNow()

    fun markDirty() = handle.markDirty()

    /** GSON leaves a missing field null whatever Kotlin says, so a hand-trimmed file is repaired here. */
    @Suppress("SENSELESS_COMPARISON")
    private fun normalize(settings: ChatShareSettings) {
        if (settings.pieces == null) settings.pieces = mutableListOf()
        settings.pieces = SharePiece.entries.filter { it.id in settings.pieces }.mapTo(mutableListOf()) { it.id }
        if (settings.channel == null) settings.channel = ShareChannel.PARTY.id
        settings.channel = ShareChannel.byId(settings.channel).id
        if (settings.target == null) settings.target = ""
    }
}

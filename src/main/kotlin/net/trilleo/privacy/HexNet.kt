package net.trilleo.privacy

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.trilleo.util.Notify
import org.slf4j.LoggerFactory
import java.io.IOException
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

/**
 * The only way Hex talks to anything outside this computer.
 *
 * Every feature that makes a network request gets its client from [client] and sends through it. Nothing else
 * in the mod may build a [HttpClient], open a socket or a `URLConnection` — `NetworkGateTest` fails the build if
 * anything does — so privacy mode ([PrivacySettings.offline]) is enforced in exactly one place, and a feature
 * added later is covered by it without having to remember to be.
 *
 * Features should still check [offline] up front and tell the player why nothing happened (see [notifyBlocked]):
 * the gate is the guarantee, not the user interface.
 */
object HexNet {
    private val LOGGER = LoggerFactory.getLogger("hex/privacy")

    /** Whether privacy mode is on, and so every request is refused. */
    val offline: Boolean get() = PrivacyConfig.settings.offline

    /** Builds a client; [configure] sets timeouts, redirects and so on. The raw [HttpClient] never escapes. */
    fun client(configure: HttpClient.Builder.() -> Unit = {}): Client =
        Client(HttpClient.newBuilder().apply(configure).build())

    /** An [HttpClient] that refuses to send anything while privacy mode is on. */
    class Client internal constructor(private val delegate: HttpClient) {
        /**
         * Sends [request], exactly as [HttpClient.send] does.
         *
         * @throws PrivacyModeException without touching the network, while privacy mode is on.
         */
        fun <T> send(request: HttpRequest, handler: HttpResponse.BodyHandler<T>): HttpResponse<T> {
            if (offline) {
                LOGGER.info("Privacy mode is on; not contacting {}", request.uri().host)
                throw PrivacyModeException()
            }
            return delegate.send(request, handler)
        }
    }

    /**
     * Tells the player privacy mode stopped something they asked for. [service] names what was not contacted
     * (`GitHub`, `trilleo.net`) — a proper name, so it is passed through untranslated.
     */
    fun notifyBlocked(client: Minecraft, service: String) {
        Notify.chat(client, Component.translatable("hex.privacy.blocked", service), ChatFormatting.YELLOW)
    }
}

/** Thrown by [HexNet.Client.send] while privacy mode is on. An [IOException], so existing failure paths apply. */
class PrivacyModeException : IOException(REASON) {
    companion object {
        /** The failure reason callers log; short and stable, like the other network reasons. */
        const val REASON: String = "privacy mode"
    }
}

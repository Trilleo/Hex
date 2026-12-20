package net.trilleo.update

import net.trilleo.privacy.HexNet
import java.net.http.HttpClient
import java.time.Duration

/**
 * Shared client for every updater request (API checks and asset downloads). Built by [HexNet], so privacy
 * mode refuses every request it would make.
 *
 * Redirects are followed because GitHub's `browser_download_url` bounces to a CDN, and a User-Agent is
 * mandatory — the GitHub API rejects requests without one.
 */
internal object UpdateHttp {
    val client: HexNet.Client = HexNet.client {
        connectTimeout(Duration.ofSeconds(15))
        followRedirects(HttpClient.Redirect.NORMAL)
    }

    const val USER_AGENT: String = "Hex-Updater (+https://github.com/Trilleo/Hex)"
}

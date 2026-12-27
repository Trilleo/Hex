package net.trilleo.repo

import com.google.gson.JsonParser
import net.trilleo.privacy.HexNet
import net.trilleo.privacy.PrivacyModeException
import org.slf4j.LoggerFactory
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** GitHub said no because this address has asked it for too much lately. Waiting is the only cure. */
internal class RepoLimitedException : IOException("GitHub's request limit is used up")

/**
 * Everything Hex asks GitHub about the repositories. Blocking, so only ever called from [SkyblockRepo]'s own thread.
 *
 * Always by commit, never by branch: the question "what is newest" is asked once, and everything after it is about that
 * commit, so an update cannot end up with half of one version and half of the next.
 */
internal object RepoFetcher {
    private val LOGGER = LoggerFactory.getLogger("hex/repo")

    private const val USER_AGENT = "Hex-Repo (+https://github.com/Trilleo/Hex)"
    private const val MOST_TEXT = 32 * 1024 * 1024
    private val COMMIT = Regex("[0-9a-f]{40}")

    private const val RETRY_MILLIS = 1000L

    /** Longest a download may take before it is given up, so that a stalled one cannot block the next. */
    private const val PATIENCE_MINUTES = 10L

    private val client: HexNet.Client = HexNet.client {
        connectTimeout(Duration.ofSeconds(10))
        followRedirects(HttpClient.Redirect.NORMAL)
    }

    /** The newest commit of [source], or the one [revision] names. */
    fun latest(source: RepoSource, revision: String = source.branch): String {
        val uri = URI.create("https://api.github.com/repos/${source.owner}/${source.repo}/commits/$revision")
        val commit = String(bytes(uri, "application/vnd.github.sha"), Charsets.UTF_8).trim()
        if (!COMMIT.matches(commit)) throw IOException("GitHub's answer is not a commit")
        return commit
    }

    /**
     * [source] as of [commit], starting from [before] when there is one.
     *
     * Fetching only what changed is an economy, not a requirement, so when any part of it goes wrong the whole archive
     * is fetched instead. A small archive is fetched whole to begin with: it is one request rather than several.
     */
    fun fetch(source: RepoSource, before: RepoSnapshot?, commit: String): RepoSnapshot {
        if (before != null && source.large) {
            try {
                changes(source, before, commit)?.let { return it }
            } catch (e: PrivacyModeException) {
                throw e
            } catch (e: Exception) {
                LOGGER.info("Fetching all of {}: {}", source.title, e.toString())
            }
        }
        return archive(source, commit)
    }

    /** [before] with only what has changed since fetched, or null when that is not the way to go. See [RepoDelta]. */
    internal fun changes(source: RepoSource, before: RepoSnapshot, commit: String): RepoSnapshot? {
        val uri = URI.create("https://api.github.com/repos/${source.owner}/${source.repo}/compare/${before.commit}...$commit")
        val answer = String(bytes(uri, "application/vnd.github+json"), Charsets.UTF_8)
        val delta = RepoDelta.parse(JsonParser.parseString(answer).asJsonObject, source) ?: return null
        // One after another. GitHub's file host starts refusing when it is asked for many at once.
        val fetched = delta.changed.associateWith { path ->
            // This constructor escapes what a path may not hold. Item ids are not chosen with addresses in mind.
            val file = URI("https", "raw.githubusercontent.com", "/${source.owner}/${source.repo}/$commit/$path", null)
            source.slim(path, bytes(URI.create(file.toASCIIString()), "*/*"))
        }
        LOGGER.info("{}: {} files changed, {} removed", source.title, delta.changed.size, delta.removed.size)
        return delta.apply(before, commit, fetched)
    }

    private fun archive(source: RepoSource, commit: String): RepoSnapshot {
        // Where github.com's own download links lead. Asked directly, because on some networks github.com itself is
        // hard to reach when the hosts beside it are not.
        val uri = URI.create("https://codeload.github.com/${source.owner}/${source.repo}/zip/$commit")
        return get(uri, "*/*", Duration.ofMinutes(PATIENCE_MINUTES)) { RepoSnapshot(commit, RepoArchive.unpack(it, source)) }
    }

    /** A small answer. Tried twice, so that one dropped connection among many files does not cost the whole archive. */
    private fun bytes(uri: URI, accept: String): ByteArray {
        fun fetch() = get(uri, accept) { input ->
            input.readNBytes(MOST_TEXT + 1).also { if (it.size > MOST_TEXT) throw IOException("the answer is too large") }
        }
        return try {
            fetch()
        } catch (e: IOException) {
            if (e is PrivacyModeException || e is RepoLimitedException) throw e
            Thread.sleep(RETRY_MILLIS)
            fetch()
        }
    }

    private fun <T> get(uri: URI, accept: String, patience: Duration = Duration.ofSeconds(20), read: (InputStream) -> T): T {
        val request = HttpRequest.newBuilder(uri)
            .header("User-Agent", USER_AGENT)
            .header("Accept", accept)
            .timeout(patience)
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        response.body().use { body ->
            when (val status = response.statusCode()) {
                200 -> Unit
                403, 429 -> throw RepoLimitedException()
                else -> throw IOException("HTTP $status from ${uri.host}")
            }
            // An archive is given longer because from Java 26 on the request's own timeout covers the whole answer. Before
            // that it ends when the answer begins, so this one closes the body, which a reader takes for the end of it.
            // What was read by then must not be mistaken for the whole.
            val late = AtomicBoolean()
            CompletableFuture.delayedExecutor(PATIENCE_MINUTES, TimeUnit.MINUTES).execute {
                late.set(true)
                body.close()
            }
            val result = read(body)
            if (late.get()) throw IOException("the download took too long")
            return result
        }
    }
}

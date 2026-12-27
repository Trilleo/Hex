package net.trilleo.repo

import net.minecraft.client.Minecraft
import net.trilleo.privacy.HexNet
import net.trilleo.privacy.PrivacyModeException
import org.slf4j.LoggerFactory
import java.io.IOException
import java.util.*
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Skyblock's facts, kept current from the NotEnoughUpdates and SkyHanni repositories. The one door to them.
 *
 * **To use live data in a feature**, read [data] where it is needed; it never blocks and is safe from any thread. If the
 * feature builds something out of it that is too large to rebuild on every read, use [onChange] instead. Either way
 * keep the feature's own data as well, and treat an empty list as "no opinion": see [SkyblockData].
 *
 * What was downloaded last time is read back at launch, so a session without a connection, or in privacy mode, still
 * has it. Everything slow runs on one background thread, one thing at a time, so nothing here needs a lock.
 */
object SkyblockRepo {
    private val LOGGER = LoggerFactory.getLogger("hex/repo")

    /** How old a copy may get before GitHub is asked for a newer one. */
    private val CHECK_EVERY = TimeUnit.HOURS.toMillis(3)

    /** How long to leave GitHub alone after an attempt that failed. */
    private val RETRY_AFTER = TimeUnit.MINUTES.toMillis(30)

    enum class Outcome { UPDATED, CURRENT, LIMITED, UNREACHABLE, FAILED }

    /** How looking for a newer [source] went, and the [commit] now in use, if any. */
    class Result(val source: RepoSource, val outcome: Outcome, val commit: String?)

    private val store by lazy { RepoStore() }

    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "Hex-Repo").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
    }

    @Volatile
    var data: SkyblockData = SkyblockData.EMPTY
        private set

    private val listeners = CopyOnWriteArrayList<(SkyblockData) -> (() -> Unit)>()

    private var started = false

    // Only touched on the background thread.
    private val missing = EnumSet.noneOf(RepoSource::class.java)
    private val failedAt = EnumMap<RepoSource, Long>(RepoSource::class.java)

    /**
     * Calls [prepare] whenever [data] changes, on the background thread, and then what it returns on the client thread.
     *
     * Two steps, so that the slow half of taking in new data never costs a frame. Read [data] once after calling this,
     * for what had already arrived by then.
     */
    fun onChange(prepare: (SkyblockData) -> (() -> Unit)) {
        listeners += prepare
    }

    /** Reads back what is stored, and starts looking for something newer every now and then. */
    fun start() {
        started = true
        run { reload() }
        executor.scheduleWithFixedDelay({ guarded(::updateIfDue) }, 5, TimeUnit.MINUTES.toSeconds(10), TimeUnit.SECONDS)
    }

    /** A setting changed: use what it now allows, and fetch what that leaves missing. */
    fun settingsChanged() {
        if (!started) return
        run {
            reload()
            updateIfDue()
        }
    }

    /**
     * Looks for newer data now, however recently that was done, and hands [report] the results on the client thread.
     * The caller has checked [HexNet.offline] and told the player.
     */
    fun update(report: (List<Result>) -> Unit) = run {
        val results = RepoSource.entries.filter(RepoConfig.settings::uses).map(::update)
        if (results.any { it.outcome == Outcome.UPDATED }) reload()
        Minecraft.getInstance().execute { report(results) }
    }

    /** When [source] was last seen to be current, in epoch milliseconds, or 0 for never. */
    fun checked(source: RepoSource): Long = store.checked(source)

    private fun updateIfDue() {
        if (!RepoConfig.settings.autoUpdate || HexNet.offline) return
        val now = System.currentTimeMillis()
        val due = RepoSource.entries.filter { source ->
            RepoConfig.settings.uses(source) &&
                    (source in missing || now - store.checked(source) >= CHECK_EVERY) &&
                    now - (failedAt[source] ?: 0L) >= RETRY_AFTER
        }
        if (due.map(::update).any { it.outcome == Outcome.UPDATED }) reload()
    }

    private fun update(source: RepoSource): Result {
        val stored = store.load(source)
        val before = stored?.takeUnless { it.outdated }
        val outcome = try {
            val latest = RepoFetcher.latest(source)
            if (latest == before?.commit) {
                store.touch(source)
                Outcome.CURRENT
            } else {
                val after = RepoFetcher.fetch(source, before, latest)
                store.save(source, after)
                LOGGER.info("{} is now at {}", source.title, latest)
                failedAt -= source
                return Result(source, Outcome.UPDATED, latest)
            }
        } catch (e: PrivacyModeException) {
            // Switched on while this was running. Not a failure, so nothing is held back for later.
            return Result(source, Outcome.UNREACHABLE, stored?.commit)
        } catch (e: RepoLimitedException) {
            LOGGER.info("{}: {}", source.title, e.message)
            Outcome.LIMITED
        } catch (e: IOException) {
            LOGGER.info("Could not update {}: {}", source.title, e.toString())
            Outcome.UNREACHABLE
        } catch (e: Exception) {
            LOGGER.warn("Could not update {}", source.title, e)
            Outcome.FAILED
        }
        if (outcome == Outcome.CURRENT) failedAt -= source else failedAt[source] = System.currentTimeMillis()
        return Result(source, outcome, stored?.commit)
    }

    private fun reload() {
        val snapshots = EnumMap<RepoSource, RepoSnapshot>(RepoSource::class.java)
        missing.clear()
        RepoSource.entries.filter(RepoConfig.settings::uses).forEach { source ->
            val snapshot = store.load(source)
            if (snapshot == null || snapshot.outdated) missing += source
            if (snapshot != null) snapshots[source] = snapshot
        }
        val fresh = if (snapshots.isEmpty()) SkyblockData.EMPTY else RepoParser.parse(snapshots)
        fresh.problems.forEach { LOGGER.warn("Unusable repository data: {}", it) }
        if (snapshots.isNotEmpty()) {
            LOGGER.info(
                "Skyblock data loaded: {} items, {} warps, {} islands", fresh.items.size, fresh.warpNames.size, fresh.islands.size,
            )
        }
        // Before anyone sees it, so that no screen ever has to wait for this.
        LiveItemStacks.prepare(fresh.items.all)
        data = fresh
        val installs = listeners.mapNotNull { prepare ->
            runCatching { prepare(fresh) }.onFailure { LOGGER.error("A feature could not use the new data", it) }.getOrNull()
        }
        Minecraft.getInstance().execute {
            installs.forEach { install ->
                runCatching { install() }.onFailure { LOGGER.error("A feature could not use the new data", it) }
            }
        }
    }

    private fun run(block: () -> Unit) = executor.execute { guarded(block) }

    /** One failing task must not stop the thread from running the next. */
    private fun guarded(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            LOGGER.error("Repository task failed", e)
        }
    }
}

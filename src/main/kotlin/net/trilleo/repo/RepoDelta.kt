package net.trilleo.repo

import com.google.gson.JsonObject

/**
 * What changed in a repository between two commits, as far as Hex cares.
 *
 * NotEnoughUpdates' archive is over twenty megabytes and changes most days, usually by a few dozen small files. Asking
 * GitHub which ones and fetching only those makes an ordinary update a few hundred kilobytes.
 */
class RepoDelta(val changed: Set<String>, val removed: Set<String>) {

    /** [before] with this applied. [fetched] holds the content of everything in [changed]. */
    fun apply(before: RepoSnapshot, commit: String, fetched: Map<String, ByteArray>): RepoSnapshot {
        check(fetched.keys.containsAll(changed)) { "a changed file is missing" }
        return RepoSnapshot(commit, before.files - removed + fetched)
    }

    companion object {
        /** Above this many files one archive is quicker, and kinder to GitHub, than fetching them singly. */
        const val MOST_FILES = 80

        /** GitHub lists this many files and then stops without saying so. */
        private const val LISTED = 300

        /**
         * Reads GitHub's comparison of two commits, or returns null when the whole archive is needed after all: too much
         * has changed, the list may be cut short, or history was rewritten and the older commit is not behind the newer.
         */
        fun parse(comparison: JsonObject, source: RepoSource): RepoDelta? {
            val status = comparison["status"]?.asString
            if (status == "identical") return RepoDelta(emptySet(), emptySet())
            if (status != "ahead") return null
            val files = comparison["files"]?.asJsonArray ?: return null
            if (files.size() >= LISTED) return null

            val changed = LinkedHashSet<String>()
            val removed = LinkedHashSet<String>()
            files.map { it.asJsonObject }.forEach { file ->
                val path = file["filename"].asString
                file["previous_filename"]?.asString?.let { removed += it }
                if (file["status"].asString == "removed") removed += path else changed += path
            }
            // A file can take the name another has just given up, so what exists now wins.
            val wanted = changed.filterTo(LinkedHashSet(), source::wants)
            if (wanted.size > MOST_FILES) return null
            return RepoDelta(wanted, removed.filterTo(LinkedHashSet()) { source.wants(it) && it !in wanted })
        }
    }
}

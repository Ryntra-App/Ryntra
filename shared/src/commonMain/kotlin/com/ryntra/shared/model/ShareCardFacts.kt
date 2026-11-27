package com.ryntra.shared.model

/** Facts a share card prints about a version, worded the same on every platform. */
object ShareCardFacts {
    private val releaseVersion = Regex("""^\d+(\.\d+)*$""")

    /**
     * The supported Minecraft range as "1.20.1–1.21.4". Modrinth does not promise an order
     * for `game_versions`, so releases are sorted by their numbers; snapshots and other
     * labels only count when there is no release at all.
     */
    fun gameVersionSpan(gameVersions: List<String>): String? {
        val releases = gameVersions.filter { releaseVersion.matches(it) }.distinct()
        if (releases.isEmpty()) return gameVersions.firstOrNull()
        val sorted = releases.sortedWith { left, right -> compareNumbered(left, right) }
        return if (sorted.size == 1) sorted.first() else "${sorted.first()}–${sorted.last()}"
    }

    /** Loaders as Modrinth labels them on a version page, at most [limit]. */
    fun loaderLabels(loaders: List<String>, limit: Int = 2): List<String> =
        loaders.take(limit).map { loader -> loader.replaceFirstChar(Char::uppercase) }

    /** Beta and alpha builds are flagged on the card; a plain release is not. */
    fun isPrerelease(version: ProjectVersion?): Boolean =
        version?.versionType == "beta" || version?.versionType == "alpha"

    private fun compareNumbered(left: String, right: String): Int {
        val a = left.split('.').map(String::toInt)
        val b = right.split('.').map(String::toInt)
        for (index in 0 until maxOf(a.size, b.size)) {
            val difference = a.getOrElse(index) { 0 } - b.getOrElse(index) { 0 }
            if (difference != 0) return difference
        }
        return 0
    }
}

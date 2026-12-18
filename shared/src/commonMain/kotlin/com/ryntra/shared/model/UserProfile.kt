package com.ryntra.shared.model

/** Someone's public Modrinth page: who they are, their projects and their teams. */
data class UserProfile(
    val account: Account,
    /** Projects the user is a member of, most downloaded first. */
    val projects: List<Project>,
    val organizations: List<Organization>,
) {
    val totalDownloads: Long get() = projects.sumOf { it.downloads }
    val totalFollowers: Long get() = projects.sumOf { it.followers }
}

/**
 * One person found for a Browse query. Modrinth has no user search, so people are found
 * two ways: the exact username, and the authors of projects that match the query.
 */
data class PersonResult(
    val account: Account,
    /** True when the query is this person's exact username. */
    val isExactMatch: Boolean,
    /** Projects of theirs that matched the query, as a hint of why they are listed. */
    val matchingProjects: Int,
)

object PeopleSearch {
    const val MAX_RESULTS = 8

    /**
     * Authors worth looking up for [query], best first: names containing the query lead,
     * then whoever has the most matching projects. The exact name is looked up on its own.
     */
    fun candidateAuthors(query: String, hits: List<ProjectSearchHit>): List<String> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return hits.mapNotNull { it.author?.takeIf(String::isNotBlank) }
            .groupingBy { it }
            .eachCount()
            .entries
            .filter { (author, _) -> author.lowercase() != needle }
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { (author, _) -> needle in author.lowercase() }
                    .thenByDescending { (_, count) -> count },
            )
            .map { it.key }
            .take(MAX_RESULTS)
    }

    fun matchingProjectCounts(hits: List<ProjectSearchHit>): Map<String, Int> =
        hits.mapNotNull { it.author?.lowercase() }.groupingBy { it }.eachCount()

    /** The exact match first, then the rest in the order they were ranked, without repeats. */
    fun merge(exact: Account?, authors: List<Account>, counts: Map<String, Int>): List<PersonResult> {
        val people = buildList {
            exact?.let { add(PersonResult(it, isExactMatch = true, matchingProjects = counts[it.username.lowercase()] ?: 0)) }
            authors.forEach { account ->
                add(PersonResult(account, isExactMatch = false, matchingProjects = counts[account.username.lowercase()] ?: 0))
            }
        }
        return people.distinctBy { it.account.id }.take(MAX_RESULTS)
    }
}

/**
 * Projects whose update notifications Ryntra keeps quiet. Modrinth has no per-project
 * setting, so this only applies to what Ryntra itself shows: its notification list badge
 * and the alerts it raises. Each entry holds both id and slug, because update links name
 * the project by slug while the follow list knows its id.
 */
object NotificationMutes {
    fun keysFor(project: Project): Set<String> = setOfNotNull(project.id, project.slug?.takeIf(String::isNotBlank))

    fun isMuted(notification: ModrinthNotification, mutedKeys: Set<String>): Boolean =
        notification.kind == ModrinthNotificationKind.ProjectUpdate &&
            isMutedLink(notification.link, mutedKeys)

    /** For pushes, which carry only the link the notification opens. */
    fun isMutedLink(link: String?, mutedKeys: Set<String>): Boolean {
        if (link.isNullOrBlank() || mutedKeys.isEmpty()) return false
        val project = ModrinthNotificationLink.parse(link)?.projectIdOrSlug ?: return false
        return project in mutedKeys
    }
}

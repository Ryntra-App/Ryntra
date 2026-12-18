package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserProfileTest {
    private fun hit(author: String, id: String) = ProjectSearchHit(projectId = id, title = id, author = author)

    @Test
    fun authorsNamedLikeTheQueryComeFirst() {
        val hits = listOf(hit("busy", "1"), hit("busy", "2"), hit("busy", "3"), hit("sodiumdev", "4"), hit("Sodium", "5"))
        assertEquals(listOf("sodiumdev", "busy"), PeopleSearch.candidateAuthors("sodium", hits))
    }

    @Test
    fun theExactNameLeadsAndPeopleAreNotRepeated() {
        val exact = Account(id = "1", username = "jelly")
        val people = PeopleSearch.merge(exact, listOf(Account(id = "1", username = "jelly"), Account(id = "2", username = "jellyfish")), emptyMap())
        assertEquals(listOf("jelly", "jellyfish"), people.map { it.account.username })
        assertTrue(people.first().isExactMatch)
    }

    @Test
    fun mutedProjectsSilenceOnlyTheirUpdates() {
        val muted = NotificationMutes.keysFor(Project(id = "AANobbMI", slug = "sodium", title = "Sodium"))
        fun note(type: String, link: String) =
            ModrinthNotification(id = "n", userId = "u", type = type, title = "", text = "", link = link, read = false, created = "")

        assertTrue(NotificationMutes.isMuted(note("project_update", "/mod/sodium/version/abc"), muted))
        assertTrue(NotificationMutes.isMuted(note("project_update", "/project/AANobbMI"), muted))
        assertFalse(NotificationMutes.isMuted(note("team_invite", "/mod/sodium"), muted))
        assertFalse(NotificationMutes.isMuted(note("project_update", "/mod/lithium/version/x"), muted))
    }
}

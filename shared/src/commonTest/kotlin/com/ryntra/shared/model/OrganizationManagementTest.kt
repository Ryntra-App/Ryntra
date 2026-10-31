package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OrganizationManagementTest {
    private val organization = Organization(
        id = "org1",
        slug = "acme",
        name = "Acme",
        description = "Mods by Acme",
        teamId = "team1",
    )

    @Test
    fun slugFromNameMatchesTheWebsite() {
        assertEquals("cool-mods-plus", OrganizationRules.slugFromName("  Cool Mods+ "))
        assertEquals("bobs-tools", OrganizationRules.slugFromName("Bob's  Tools!!"))
    }

    @Test
    fun slugAllowsOnlyUrlSafeCharacters() {
        assertTrue(OrganizationRules.isSlugValid("my.org_name-1"))
        assertFalse(OrganizationRules.isSlugValid("my org"))
        assertFalse(OrganizationRules.isSlugValid("ab"))
    }

    @Test
    fun problemsNameEveryFieldOutOfRange() {
        assertEquals(
            listOf(OrganizationFieldProblem.Name, OrganizationFieldProblem.Slug, OrganizationFieldProblem.Summary),
            OrganizationRules.problems(name = "A", slug = "a b", summary = "x"),
        )
        assertTrue(OrganizationRules.problems("Acme", "acme", "Mods by Acme").isEmpty())
    }

    @Test
    fun editCarriesOnlyChangedFields() {
        val edit = OrganizationEdit.between(organization, name = "Acme", slug = "acme-mods", summary = " Mods by Acme ")
        assertNull(edit.name)
        assertEquals("acme-mods", edit.slug)
        assertNull(edit.description)
        assertTrue(OrganizationEdit.between(organization, "Acme", "acme", "Mods by Acme").isEmpty)
    }

    @Test
    fun pendingInviteGrantsNothingButCanBeDeclined() {
        val member = ProjectMember(
            user = Account(id = "u1", username = "bob"),
            organizationPermissions = 0xFF,
            accepted = false,
        )
        val access = OrganizationAccess.of(listOf(member), "u1")
        assertTrue(access.isPendingInvite)
        assertFalse(access.canEditDetails)
        assertFalse(access.canLeave)
    }
}

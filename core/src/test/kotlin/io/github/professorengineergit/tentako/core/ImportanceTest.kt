package io.github.professorengineergit.tentako.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportanceTest {
    private fun n(title: String, reason: Reason, repo: String = "me/app", kind: SubjectKind = SubjectKind.PULL_REQUEST) =
        Notification("1", repo, title, kind, reason, true, 0, 1, "")

    @Test
    fun dependencyBotsGoDownEvenWhenTheyAskForReview() {
        listOf(
            "Bump io.coil-kt:coil from 3.3.0 to 3.4.0",
            "build(deps): bump actions/checkout from 4 to 5",
            "chore(deps): update dependency gradle to v9",
            "Update dependency androidx.compose:compose-bom to v2026.12.00",
            "Bump the gradle group across 1 directory with 3 updates",
        ).forEach { assertEquals(it, Importance.Tier.REST, Importance.tier(n(it, Reason.REVIEW_REQUESTED), "me")) }
    }

    @Test
    fun peopleAndOwnReposComeFirst() {
        assertEquals(Importance.Tier.NEEDS_YOU, Importance.tier(n("Fix crash", Reason.REVIEW_REQUESTED), "me"))
        assertEquals(Importance.Tier.YOURS, Importance.tier(n("App crashes on start", Reason.SUBSCRIBED, kind = SubjectKind.ISSUE), "me"))
        assertEquals(Importance.Tier.YOURS, Importance.tier(n("My PR", Reason.AUTHOR), "me"))
        assertEquals(Importance.Tier.REST, Importance.tier(n("Something", Reason.SUBSCRIBED, repo = "other/lib", kind = SubjectKind.ISSUE), "me"))
    }

    @Test
    fun ownerMatchIgnoresCase() {
        assertEquals(Importance.Tier.YOURS, Importance.tier(n("New issue", Reason.SUBSCRIBED, repo = "ProfessorEngineergit/tentako", kind = SubjectKind.ISSUE), "professorengineergit"))
    }

    @Test
    fun aBumpIssueIsNoBot() {
        assertEquals(Importance.Tier.YOURS, Importance.tier(n("Bump minSdk from 24 to 26?", Reason.SUBSCRIBED, kind = SubjectKind.ISSUE), "me"))
    }
}

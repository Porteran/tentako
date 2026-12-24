package io.github.professorengineergit.tentako.features.people

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.professorengineergit.tentako.background.ReleaseRules
import io.github.professorengineergit.tentako.background.WatchedRelease
import io.github.professorengineergit.tentako.screenshots.TestApplication
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = TestApplication::class)
class StarReleasesTest {
    private fun release(repo: String, tag: String, at: Long, name: String = "") = WatchedRelease(repo, tag, name, false, at, "https://github.com/$repo/releases/tag/$tag")

    @Test fun newestFirstOverAllRepositories() {
        val found = listOf(release("a/a", "v2", 30), release("a/a", "v1", 10), release("b/b", "v9", 20), release("a/a", "v2", 30))
        assertEquals(listOf("a/a@v2", "b/b@v9", "a/a@v1"), StarReleases.newestFirst(found).map { it.id })
    }

    @Test fun keepsGitHubsIdForTheNotes() {
        val body = """{"data":{"viewer":{"items":{"pageInfo":{"hasNextPage":true,"endCursor":"c1"},"nodes":[{"nameWithOwner":"a/a","releases":{"nodes":[
            {"id":"RE_1","name":null,"tagName":"v1","isPrerelease":false,"isDraft":false,"publishedAt":"2026-12-01T00:00:00Z","url":"https://github.com/a/a/releases/tag/v1"}
        ]}},null]}}}}"""
        val page = ReleaseRules.parsePage(body)
        assertEquals("RE_1", page.releases.single().node)
        assertEquals("c1", page.next)
    }

    @Test fun notesWithoutHeadingsAndMarks() {
        assertEquals(
            "Fixes & speed See #12",
            StarReleases.plainNotes("<h2 dir=\"auto\">What's\nchanged</h2>\n<ul>\n<li>Fixes &amp; <b>speed</b></li>\n</ul><p>See <a href=\"https://github.com/a/a/12\">#12</a></p>").replace("\u2022", "").trim(),
        )
        assertEquals("", StarReleases.plainNotes(""))
        assertEquals(mapOf("RE_1" to "Hi", "RE_2" to ""), StarReleases.parseNotes("""{"data":{"nodes":[{"id":"RE_1","shortDescriptionHTML":"<p>Hi</p>"},null,{},{"id":"RE_2","shortDescriptionHTML":null}]}}"""))
    }

    @Test fun titleNamesTheVersionOnce() {
        assertEquals("v1.2", releaseTitle(release("a/a", "v1.2", 0)))
        assertEquals("Ink 1.2", releaseTitle(release("a/a", "v1.2", 0, "Ink 1.2")))
        assertEquals("Calmer swipes · v1.2", releaseTitle(release("a/a", "v1.2", 0, "Calmer swipes")))
    }
}

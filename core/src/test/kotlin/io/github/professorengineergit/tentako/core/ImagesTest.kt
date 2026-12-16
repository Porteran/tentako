package io.github.professorengineergit.tentako.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ImagesTest {
    @Test fun usesGitHubsProxy() {
        val html = """<p><a href="x"><img src="https://camo.githubusercontent.com/abc?a=1&amp;b=2" data-canonical-src="https://img.example/b.svg?x=1&amp;y=2"></a></p>"""
        assertEquals(
            "![b](https://camo.githubusercontent.com/abc?a=1&b=2)",
            Images.proxied("![b](https://img.example/b.svg?x=1&y=2)", html),
        )
    }

    @Test fun turnsImagesIntoLinks() {
        assertEquals("[\uD83D\uDDBC logo](https://x/l.png)", Images.asLinks("![logo](https://x/l.png)"))
        assertEquals("[\uD83D\uDDBC image](https://x/a.svg)", Images.asLinks("<img src=\"https://x/a.svg\">"))
    }
}

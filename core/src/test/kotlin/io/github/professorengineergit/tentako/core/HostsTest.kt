package io.github.professorengineergit.tentako.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostsTest {
    @After fun reset() = Hosts.use(null)

    @Test fun normalizesServerAddresses() {
        assertEquals("https://ghe.example.com", Hosts.normalize("ghe.example.com"))
        assertEquals("https://ghe.example.com", Hosts.normalize("https://GHE.example.com/"))
        assertEquals("https://ghe.example.com:8443", Hosts.normalize("https://ghe.example.com:8443"))
        assertNull(Hosts.normalize("http://ghe.example.com"))
        assertNull(Hosts.normalize("github.com"))
        assertNull(Hosts.normalize("  "))
    }

    @Test fun enterpriseUsesItsOwnApiAndGraphql() {
        Hosts.use("ghe.example.com")
        assertTrue(Hosts.enterprise)
        assertEquals("https://ghe.example.com/api/v3", Hosts.api)
        assertEquals("https://ghe.example.com/api/graphql", Hosts.graphqlFor(Hosts.api))
        assertTrue(Hosts.isApiHost("ghe.example.com"))
        Hosts.use(null)
        assertFalse(Hosts.enterprise)
        assertEquals("https://api.github.com/graphql", Hosts.graphqlFor(Hosts.api))
        assertFalse(Hosts.isApiHost("ghe.example.com"))
    }

    @Test fun enterpriseLinksAreRecognized() {
        Hosts.use("ghe.example.com")
        assertEquals(Destination.Thread("acme/app", 3), GitHubLinks.route("https://ghe.example.com/acme/app/issues/3"))
        Hosts.use(null)
        assertTrue(GitHubLinks.route("https://ghe.example.com/acme/app/issues/3") is Destination.Web)
    }
}

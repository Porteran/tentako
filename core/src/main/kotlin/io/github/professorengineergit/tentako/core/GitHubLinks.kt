package io.github.professorengineergit.tentako.core

import java.net.URI

sealed interface Destination {
    /** [comment] from a `#issuecomment-123` link */
    data class Thread(val repository: String, val number: Int, val comment: Long? = null) : Destination
    data class Web(val url: String) : Destination
}

/** no native screen -> browser */
object GitHubLinks {
    private val owner = Regex("[A-Za-z0-9-]{1,39}")
    private val name = Regex("[A-Za-z0-9._-]{1,100}")

    fun isLogin(login: String): Boolean = owner.matches(login)

    /** anything else could send a signed-in request somewhere unintended */
    fun isRepository(repository: String): Boolean {
        val parts = repository.split('/')
        return parts.size == 2 && owner.matches(parts[0]) && name.matches(parts[1]) && parts[1] != "." && parts[1] != ".."
    }

    fun route(url: String): Destination {
        val web = Destination.Web(url)
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return web
        if (uri.scheme != "https" || uri.host?.lowercase().let { h -> h !in setOf("github.com", "www.github.com") && !(Hosts.enterprise && h == Hosts.webHost) }) return web
        val parts = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        if (parts.size != 4 || parts[2] !in setOf("issues", "pull")) return web
        val number = parts[3].toIntOrNull() ?: return web
        val repository = "${parts[0]}/${parts[1]}"
        val comment = uri.rawFragment?.let { Regex("""^issuecomment-(\d+)$""").find(it)?.groupValues?.get(1)?.toLongOrNull() }
        return if (isRepository(repository)) Destination.Thread(repository, number, comment) else web
    }

    /** first github.com link in shared text */
    fun findIn(text: String): String? =
        Regex("""https://(www\.)?github\.com/[^\s<>"')\]]+""").find(text)?.value?.trimEnd('.', ',', ';', ':', '!', '?')
}

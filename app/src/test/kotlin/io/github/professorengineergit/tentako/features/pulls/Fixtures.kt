package io.github.professorengineergit.tentako.features.pulls

/** JSON shaped like GitHub's answers, from src/test/resources/pulls. */
object Fixtures {
    fun read(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("pulls/$name")) { "Missing fixture $name" }.readText()
}

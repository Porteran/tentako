package io.github.professorengineergit.tentako.features.repos

import androidx.compose.runtime.Composable
import io.github.professorengineergit.tentako.features.Feature
import io.github.professorengineergit.tentako.ui.ComingSoon
import io.github.professorengineergit.tentako.ui.MainViewModel

object ReposFeature : Feature {
    override val id = "repos"

    @Composable
    override fun Screen(path: List<String>, main: MainViewModel) = ComingSoon(main)
}

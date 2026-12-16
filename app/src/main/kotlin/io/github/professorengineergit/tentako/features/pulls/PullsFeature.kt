package io.github.professorengineergit.tentako.features.pulls

import androidx.compose.runtime.Composable
import io.github.professorengineergit.tentako.features.Feature
import io.github.professorengineergit.tentako.ui.ComingSoon
import io.github.professorengineergit.tentako.ui.MainViewModel

object PullsFeature : Feature {
    override val id = "pulls"

    @Composable
    override fun Screen(path: List<String>, main: MainViewModel) = ComingSoon(main)
}

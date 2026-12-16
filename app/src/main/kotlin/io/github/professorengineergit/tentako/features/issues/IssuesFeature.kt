package io.github.professorengineergit.tentako.features.issues

import androidx.compose.runtime.Composable
import io.github.professorengineergit.tentako.features.Feature
import io.github.professorengineergit.tentako.ui.ComingSoon
import io.github.professorengineergit.tentako.ui.MainViewModel

object IssuesFeature : Feature {
    override val id = "issues"

    @Composable
    override fun Screen(path: List<String>, main: MainViewModel) = ComingSoon(main)
}

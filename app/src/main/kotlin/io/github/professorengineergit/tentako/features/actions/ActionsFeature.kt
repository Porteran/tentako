package io.github.professorengineergit.tentako.features.actions

import androidx.compose.runtime.Composable
import io.github.professorengineergit.tentako.features.Feature
import io.github.professorengineergit.tentako.ui.ComingSoon
import io.github.professorengineergit.tentako.ui.MainViewModel

object ActionsFeature : Feature {
    override val id = "actions"

    @Composable
    override fun Screen(path: List<String>, main: MainViewModel) = ComingSoon(main)
}

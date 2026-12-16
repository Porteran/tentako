package io.github.professorengineergit.tentako.features.people

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.features.Feature
import io.github.professorengineergit.tentako.ui.MainViewModel
import io.github.professorengineergit.tentako.ui.Route
import io.github.professorengineergit.tentako.ui.ScreenScaffold

/** The "You" tab: profile, your repositories and stars, gists, organisations, and settings. */
object PeopleFeature : Feature {
    override val id = "people"

    @Composable
    override fun Screen(path: List<String>, main: MainViewModel) {
        ScreenScaffold(stringResource(R.string.tab_you), main) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.tab_settings)) },
                    leadingContent = { Icon(Icons.Outlined.Settings, null) },
                    modifier = Modifier.clickable { main.navigate(Route.Settings) },
                )
            }
        }
    }
}

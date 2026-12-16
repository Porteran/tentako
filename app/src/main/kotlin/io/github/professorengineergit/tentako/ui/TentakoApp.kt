package io.github.professorengineergit.tentako.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import io.github.professorengineergit.tentako.AppViewModel
import io.github.professorengineergit.tentako.Screen
import io.github.professorengineergit.tentako.openInBrowser

@Composable
fun TentakoApp(model: AppViewModel) {
    val context = LocalContext.current
    LaunchedEffect(model.webLink) {
        model.webLink?.let {
            openInBrowser(context, it)
            model.webLink = null
        }
    }
    // Links inside markdown go through the same router as every other link.
    val links = remember(model) {
        object : UriHandler {
            override fun openUri(uri: String) = model.openLink(uri)
        }
    }
    TentakoTheme {
        CompositionLocalProvider(LocalUriHandler provides links) {
        when (val screen = model.screen) {
            Screen.SignIn -> SignInScreen(model)
            Screen.Inbox -> InboxScreen(model)
            is Screen.Detail -> {
                BackHandler(onBack = model::back)
                DetailScreen(model, screen)
            }
        }
        }
    }
}

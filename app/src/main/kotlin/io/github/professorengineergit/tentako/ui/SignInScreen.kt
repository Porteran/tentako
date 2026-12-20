package io.github.professorengineergit.tentako.ui

import io.github.professorengineergit.tentako.core.Hosts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.professorengineergit.tentako.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SignInScreen(main: MainViewModel, modifier: Modifier = Modifier, adding: Boolean = false) {
    // not saved across process death on purpose: keeps the token out of saved state
    var token by remember { mutableStateOf("") }
    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)

        val code = main.deviceCode
        if (code != null) {
            Text(stringResource(R.string.enter_code))
            SelectionContainer { Text(code.userCode, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold) }
            val context = androidx.compose.ui.platform.LocalContext.current
            Button(onClick = {
                // GitHub's page wants the code typed in, so have it ready on the clipboard
                val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("GitHub code", code.userCode))
                if (android.os.Build.VERSION.SDK_INT < 33) {
                    android.widget.Toast.makeText(context, R.string.signin_code_copied, android.widget.Toast.LENGTH_SHORT).show()
                }
                main.webLink = code.verificationUri
            }) { Text(stringResource(R.string.open_github)) }
            LoadingIndicator()
            TextButton(onClick = main::cancelSignIn) { Text(stringResource(R.string.cancel)) }
            return@Column
        }
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.signin_how_title), style = MaterialTheme.typography.titleSmall)
                Text("1. " + stringResource(R.string.signin_how_1), style = MaterialTheme.typography.bodyMedium)
                Text("2. " + stringResource(R.string.signin_how_2), style = MaterialTheme.typography.bodyMedium)
                Text("3. " + stringResource(R.string.signin_how_3), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (main.canUseBrowserSignIn) {
            Button(onClick = main::signInWithBrowser, enabled = !main.signingIn) { Text(stringResource(R.string.sign_in)) }
        }
        Column(Modifier.widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(
                shape = MaterialTheme.shapes.extraLarge, colors = softFieldColors(),
                value = token,
                onValueChange = { token = it },
                label = { Text(stringResource(R.string.token_label)) },
                supportingText = { Text(stringResource(R.string.token_help)) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            // GitHub Enterprise Server: token only, browser sign-in needs an app registered on that server
            var enterprise by remember { mutableStateOf(false) }
            var server by remember { mutableStateOf("") }
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                    .toggleable(enterprise, role = androidx.compose.ui.semantics.Role.Switch) { enterprise = it }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.signin_enterprise), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                androidx.compose.material3.Switch(enterprise, null)
            }
            if (enterprise) TextField(
                shape = MaterialTheme.shapes.extraLarge, colors = softFieldColors(),
                value = server, onValueChange = { server = it },
                label = { Text(stringResource(R.string.signin_enterprise_server)) },
                supportingText = { Text(stringResource(R.string.signin_enterprise_help)) },
                isError = server.isNotBlank() && io.github.professorengineergit.tentako.core.Hosts.normalize(server) == null,
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            FilledTonalButton(
                onClick = { main.useToken(token, server.takeIf { enterprise }) },
                enabled = token.isNotBlank() && !main.signingIn,
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.use_token)) }
            FilledTonalButton(onClick = {
                val base = io.github.professorengineergit.tentako.core.Hosts.normalize(server.takeIf { enterprise }) ?: Hosts.web
                main.webLink = base + NEW_TOKEN_PATH
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.create_token)) }
        }
        if (main.signingIn) LoadingIndicator()
        main.signInError?.let { Text(it.message(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        if (!adding) TextButton(onClick = main::startDemo) { Text(stringResource(R.string.try_demo)) }
        if (!adding) TextButton(onClick = main::startGuest) { Text(stringResource(R.string.guest_browse)) }
    }
}

private const val NEW_TOKEN_PATH = "/settings/tokens/new?description=Tentako&scopes=notifications,repo,read:org,user,gist,workflow,security_events,project"

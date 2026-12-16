package io.github.professorengineergit.tentako.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.professorengineergit.tentako.AppViewModel
import io.github.professorengineergit.tentako.R

@Composable
fun SignInScreen(model: AppViewModel) {
    // Deliberately not saved across process death: the token stays out of the saved state.
    var token by remember { mutableStateOf("") }
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium)
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyLarge)

            val code = model.deviceCode
            if (code != null) {
                Text(stringResource(R.string.enter_code))
                SelectionContainer { Text(code.userCode, style = MaterialTheme.typography.headlineLarge) }
                Button(onClick = { model.webLink = code.verificationUri }) { Text(stringResource(R.string.open_github)) }
                CircularProgressIndicator()
            } else {
                Button(onClick = model::signInWithBrowser, enabled = model.canUseBrowserSignIn && !model.signingIn) {
                    Text(stringResource(R.string.sign_in))
                }
                if (!model.canUseBrowserSignIn) {
                    Text(stringResource(R.string.sign_in_unavailable), style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(stringResource(R.string.token_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { model.useToken(token) }, enabled = token.isNotBlank() && !model.signingIn) {
                    Text(stringResource(R.string.use_token))
                }
                if (model.signingIn) CircularProgressIndicator()
            }
            model.signInError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = model::startDemo) { Text(stringResource(R.string.try_demo)) }
        }
    }
}

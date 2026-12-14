package name.dallastella.kaladroid.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import name.dallastella.kaladroid.R
import name.dallastella.kaladroid.api.ApiException
import name.dallastella.kaladroid.api.LocalNetwork

@Composable
fun SignInScreen(model: SignInViewModel, modifier: Modifier = Modifier) {
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { model.connect() }
    LaunchedEffect(model.askLocalNetwork) {
        if (model.askLocalNetwork) permission.launch(LocalNetwork.PERMISSION)
    }
    SignInForm(
        serverUrl = model.serverUrl,
        token = model.token,
        error = model.error,
        busy = model.busy,
        onSubmit = model::signIn,
        modifier = modifier,
    )
}

@Composable
private fun SignInForm(
    serverUrl: TextFieldState,
    token: TextFieldState,
    error: SignInError?,
    busy: Boolean,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.sign_in_title), style = MaterialTheme.typography.headlineMedium)
            ServerUrlField(serverUrl, error, enabled = !busy)
            TokenField(token, error, enabled = !busy, onSubmit)
            if (error is SignInError.Failed) {
                Text(
                    errorText(LocalResources.current, error.cause),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                )
                if (error.cause is ApiException.LocalNetworkBlocked) AppSettingsButton()
            }
            Button(onClick = onSubmit, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (busy) R.string.signing_in else R.string.sign_in))
            }
        }
    }
}

@Composable
private fun ServerUrlField(state: TextFieldState, error: SignInError?, enabled: Boolean) {
    val problem = when (error) {
        SignInError.InvalidUrl -> R.string.error_invalid_url
        SignInError.InsecureUrl -> R.string.error_insecure_url
        else -> null
    }
    OutlinedTextField(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(stringResource(R.string.server_url)) },
        placeholder = { Text(stringResource(R.string.server_url_example)) },
        supportingText = problem?.let { { Text(stringResource(it)) } },
        isError = problem != null,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
    )
}

@Composable
private fun TokenField(state: TextFieldState, error: SignInError?, enabled: Boolean, onSubmit: () -> Unit) {
    var visible by rememberSaveable { mutableStateOf(false) }
    val invalid = error == SignInError.InvalidToken
    OutlinedSecureTextField(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(stringResource(R.string.token)) },
        supportingText = { Text(stringResource(if (invalid) R.string.error_invalid_token else R.string.token_help)) },
        trailingIcon = {
            TextButton(onClick = { visible = !visible }) {
                Text(stringResource(if (visible) R.string.hide else R.string.show))
            }
        },
        isError = invalid,
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
        onKeyboardAction = { onSubmit() },
    )
}

@Preview
@Composable
private fun SignInFormPreview() {
    KaladroidTheme {
        SignInForm(TextFieldState("kala.example.com"), TextFieldState(), SignInError.InvalidToken, busy = false, {})
    }
}

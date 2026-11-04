package uz.ttpu.inventar.android.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.presentation.login.LoginStage
import uz.ttpu.inventar.presentation.login.LoginUiState
import uz.ttpu.inventar.presentation.login.LoginViewModel

/** Plain callbacks so the screen can be previewed and UI-tested without a ViewModel. */
data class LoginActions(
    val onUsername: (String) -> Unit = {},
    val onPassword: (String) -> Unit = {},
    val onCode: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onBack: () -> Unit = {},
)

@Composable
fun LoginRoute(logoutReason: AppError?, viewModel: LoginViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LoginScreen(
        state = state,
        logoutReason = logoutReason,
        actions = LoginActions(
            onUsername = viewModel::onUsernameChanged,
            onPassword = viewModel::onPasswordChanged,
            onCode = viewModel::onCodeChanged,
            onSubmit = viewModel::submit,
            onBack = viewModel::backToCredentials,
        ),
    )
}

@Composable
fun LoginScreen(state: LoginUiState, logoutReason: AppError?, actions: LoginActions, modifier: Modifier = Modifier) {
    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            when (state.stage) {
                LoginStage.CREDENTIALS -> CredentialsStep(state, actions)
                LoginStage.TWO_FACTOR -> TwoFactorStep(state, actions)
            }

            // Server error for this attempt wins; otherwise explain why we were logged out (expired, revoked).
            (state.error ?: logoutReason)?.let { error ->
                Text(
                    text = error.text(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .testTag("loginError")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            Button(
                onClick = actions.onSubmit,
                enabled = state.canSubmit,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("loginSubmit"),
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        stringResource(
                            if (state.stage == LoginStage.CREDENTIALS) R.string.login_submit else R.string.login_2fa_submit,
                        ),
                    )
                }
            }
            if (state.stage == LoginStage.TWO_FACTOR) {
                TextButton(onClick = actions.onBack, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_back))
                }
            }
        }
    }
}

@Composable
private fun CredentialsStep(state: LoginUiState, actions: LoginActions) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    Text(stringResource(R.string.login_subtitle), style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        value = state.username,
        onValueChange = actions.onUsername,
        label = { Text(stringResource(R.string.login_username)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("loginUsername"),
    )
    OutlinedTextField(
        value = state.password,
        onValueChange = actions.onPassword,
        label = { Text(stringResource(R.string.login_password)) },
        singleLine = true,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { actions.onSubmit() }),
        trailingIcon = {
            TextButton(onClick = { passwordVisible = !passwordVisible }) {
                Text(stringResource(if (passwordVisible) R.string.login_hide_password else R.string.login_show_password))
            }
        },
        modifier = Modifier.fillMaxWidth().testTag("loginPassword"),
    )
}

@Composable
private fun TwoFactorStep(state: LoginUiState, actions: LoginActions) {
    Text(stringResource(R.string.login_2fa_title), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.login_2fa_hint), style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        value = state.code,
        onValueChange = actions.onCode,
        label = { Text(stringResource(R.string.login_2fa_code)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { actions.onSubmit() }),
        modifier = Modifier.fillMaxWidth().testTag("loginCode"),
    )
}

@Preview(showBackground = true)
@Composable
private fun LoginPreview() {
    InventarTheme {
        LoginScreen(
            state = LoginUiState(username = "jkarimov", error = AppError.InvalidCredentials),
            logoutReason = null,
            actions = LoginActions(),
        )
    }
}

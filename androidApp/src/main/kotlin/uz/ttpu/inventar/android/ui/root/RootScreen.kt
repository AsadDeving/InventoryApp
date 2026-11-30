package uz.ttpu.inventar.android.ui.root

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.platform.BiometricAuth
import uz.ttpu.inventar.android.ui.login.LoginRoute
import uz.ttpu.inventar.android.ui.login.PinLockScreen
import uz.ttpu.inventar.android.ui.shell.MainShell
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.domain.settings.UserSettingsRepository
import uz.ttpu.inventar.presentation.root.RootViewModel

/** Splash → login → optional PIN/biometric gate (FT-14.6) → app, driven by SessionState. */
@Composable
fun RootRoute(
    viewModel: RootViewModel,
    settingsRepository: UserSettingsRepository = koinInject(),
) {
    val session by viewModel.state.collectAsStateWithLifecycle()
    val settings by settingsRepository.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var pinLocked by rememberSaveable { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var wasBackgrounded by rememberSaveable { mutableStateOf(false) }

    // NFT-3.6: coming back after N idle minutes ends the session; FT-14.6: returning from background asks for PIN if enabled.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (session is SessionState.LoggedIn) wasBackgrounded = true
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.onAppForegrounded()
        if (wasBackgrounded && session is SessionState.LoggedIn && settings.pinEnabled) {
            pinLocked = true
            pinError = null
        }
        wasBackgrounded = false
    }

    LaunchedEffect(session) {
        if (session !is SessionState.LoggedIn) {
            pinLocked = false
            pinError = null
        }
    }

    val wrongPinMsg = stringResource(R.string.pin_wrong_error)
    val bioTitle = stringResource(R.string.pin_biometric_title)
    val bioSub = stringResource(R.string.pin_biometric_subtitle)
    val bioCancel = stringResource(R.string.il_cancel)
    val bioUnavailable = stringResource(R.string.pin_biometric_unavailable)
    val bioFailed = stringResource(R.string.pin_biometric_failed)

    when (val s = session) {
        SessionState.Checking -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is SessionState.LoggedOut -> LoginRoute(logoutReason = s.reason)
        is SessionState.LoggedIn -> {
            if (pinLocked && settings.pinEnabled) {
                PinLockScreen(
                    timeoutMinutes = s.user.sessionTimeoutMinutes,
                    biometricEnabled = settings.biometricEnabled,
                    errorMessage = pinError,
                    onSwitchToCredentials = {
                        pinLocked = false
                        pinError = null
                        viewModel.logout()
                    },
                    onPinSubmitted = { pin ->
                        if (settingsRepository.verifyPin(pin)) {
                            pinLocked = false
                            pinError = null
                        } else {
                            pinError = wrongPinMsg
                        }
                    },
                    onBiometricClick = {
                        pinError = null
                        BiometricAuth.authenticate(
                            context = context,
                            title = bioTitle,
                            subtitle = bioSub,
                            negativeButtonText = bioCancel,
                            onSuccess = {
                                pinLocked = false
                                pinError = null
                            },
                            onUnavailable = { pinError = bioUnavailable },
                            onError = { pinError = bioFailed },
                        )
                    },
                )
            } else {
                MainShell(
                    user = s.user,
                    onLogout = viewModel::logout,
                    onLockNow = {
                        if (settings.pinEnabled) {
                            pinError = null
                            pinLocked = true
                        }
                    },
                )
            }
        }
    }
}

package uz.ttpu.inventar.android.ui.root

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.ttpu.inventar.android.ui.login.LoginRoute
import uz.ttpu.inventar.android.ui.shell.MainShell
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.presentation.root.RootViewModel

/** Splash → login → app, driven only by the shared SessionState. */
@Composable
fun RootRoute(viewModel: RootViewModel) {
    val session by viewModel.state.collectAsStateWithLifecycle()

    // NFT-3.6: coming back after N idle minutes ends the session.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAppForegrounded() }

    when (val s = session) {
        SessionState.Checking -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is SessionState.LoggedOut -> LoginRoute(logoutReason = s.reason)
        is SessionState.LoggedIn -> MainShell(user = s.user, onLogout = viewModel::logout)
    }
}

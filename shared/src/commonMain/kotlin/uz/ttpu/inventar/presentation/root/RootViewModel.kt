package uz.ttpu.inventar.presentation.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.domain.auth.SessionState

/**
 * Top of the app: decides between splash, login and the main shell from [SessionState].
 * Also forwards lifecycle signals for the NFT-3.6 inactivity timeout.
 */
class RootViewModel(private val session: SessionRepository) : ViewModel() {

    val state: StateFlow<SessionState> = session.state

    init {
        viewModelScope.launch { session.restore() }
    }

    fun onAppForegrounded() {
        viewModelScope.launch { session.checkInactivity() }
    }

    fun onUserInteraction() = session.onUserActivity()

    fun logout() {
        viewModelScope.launch { session.logout() }
    }
}

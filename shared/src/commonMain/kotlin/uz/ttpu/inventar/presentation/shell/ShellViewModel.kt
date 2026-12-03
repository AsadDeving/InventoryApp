package uz.ttpu.inventar.presentation.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import uz.ttpu.inventar.domain.push.PushDestination
import uz.ttpu.inventar.domain.push.PushInbox

data class ShellUiState(
    /** A notification the user tapped; the shell navigates there, then calls [ShellViewModel.consumed]. */
    val destination: PushDestination? = null,
)

/** K3.6: routes notification taps (FT-13.x) inside the logged-in shell. */
class ShellViewModel(private val inbox: PushInbox) : ViewModel() {
    val state: StateFlow<ShellUiState> = inbox.pending
        .map { ShellUiState(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ShellUiState(inbox.pending.value))

    fun consumed() = inbox.consume()

    /** Which tab a destination opens; item cards open over the Scan tab. */
    fun tabFor(destination: PushDestination, tabs: List<MainTab>): MainTab = when (destination) {
        PushDestination.Tasks -> MainTab.TASKS
        PushDestination.MyProperty -> if (MainTab.MY_PROPERTY in tabs) MainTab.MY_PROPERTY else MainTab.HOME
        is PushDestination.Item -> if (MainTab.SCAN in tabs) MainTab.SCAN else MainTab.HOME
        is PushDestination.CountingSession -> if (MainTab.COUNTING in tabs) MainTab.COUNTING else MainTab.TASKS
    }
}

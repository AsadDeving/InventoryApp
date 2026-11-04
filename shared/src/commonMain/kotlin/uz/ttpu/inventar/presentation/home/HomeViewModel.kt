package uz.ttpu.inventar.presentation.home

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uz.ttpu.inventar.core.AppInfo
import uz.ttpu.inventar.platform.Platform

/** Everything the home shell screen draws. One immutable state object per screen (module rule). */
data class HomeUiState(
    val appName: String,
    val greeting: String,
    val platformLine: String,
)

/**
 * K1.1 shell screen: proves Android (Compose) and iOS (SwiftUI via SKIE later) can drive
 * UI from a ViewModel that lives in commonMain. Real home content arrives with K1.4 (role-based nav).
 */
class HomeViewModel(platform: Platform) : ViewModel() {

    private val _state = MutableStateFlow(
        HomeUiState(
            appName = AppInfo.NAME,
            greeting = "Salom!",
            platformLine = "${platform.name} ${platform.osVersion}",
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
}

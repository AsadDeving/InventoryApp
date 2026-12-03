package uz.ttpu.inventar.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.domain.counting.CountingRepository
import uz.ttpu.inventar.domain.settings.UserSettings
import uz.ttpu.inventar.domain.settings.UserSettingsRepository
import uz.ttpu.inventar.domain.sync.OutboxRepository
import uz.ttpu.inventar.domain.sync.SyncScheduler

data class ProfileUiState(
    val settings: UserSettings = UserSettings(),
    val pendingUploads: Long = 0,
    val downloadedSessions: Int = 0,
    val syncing: Boolean = false,
)

/**
 * Presentation state and actions for `Mobile / Profil` (Figma 65:5331).
 * Depends strictly on domain interfaces in accordance with Clean Architecture.
 */
class ProfileViewModel(
    private val settingsRepository: UserSettingsRepository,
    private val countingRepository: CountingRepository,
    outboxRepository: OutboxRepository,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {

    private val syncingFlow = MutableStateFlow(false)

    val state: StateFlow<ProfileUiState> = combine(
        settingsRepository.settings,
        outboxRepository.pendingCount(),
        countingRepository.localSessions(),
        syncingFlow,
    ) { settings, pending, sessions, syncing ->
        ProfileUiState(
            settings = settings,
            pendingUploads = pending,
            downloadedSessions = sessions.count { it.downloaded },
            syncing = syncing,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState(settings = settingsRepository.settings.value))

    fun onToggleInApp(enabled: Boolean) = settingsRepository.setNotifyInApp(enabled)
    fun onToggleTelegram(enabled: Boolean) = settingsRepository.setNotifyTelegram(enabled)
    fun onToggleEmail(enabled: Boolean) = settingsRepository.setNotifyEmail(enabled)
    fun onTogglePin(enabled: Boolean) = settingsRepository.setPinEnabled(enabled)
    fun onToggleBiometric(enabled: Boolean) = settingsRepository.setBiometricEnabled(enabled)
    fun onChangePin(pin: String) {
        if (pin.length == 4 && pin.all { it.isDigit() }) {
            settingsRepository.setPinCode(pin)
        }
    }

    fun onRefreshOfflineCache() {
        viewModelScope.launch {
            syncingFlow.update { true }
            syncScheduler.syncNow()
            countingRepository.refreshSessions()
            syncingFlow.update { false }
        }
    }
}

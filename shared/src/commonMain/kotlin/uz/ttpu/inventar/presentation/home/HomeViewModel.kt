package uz.ttpu.inventar.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppInfo
import uz.ttpu.inventar.domain.approval.Approval
import uz.ttpu.inventar.domain.approval.ApprovalRepository
import uz.ttpu.inventar.domain.counting.CountingRepository
import uz.ttpu.inventar.domain.counting.CountingSession
import uz.ttpu.inventar.domain.counting.RoomProgress
import uz.ttpu.inventar.domain.movement.MovementRepository
import uz.ttpu.inventar.domain.movement.PendingAcceptance
import uz.ttpu.inventar.platform.Platform

data class HomeUiState(
    val appName: String = AppInfo.NAME,
    val greeting: String = "Salom!",
    val platformLine: String = "",
    val activeSession: CountingSession? = null,
    val assignedRooms: List<RoomProgress> = emptyList(),
    val pendingApprovals: List<Approval> = emptyList(),
    val pendingAcceptances: List<PendingAcceptance> = emptyList(),
) {
    val totalPendingTasks: Int
        get() = pendingApprovals.size + pendingAcceptances.size
}

class HomeViewModel(
    platform: Platform,
    private val countingRepository: CountingRepository? = null,
    private val approvalRepository: ApprovalRepository? = null,
    private val movementRepository: MovementRepository? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(
        HomeUiState(
            platformLine = "${platform.name} ${platform.osVersion}",
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        if (countingRepository != null || approvalRepository != null || movementRepository != null) {
            refresh()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            countingRepository?.let { repo ->
                val sessions = repo.localSessions().firstOrNull().orEmpty().ifEmpty {
                    repo.refreshSessions().getOrDefault(emptyList())
                }
                val active = sessions.firstOrNull()
                val rooms = if (active != null) repo.rooms(active.id).firstOrNull().orEmpty() else emptyList()
                _state.update { it.copy(activeSession = active, assignedRooms = rooms) }
            }
            approvalRepository?.pending()?.onSuccess { list ->
                _state.update { it.copy(pendingApprovals = list) }
            }
            movementRepository?.pendingAcceptances()?.onSuccess { list ->
                _state.update { it.copy(pendingAcceptances = list) }
            }
        }
    }
}

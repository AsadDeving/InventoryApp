package uz.ttpu.inventar.presentation.counting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.sync.ConflictRepository
import uz.ttpu.inventar.domain.sync.SessionConflict
import kotlin.uuid.Uuid

data class ConflictsUiState(
    val loading: Boolean = true,
    val conflicts: List<SessionConflict> = emptyList(),
    val busyId: String? = null,
    val error: AppError? = null,
)

/**
 * K4.3 / FT-9.7: the commission chair sees items that two members recorded differently
 * (other room, other condition) and picks the right version. Online: the server holds every
 * member's version. Each decision keeps its client UUID until the server answers (idempotent retry).
 */
class ConflictsViewModel(private val repo: ConflictRepository) : ViewModel() {
    private val _state = MutableStateFlow(ConflictsUiState())
    val state: StateFlow<ConflictsUiState> = _state.asStateFlow()
    private var sessionId: String? = null
    private val clientIds = mutableMapOf<String, String>()

    fun load(sessionId: String) {
        this.sessionId = sessionId
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            repo.list(sessionId).fold(
                onSuccess = { list -> _state.update { it.copy(loading = false, conflicts = list) } },
                onFailure = { e -> _state.update { it.copy(loading = false, error = e.asAppError()) } },
            )
        }
    }

    fun choose(conflict: SessionConflict, optionId: String) {
        if (_state.value.busyId != null) return
        val clientId = clientIds.getOrPut(conflict.id) { Uuid.random().toString() }
        _state.update { it.copy(busyId = conflict.id, error = null) }
        viewModelScope.launch {
            repo.resolve(conflict.id, optionId, clientId).fold(
                onSuccess = {
                    clientIds.remove(conflict.id)
                    _state.update { st -> st.copy(busyId = null, conflicts = st.conflicts.filterNot { it.id == conflict.id }) }
                },
                onFailure = { e -> _state.update { it.copy(busyId = null, error = e.asAppError()) } },
            )
        }
    }
}

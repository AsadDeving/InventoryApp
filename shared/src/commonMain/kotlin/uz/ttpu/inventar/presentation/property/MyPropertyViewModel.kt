package uz.ttpu.inventar.presentation.property

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.movement.MovementRepository
import uz.ttpu.inventar.domain.property.PropertyFilter
import uz.ttpu.inventar.domain.property.PropertyRepository
import uz.ttpu.inventar.domain.property.StatusCount

data class MyPropertyUiState(
    val loading: Boolean = true,
    val all: List<ItemSummary> = emptyList(),
    val visible: List<ItemSummary> = emptyList(),
    val counts: List<StatusCount> = emptyList(),
    val filter: AccountStatus? = null,
    val query: String = "",
    /** FT-14.1: "kutilayotgan tasdiqlar" — items issued to me that I haven't confirmed yet. */
    val pendingAcceptances: Int = 0,
    val error: AppError? = null,
)

/**
 * K3.4 / FT-14.1 "Mening mulkim": items I am responsible for, their status, and how many
 * acceptances are waiting for me. Filtering is local (the list is small: one person's items).
 */
class MyPropertyViewModel(
    private val property: PropertyRepository,
    private val movements: MovementRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MyPropertyUiState())
    val state: StateFlow<MyPropertyUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val pending = async { movements.pendingAcceptances() }
            val items = property.myItems()
            // A failed pending count must not hide the list; it only keeps the old badge.
            val pendingCount = pending.await().getOrNull()?.size ?: _state.value.pendingAcceptances
            items.fold(
                onSuccess = { list -> _state.update { recompute(it.copy(loading = false, all = list, pendingAcceptances = pendingCount)) } },
                onFailure = { e -> _state.update { it.copy(loading = false, error = e.asAppError(), pendingAcceptances = pendingCount) } },
            )
        }
    }

    /** Tapping the active chip again clears the filter. */
    fun onFilter(status: AccountStatus?) = _state.update { recompute(it.copy(filter = if (it.filter == status) null else status)) }

    fun onQuery(value: String) = _state.update { recompute(it.copy(query = value)) }

    private fun recompute(s: MyPropertyUiState) =
        s.copy(visible = PropertyFilter.apply(s.all, s.filter, s.query), counts = PropertyFilter.counts(s.all))
}

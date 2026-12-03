package uz.ttpu.inventar.presentation.item

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.item.HistoryEntry
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemRepository
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.core.asAppError

sealed class ItemCardUiState {
    data object Idle : ItemCardUiState()
    data object Loading : ItemCardUiState()
    data class Loaded(val card: ItemCard, val history: List<HistoryEntry>, val fromCache: Boolean) : ItemCardUiState()

    /** FT-9.6: a typed number matched several items; the user picks one. */
    data class Choose(val matches: List<ItemSummary>) : ItemCardUiState()
    data class NotFound(val query: String) : ItemCardUiState()
    data class Error(val error: AppError, val target: ScanTarget) : ItemCardUiState()
}

/** K2.2 / FT-8.1: open the item card from a scan or a typed inventory/serial number. */
class ItemCardViewModel(private val items: ItemRepository) : ViewModel() {

    private val _state = MutableStateFlow<ItemCardUiState>(ItemCardUiState.Idle)
    val state: StateFlow<ItemCardUiState> = _state.asStateFlow()
    private var job: Job? = null

    fun open(target: ScanTarget) {
        job?.cancel()
        _state.value = ItemCardUiState.Loading
        job = viewModelScope.launch {
            _state.value = when (target) {
                is ScanTarget.Item -> loadCard(target.id, target)
                is ScanTarget.InventoryNumber -> items.findByNumber(target.value).fold(
                    onSuccess = { matches ->
                        when (matches.size) {
                            0 -> ItemCardUiState.NotFound(target.value)
                            1 -> loadCard(matches.single().id, target)
                            else -> ItemCardUiState.Choose(matches)
                        }
                    },
                    onFailure = { ItemCardUiState.Error(it.asAppError(), target) },
                )
                // Room cards (FT-8.4) come with initial labeling / counting (K2.4, K4.2).
                is ScanTarget.Room -> ItemCardUiState.NotFound(target.id)
            }
        }
    }

    fun choose(match: ItemSummary) = open(ScanTarget.Item(match.id))

    fun retry() {
        (_state.value as? ItemCardUiState.Error)?.let { open(it.target) }
    }

    fun close() {
        job?.cancel()
        _state.value = ItemCardUiState.Idle
    }

    private suspend fun loadCard(id: String, target: ScanTarget): ItemCardUiState =
        items.load(id).fold(
            onSuccess = { ItemCardUiState.Loaded(it.card, it.history, it.fromCache) },
            onFailure = { failure ->
                when (val error = failure.asAppError()) {
                    AppError.NotFound -> ItemCardUiState.NotFound(id)
                    else -> ItemCardUiState.Error(error, target)
                }
            },
        )
}

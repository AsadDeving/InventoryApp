package uz.ttpu.inventar.presentation.writeoff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemRepository
import uz.ttpu.inventar.domain.writeoff.WriteOffApplication
import uz.ttpu.inventar.domain.writeoff.WriteOffReason
import uz.ttpu.inventar.domain.writeoff.WriteOffRepository
import uz.ttpu.inventar.domain.writeoff.WriteOffRules
import kotlin.uuid.Uuid

enum class WriteOffStep { LOADING, FORM, SENDING, DONE }

data class WriteOffUiState(
    val step: WriteOffStep = WriteOffStep.LOADING,
    val item: ItemCard? = null,
    val reason: WriteOffReason? = null,
    val description: String = "",
    /** Count only; the bytes stay in the ViewModel (no ByteArray equality in state). */
    val photoCount: Int = 0,
    /** The item's status doesn't allow an application (TZ §6.3). */
    val notAllowed: Boolean = false,
    val applicationId: String? = null,
    val error: AppError? = null,
) {
    val photoRequired: Boolean get() = reason?.let(WriteOffRules::photoRequired) ?: false
    val canAddPhoto: Boolean get() = photoCount < WriteOffRules.MAX_PHOTOS
    val canSend: Boolean get() = step == WriteOffStep.FORM && item != null && !notAllowed && WriteOffRules.isValid(reason, description, photoCount)
}

/**
 * K5.3 / FT-11.1–11.2: the responsible person applies to write an item off from its card:
 * reason, description and up to 3 photos (not required for lost/stolen). The server then routes it
 * to technical expertise, the commission and the rector. Retry reuses the client UUID.
 */
class WriteOffViewModel(
    private val items: ItemRepository,
    private val repo: WriteOffRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(WriteOffUiState())
    val state: StateFlow<WriteOffUiState> = _state.asStateFlow()
    private val photos = mutableListOf<ByteArray>()
    private var clientId: String? = null

    fun start(itemId: String) {
        photos.clear()
        clientId = null
        _state.value = WriteOffUiState()
        viewModelScope.launch {
            items.card(itemId).fold(
                onSuccess = { card -> _state.update { it.copy(step = WriteOffStep.FORM, item = card, notAllowed = !WriteOffRules.canApply(card.status)) } },
                onFailure = { e -> _state.update { it.copy(step = WriteOffStep.FORM, error = e.asAppError()) } },
            )
        }
    }

    fun onReason(value: WriteOffReason) = _state.update { it.copy(reason = value) }
    fun onDescription(value: String) = _state.update { it.copy(description = value, error = null) }

    fun addPhoto(jpeg: ByteArray) {
        if (photos.size >= WriteOffRules.MAX_PHOTOS) return
        photos += jpeg
        _state.update { it.copy(photoCount = photos.size) }
    }

    fun removePhotos() {
        photos.clear()
        _state.update { it.copy(photoCount = 0) }
    }

    fun send() {
        val s = _state.value
        if (!s.canSend) return
        val id = clientId ?: Uuid.random().toString().also { clientId = it }
        _state.update { it.copy(step = WriteOffStep.SENDING, error = null) }
        viewModelScope.launch {
            repo.submit(WriteOffApplication(id, s.item!!.id, s.reason!!, s.description, photos.toList())).fold(
                onSuccess = { appId -> _state.update { it.copy(step = WriteOffStep.DONE, applicationId = appId) } },
                onFailure = { e -> _state.update { it.copy(step = WriteOffStep.FORM, error = e.asAppError()) } },
            )
        }
    }
}

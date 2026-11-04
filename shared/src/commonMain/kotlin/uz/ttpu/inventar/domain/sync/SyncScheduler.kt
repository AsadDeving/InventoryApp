package uz.ttpu.inventar.domain.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.platform.Connectivity

data class SyncStatus(
    val syncing: Boolean = false,
    val lastReport: SyncReport? = null,
    val lastError: AppError? = null,
)

/**
 * K4.3 connectivity watcher (FT-9.7, FT-14.5): whenever the user is logged in, the phone is online
 * and the outbox is not empty, upload — shortly after the last change (debounce), and again with
 * back-off while it keeps failing. Background uploads when the app is closed are the platform's
 * job (Android WorkManager calls [SyncRepository.syncNow] directly).
 */
@OptIn(FlowPreview::class)
class SyncScheduler(
    private val sync: SyncRepository,
    private val outbox: OutboxRepository,
    private val connectivity: Connectivity,
    private val session: SessionRepository,
    private val scope: CoroutineScope,
    private val backoffMillis: List<Long> = listOf(5_000, 15_000, 60_000, 300_000),
) {
    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()
    private var started: Job? = null

    fun start() {
        if (started != null) return
        started = scope.launch {
            combine(connectivity.online, outbox.pendingCount(), session.state) { online, pending, s ->
                online && pending > 0 && s is SessionState.LoggedIn
            }.debounce(DEBOUNCE_MS).collectLatest { shouldSync ->
                if (shouldSync) runWithBackoff()
            }
        }
    }

    /** "Hozir yuborish" button. */
    fun syncNow() {
        scope.launch { runOnce() }
    }

    private suspend fun runWithBackoff() {
        var attempt = 0
        while (true) {
            val ok = runOnce()
            if (ok || outbox.pendingCount().first() == 0L) return
            delay(backoffMillis[attempt.coerceAtMost(backoffMillis.lastIndex)])
            attempt++
        }
    }

    private suspend fun runOnce(): Boolean {
        _status.update { it.copy(syncing = true) }
        return sync.syncNow().fold(
            onSuccess = { r -> _status.value = SyncStatus(lastReport = r); true },
            onFailure = { e -> _status.update { it.copy(syncing = false, lastError = e.asAppError()) }; false },
        )
    }

    private companion object {
        const val DEBOUNCE_MS = 1_500L
    }
}

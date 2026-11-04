package uz.ttpu.inventar.domain.push

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.platform.SecureStore

/** TZ §5.13 notification events (FT-13.1 … FT-13.11). The backend sends the name in `data.type`. */
enum class PushEvent {
    SERVICE_LETTER_APPROVAL, // FT-13.1
    ACCEPTANCE_PENDING, // FT-13.2
    TRANSIT_OVERDUE, // FT-13.3
    RETURN_OVERDUE, // FT-13.4
    FAULT_NEW, // FT-13.5
    WARRANTY_ENDING, // FT-13.6
    SERVICE_DUE, // FT-13.7
    ITEM_SEARCHING, // FT-13.8
    SESSION_OPENED, // FT-13.9
    FULLY_DEPRECIATED, // FT-13.10
    EMPLOYEE_LEAVING, // FT-13.11
    APPROVAL_NEEDED, // FT-14.2: any other approval request
}

/** Where a tapped notification leads in the app. */
sealed class PushDestination {
    /** Vazifalar tab: acceptances and approvals (FT-14.2). */
    data object Tasks : PushDestination()

    /** Mening mulkim (FT-14.1), e.g. when an employee must hand over property (FT-13.11). */
    data object MyProperty : PushDestination()

    /** The item card (FT-8.1). */
    data class Item(val itemId: String) : PushDestination()

    /** A counting session (FT-9.x; screen arrives with M4). */
    data class CountingSession(val sessionId: String) : PushDestination()
}

data class PushMessage(val event: PushEvent, val destination: PushDestination, val title: String?, val body: String?)

/**
 * K3.6: turns an FCM / APNs data payload into an app destination. Shared so Android and iOS
 * route a tap the same way. Unknown events or missing IDs fall back to a sensible screen
 * (an old app must never crash on a new notification type).
 *
 * Payload: `type` (PushEvent name), optional `itemId`, `sessionId`, `title`, `body`.
 */
object PushRouter {
    fun parse(data: Map<String, String>): PushMessage? {
        val type = data["type"] ?: return null
        val event = PushEvent.entries.firstOrNull { it.name == type } ?: PushEvent.APPROVAL_NEEDED
        val itemId = data["itemId"]?.takeIf { it.isNotBlank() }
        val sessionId = data["sessionId"]?.takeIf { it.isNotBlank() }
        val destination = when (event) {
            PushEvent.SERVICE_LETTER_APPROVAL, PushEvent.ACCEPTANCE_PENDING, PushEvent.APPROVAL_NEEDED -> PushDestination.Tasks
            PushEvent.EMPLOYEE_LEAVING -> PushDestination.MyProperty
            PushEvent.SESSION_OPENED -> sessionId?.let { PushDestination.CountingSession(it) } ?: PushDestination.Tasks
            PushEvent.TRANSIT_OVERDUE, PushEvent.RETURN_OVERDUE, PushEvent.FAULT_NEW, PushEvent.WARRANTY_ENDING,
            PushEvent.SERVICE_DUE, PushEvent.ITEM_SEARCHING, PushEvent.FULLY_DEPRECIATED,
            -> itemId?.let { PushDestination.Item(it) } ?: PushDestination.MyProperty
        }
        return PushMessage(event, destination, data["title"], data["body"])
    }
}

/** K3.6: sends this phone's push token to the backend. Implemented in the data layer. */
interface PushRepository {
    suspend fun register(token: String): Result<Unit>
}

/**
 * A notification tap that the UI hasn't handled yet. The platform puts it here (activity
 * intent / iOS delegate); the shell reads it once logged in and navigates.
 */
class PushInbox {
    private val _pending = MutableStateFlow<PushDestination?>(null)
    val pending: StateFlow<PushDestination?> = _pending.asStateFlow()

    fun open(data: Map<String, String>) {
        PushRouter.parse(data)?.let { _pending.value = it.destination }
    }

    fun consume() {
        _pending.value = null
    }
}

/**
 * Keeps the backend's copy of the push token current. The token can arrive before login
 * (FCM gives it at app start) or change at any time, so it is stored and sent whenever the
 * user is logged in and the server hasn't got this exact token yet.
 */
class PushTokenSync(
    private val repo: PushRepository,
    private val session: SessionRepository,
    private val store: SecureStore,
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()

    fun start() {
        scope.launch {
            session.state.collectLatest { if (it is SessionState.LoggedIn) sendIfNeeded() }
        }
    }

    fun onNewToken(token: String) {
        if (token.isBlank()) return
        store.put(KEY_TOKEN, token)
        scope.launch { if (session.state.value is SessionState.LoggedIn) sendIfNeeded() }
    }

    private suspend fun sendIfNeeded() = mutex.withLock {
        val token = store.get(KEY_TOKEN) ?: return@withLock
        if (store.get(KEY_SENT) == token) return@withLock
        // A failure is retried at the next login or token refresh; push is a convenience, not a blocker.
        repo.register(token).onSuccess { store.put(KEY_SENT, token) }
    }

    companion object {
        const val KEY_TOKEN = "push.token"
        const val KEY_SENT = "push.sentToken"
    }
}

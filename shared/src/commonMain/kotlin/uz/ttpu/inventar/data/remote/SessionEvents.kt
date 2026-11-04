package uz.ttpu.inventar.data.remote

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The network layer can't navigate, so it announces "the session is gone" here and the
 * session manager (K1.3) reacts by switching the app to the login screen.
 *
 * A conflated channel (not a SharedFlow) so the event is kept until someone collects it —
 * a refresh failure during app start must not be lost. Single consumer: SessionRepository.
 */
class SessionEvents {
    private val _expired = Channel<Unit>(Channel.CONFLATED)
    val expired: Flow<Unit> = _expired.receiveAsFlow()

    fun notifyExpired() {
        _expired.trySend(Unit)
    }
}

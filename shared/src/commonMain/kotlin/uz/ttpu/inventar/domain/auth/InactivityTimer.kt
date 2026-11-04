package uz.ttpu.inventar.domain.auth

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * NFT-3.6: the mobile session closes after N minutes without user activity (N comes from the
 * server per user). Uses a monotonic clock, so changing the phone's time can't extend a session.
 */
class InactivityTimer(private val timeSource: TimeSource = TimeSource.Monotonic) {

    private var lastActivity: TimeMark = timeSource.markNow()
    private var timeout: Duration = DEFAULT_TIMEOUT

    fun configure(timeoutMinutes: Int) {
        timeout = if (timeoutMinutes > 0) timeoutMinutes.minutes else DEFAULT_TIMEOUT
    }

    /** Call on every user interaction (touch, scan) and right after login. */
    fun touch() {
        lastActivity = timeSource.markNow()
    }

    fun isExpired(): Boolean = lastActivity.elapsedNow() >= timeout

    private companion object {
        val DEFAULT_TIMEOUT = 30.minutes
    }
}

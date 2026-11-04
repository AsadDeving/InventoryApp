package uz.ttpu.inventar.domain.auth

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

class InactivityTimerTest {
    @Test
    fun expiresAfterConfiguredMinutesWithoutActivity() {
        val clock = TestTimeSource()
        val timer = InactivityTimer(clock).apply { configure(10); touch() }

        clock += 9.minutes
        assertFalse(timer.isExpired())
        timer.touch()
        clock += 9.minutes
        assertFalse(timer.isExpired(), "activity resets the countdown")
        clock += 1.minutes
        assertTrue(timer.isExpired())
    }

    @Test
    fun invalidTimeoutFallsBackTo30Minutes() {
        val clock = TestTimeSource()
        val timer = InactivityTimer(clock).apply { configure(0); touch() }
        clock += 29.minutes
        assertFalse(timer.isExpired())
        clock += 1.minutes
        assertTrue(timer.isExpired())
    }
}

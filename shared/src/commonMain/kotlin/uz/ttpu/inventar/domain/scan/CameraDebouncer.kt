package uz.ttpu.inventar.domain.scan

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The camera reports the same QR on many consecutive frames. [isRepeat] is true for the same text
 * within [window] of the previous sighting, so one label produces one action (D20).
 */
class CameraDebouncer(
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val window: Duration = 1_500.milliseconds,
) {
    private var lastText: String? = null
    private var lastMark: TimeMark? = null

    fun isRepeat(text: String): Boolean {
        val repeat = text == lastText && lastMark?.let { it.elapsedNow() < window } == true
        lastText = text
        lastMark = timeSource.markNow()
        return repeat
    }

    fun reset() {
        lastText = null
        lastMark = null
    }
}

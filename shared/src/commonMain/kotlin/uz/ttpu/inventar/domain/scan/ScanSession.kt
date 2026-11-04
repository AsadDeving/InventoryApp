package uz.ttpu.inventar.domain.scan

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * One run of sequential scanning (FT-14.4), e.g. one room during counting.
 *
 * - The camera reports the same QR on many frames: repeats within [cameraDebounce] are [ScanOutcome.Ignored].
 * - A deliberate second scan of the same item is a [ScanOutcome.Duplicate] (warn, don't count twice).
 * - Foreign codes are [ScanOutcome.Rejected].
 */
class ScanSession(
    private val parser: QrParser,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val cameraDebounce: Duration = 1_500.milliseconds,
) {
    private val seen = mutableSetOf<ScanTarget>()
    private var lastCameraText: String? = null
    private var lastCameraMark: TimeMark? = null

    val acceptedCount: Int get() = seen.size

    fun submit(scan: RawScan): ScanOutcome {
        if (scan.source == ScanSource.CAMERA && isCameraRepeat(scan.text)) return ScanOutcome.Ignored

        val target = when (scan.source) {
            ScanSource.MANUAL -> parser.parseManual(scan.text)
            else -> parser.parse(scan.text)
        } ?: return ScanOutcome.Rejected(scan.text)

        return if (seen.add(target)) ScanOutcome.Accepted(target, scan.source) else ScanOutcome.Duplicate(target)
    }

    /** Start a new room / new run: forget what was scanned. */
    fun reset() {
        seen.clear()
        lastCameraText = null
        lastCameraMark = null
    }

    private fun isCameraRepeat(text: String): Boolean {
        val repeat = text == lastCameraText && lastCameraMark?.let { it.elapsedNow() < cameraDebounce } == true
        lastCameraText = text
        lastCameraMark = timeSource.markNow()
        return repeat
    }
}

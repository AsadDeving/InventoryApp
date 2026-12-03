package uz.ttpu.inventar.domain.scan

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class ScanSessionTest {
    private val clock = TestTimeSource()
    private val session = ScanSession(QrParser(setOf("inventar.ttpu.uz")), clock)
    private val item = "https://inventar.ttpu.uz/a/A1"

    @Test
    fun cameraRepeatsAreIgnoredThenDeliberateRescanIsDuplicate() {
        assertEquals(ScanOutcome.Accepted(ScanTarget.Item("A1"), ScanSource.CAMERA), session.submit(RawScan(item, ScanSource.CAMERA)))
        clock += 200.milliseconds
        assertEquals(ScanOutcome.Ignored, session.submit(RawScan(item, ScanSource.CAMERA)), "same frame burst")
        clock += 2_000.milliseconds
        assertEquals(ScanOutcome.Duplicate(ScanTarget.Item("A1")), session.submit(RawScan(item, ScanSource.CAMERA)))
        assertEquals(1, session.acceptedCount)
    }

    @Test
    fun hardwareScannerIsNeverDebounced() {
        session.submit(RawScan(item, ScanSource.HID))
        assertEquals(ScanOutcome.Duplicate(ScanTarget.Item("A1")), session.submit(RawScan(item, ScanSource.HID)))
    }

    @Test
    fun foreignCodeIsRejectedAndNotCounted() {
        assertEquals(ScanOutcome.Rejected("hello"), session.submit(RawScan("hello", ScanSource.TERMINAL)))
        assertEquals(0, session.acceptedCount)
    }

    @Test
    fun resetStartsFresh() {
        session.submit(RawScan(item, ScanSource.HID))
        session.reset()
        assertEquals(ScanOutcome.Accepted(ScanTarget.Item("A1"), ScanSource.HID), session.submit(RawScan(item, ScanSource.HID)))
    }
}

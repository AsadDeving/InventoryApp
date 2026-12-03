package uz.ttpu.inventar.presentation.scan

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanOutcome
import uz.ttpu.inventar.domain.scan.ScanSession
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.platform.ScannerStatus
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ScannerViewModelTest {

    private class RecordingFeedback : ScanFeedback {
        val events = mutableListOf<String>()
        override fun success() { events += "ok" }
        override fun warning() { events += "warn" }
        override fun error() { events += "error" }
    }

    private val feedback = RecordingFeedback()
    private lateinit var vm: ScannerViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = ScannerViewModel(ScanSession(QrParser(setOf("inventar.ttpu.uz"))), feedback)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun hardwareScansGiveFeedbackAndCount() = runTest {
        vm.onScan(RawScan("https://inventar.ttpu.uz/a/A1", ScanSource.HID))
        vm.onScan(RawScan("https://inventar.ttpu.uz/a/A1", ScanSource.HID))
        vm.onScan(RawScan("https://other.org/a/A1", ScanSource.TERMINAL))

        assertEquals(listOf("ok", "warn", "error"), feedback.events)
        assertEquals(1, vm.state.value.acceptedCount)
        assertEquals(ScanOutcome.Rejected("https://other.org/a/A1"), vm.state.value.last)
    }

    @Test
    fun manualEntryLooksUpInventoryNumberAndClearsField() {
        vm.setMode(ScanMode.MANUAL)
        vm.onManualInputChanged("ttpu-av-004311")
        vm.submitManual()

        assertEquals(ScanOutcome.Accepted(ScanTarget.InventoryNumber("TTPU-AV-004311"), ScanSource.MANUAL), vm.state.value.last)
        assertEquals("", vm.state.value.manualInput)
    }

    @Test
    fun torchOnlyWorksInCameraModeAndTurnsOffWhenLeaving() {
        vm.toggleTorch()
        assertTrue(vm.state.value.torchOn)
        vm.setMode(ScanMode.HARDWARE)
        assertFalse(vm.state.value.torchOn)
        vm.toggleTorch()
        assertFalse(vm.state.value.torchOn, "no torch without the camera")
    }

    @Test
    fun everyHandledScanBumpsSeqEvenWhenResultRepeats() {
        vm.onScan(RawScan("https://inventar.ttpu.uz/a/A1", ScanSource.HID))
        vm.onScan(RawScan("https://inventar.ttpu.uz/a/A1", ScanSource.HID))
        val first = vm.state.value
        vm.onScan(RawScan("https://inventar.ttpu.uz/a/A1", ScanSource.HID))
        assertEquals(first.last, vm.state.value.last, "same Duplicate result")
        assertEquals(first.seq + 1, vm.state.value.seq, "but the UI still sees a new scan")
    }

    @Test
    fun cameraBurstOfSameCodeProducesOneBeep() {
        repeat(5) { vm.onCameraCode("https://inventar.ttpu.uz/a/A1") }
        assertEquals(listOf("ok"), feedback.events)
    }

    @Test
    fun cameraStatusUpdatesStateAndDisablesTorchWhenNotReady() {
        assertEquals(ScannerStatus.Ready, vm.state.value.cameraStatus)
        vm.toggleTorch()
        assertTrue(vm.state.value.torchOn)

        vm.onCameraStatusChanged(ScannerStatus.PermissionDenied)
        assertEquals(ScannerStatus.PermissionDenied, vm.state.value.cameraStatus)
        assertFalse(vm.state.value.torchOn)
        vm.toggleTorch()
        assertFalse(vm.state.value.torchOn, "torch stays off when camera permission is denied")

        vm.onCameraStatusChanged(ScannerStatus.Unavailable)
        assertEquals(ScannerStatus.Unavailable, vm.state.value.cameraStatus)

        vm.onCameraStatusChanged(ScannerStatus.Ready)
        assertEquals(ScannerStatus.Ready, vm.state.value.cameraStatus)
        vm.toggleTorch()
        assertTrue(vm.state.value.torchOn)
    }
}

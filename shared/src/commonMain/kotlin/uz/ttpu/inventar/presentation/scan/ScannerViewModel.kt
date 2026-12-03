package uz.ttpu.inventar.presentation.scan

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanOutcome
import uz.ttpu.inventar.domain.scan.ScanSession
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.platform.ScannerStatus

/** Bottom segmented control on Figma 15:1050: Kamera · Qo'l skaneri · Raqam bo'yicha. */
enum class ScanMode { CAMERA, HARDWARE, MANUAL }

data class ScannerUiState(
    val mode: ScanMode = ScanMode.CAMERA,
    val cameraStatus: ScannerStatus = ScannerStatus.Ready,
    val torchOn: Boolean = false,
    val manualInput: String = "",
    /** Latest meaningful result for the bottom sheet; null before the first scan. */
    val last: ScanOutcome? = null,
    val acceptedCount: Int = 0,
    /** Increases on every handled scan, so the UI reacts even to two identical results in a row. */
    val seq: Int = 0,
)

/**
 * K2.1 scan screen logic. Hardware scanners (HID, terminals) keep working in any mode — a
 * warehouse worker may pull the trigger while the camera is open.
 *
 * The screen forwards [Scanner.scans] to [onScan] only while it is visible, so when another
 * scanning screen (e.g. label verification) is open, a trigger pull isn't handled twice.
 */
class ScannerViewModel(
    private val session: ScanSession,
    private val feedback: ScanFeedback,
) : ViewModel() {

    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    fun setMode(mode: ScanMode) = _state.update {
        // Torch only makes sense with the camera; switch it off when leaving.
        it.copy(mode = mode, torchOn = it.torchOn && mode == ScanMode.CAMERA)
    }

    /** FT-14.3: torch for dark storerooms. Only enabled while in camera mode and camera is ready. */
    fun toggleTorch() = _state.update {
        it.copy(torchOn = !it.torchOn && it.mode == ScanMode.CAMERA && it.cameraStatus == ScannerStatus.Ready)
    }

    /**
     * Reports camera availability from the platform UI (e.g. Swift AVFoundation permission check)
     * when `scanner` is not wired as a continuous stream in Koin. Turns torch off if not Ready.
     */
    fun onCameraStatusChanged(status: ScannerStatus) = _state.update {
        it.copy(
            cameraStatus = status,
            torchOn = it.torchOn && status == ScannerStatus.Ready,
        )
    }

    fun onManualInputChanged(value: String) = _state.update { it.copy(manualInput = value) }

    fun submitManual() {
        val text = _state.value.manualInput
        if (text.isBlank()) return
        handle(RawScan(text, ScanSource.MANUAL))
        if (_state.value.last is ScanOutcome.Accepted) _state.update { it.copy(manualInput = "") }
    }

    /** Camera frames are delivered here by the platform camera preview. */
    fun onCameraCode(text: String) = handle(RawScan(text, ScanSource.CAMERA))

    /** Hardware scanners (HID, terminal), forwarded by the visible screen. */
    fun onScan(scan: RawScan) = handle(scan)

    fun resetSession() {
        session.reset()
        _state.update { it.copy(last = null, acceptedCount = 0) }
    }

    private fun handle(scan: RawScan) {
        val outcome = session.submit(scan)
        when (outcome) {
            ScanOutcome.Ignored -> return
            is ScanOutcome.Accepted -> feedback.success()
            is ScanOutcome.Duplicate -> feedback.warning()
            is ScanOutcome.Rejected -> feedback.error()
        }
        _state.update { it.copy(last = outcome, acceptedCount = session.acceptedCount, seq = it.seq + 1) }
    }
}

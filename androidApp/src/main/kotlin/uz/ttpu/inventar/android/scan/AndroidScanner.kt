package uz.ttpu.inventar.android.scan

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.platform.Scanner

/**
 * Android [Scanner]: Bluetooth HID scanners and Zebra/Honeywell terminals push into one stream.
 * (Camera frames go straight to the ViewModel because they need debouncing per frame.)
 */
class AndroidScanner : Scanner {
    private val _scans = MutableSharedFlow<RawScan>(extraBufferCapacity = 16)
    override val scans: SharedFlow<RawScan> = _scans.asSharedFlow()

    fun submit(text: String, source: ScanSource) {
        if (text.isNotBlank()) _scans.tryEmit(RawScan(text, source))
    }
}

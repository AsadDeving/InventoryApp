package uz.ttpu.inventar.platform

import kotlinx.coroutines.flow.Flow
import uz.ttpu.inventar.domain.scan.RawScan

/**
 * Plan K2.1: hardware scan inputs (Bluetooth HID, Zebra/Honeywell terminal) as one stream.
 * Used by the Android app to fan scans out to the visible screen; screens then call the
 * ViewModel's `onScan`. iOS does not need it — Swift calls `onScan` directly.
 */
interface Scanner {
    val scans: Flow<RawScan>
}

/** FT-14.4: sound and vibration after each scan, different for OK / warning / error. */
interface ScanFeedback {
    fun success()
    fun warning()
    fun error()
}

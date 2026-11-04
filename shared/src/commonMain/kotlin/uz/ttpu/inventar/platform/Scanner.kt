package uz.ttpu.inventar.platform

import kotlinx.coroutines.flow.Flow
import uz.ttpu.inventar.domain.scan.RawScan

/**
 * Plan K2.1: every scan input (camera, Bluetooth HID, Zebra/Honeywell terminal) delivered as one stream.
 * Android and iOS each provide the implementation; shared code never knows which hardware was used.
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

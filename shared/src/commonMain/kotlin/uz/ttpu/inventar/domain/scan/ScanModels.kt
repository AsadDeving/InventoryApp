package uz.ttpu.inventar.domain.scan

/** Where a scan came from (FT-14.3: camera, Bluetooth HID scanner, data-collection terminal, typed by hand). */
enum class ScanSource { CAMERA, HID, TERMINAL, MANUAL }

/** Exactly what a scanner produced, before any interpretation. */
data class RawScan(val text: String, val source: ScanSource)

/** What a scanned or typed value means for the app. */
sealed class ScanTarget {
    /** FT-4.2: item label `https://[domain]/a/{id}`. */
    data class Item(val id: String) : ScanTarget()

    /** FT-1.2: room plate next to the door. ASSUMPTION: `https://[domain]/r/{id}` (TZ doesn't fix the format). */
    data class Room(val id: String) : ScanTarget()

    /** FT-9.6: item without a readable label, looked up by inventory or serial number. Manual entry only. */
    data class InventoryNumber(val value: String) : ScanTarget()
}

/** Result of feeding one [RawScan] into a [ScanSession]. */
sealed class ScanOutcome {
    data class Accepted(val target: ScanTarget, val source: ScanSource) : ScanOutcome()

    /** FT-14.4: the same code was already scanned in this session; warn but don't count it twice. */
    data class Duplicate(val target: ScanTarget) : ScanOutcome()

    /** FT-4.2 / plan K2.1: a QR that isn't ours (another organisation, a website, garbage). */
    data class Rejected(val raw: String) : ScanOutcome()

    /** Same code seen again by the camera within the debounce window: not a user action, say nothing. */
    data object Ignored : ScanOutcome()
}

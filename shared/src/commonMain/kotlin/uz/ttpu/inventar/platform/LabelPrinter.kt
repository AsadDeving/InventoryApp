package uz.ttpu.inventar.platform

/**
 * A paired or discovered portable thermal label printer (TZ §9.3, K5.2).
 *
 * @property address Platform transport identifier (Bluetooth MAC address on Android;
 *   CoreBluetooth peripheral UUID or ExternalAccessory protocol serial on iOS).
 * @property name Human-readable printer name shown in the reprint picker.
 */
data class PrinterInfo(val address: String, val name: String)

/**
 * K5.2 (TZ §9.3, FT-9.6): portable Bluetooth thermal label printer abstraction.
 *
 * Kept intentionally generic with respect to printer brand/model (Zebra ZQ series, Bixolon,
 * TSC, etc.): shared code renders ZPL/CPCL bytes via `LabelTemplate`, and the platform sends
 * the raw bytes over its native transport (Android: classic Bluetooth SPP; iOS: CoreBluetooth
 * or ExternalAccessory/MFi depending on the purchased printer model).
 *
 * **Async model:**
 * - [printers] is synchronous and returns currently paired/known printers immediately.
 * - [print] is a `suspend` function (exported to Swift as `async throws` via SKIE) that opens
 *   the transport, writes [data], flushes, and closes.
 *
 * **Threading:**
 * - [printers] may be called on the main thread; it must return quickly without blocking on
 *   active Bluetooth discovery.
 * - [print] is called from `viewModelScope`; implementations must perform socket/BLE I/O on a
 *   background dispatcher/queue and return the [Result] to the caller's coroutine context.
 *
 * **Errors:**
 * - [printers] must not throw; return an empty list when Bluetooth is off or permission is missing.
 * - [print] returns `Result.failure(Throwable)` with a human-readable message for Bluetooth off,
 *   printer out of range, out of paper, or write timeout. Do not leak uncaught platform exceptions
 *   outside [Result].
 *
 * **Cancellation:**
 * - If the caller cancels the coroutine running [print], the implementation should close the
 *   active connection/stream and stop writing as soon as practical, propagating
 *   `CancellationException`.
 */
interface LabelPrinter {
    /** Paired/available printers; empty when Bluetooth is off or permission is missing. */
    fun printers(): List<PrinterInfo>

    /** Sends raw printer language bytes (e.g. ZPL/CPCL) to the printer at [address]. */
    suspend fun print(address: String, data: ByteArray): Result<Unit>
}

/** Default fallback when the platform does not supply a printer implementation. */
object NoPrinter : LabelPrinter {
    override fun printers(): List<PrinterInfo> = emptyList()
    override suspend fun print(address: String, data: ByteArray): Result<Unit> =
        Result.failure(IllegalStateException("no printer support"))
}

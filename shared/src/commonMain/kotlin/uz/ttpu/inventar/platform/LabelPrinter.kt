package uz.ttpu.inventar.platform

/** A paired portable printer. */
data class PrinterInfo(val address: String, val name: String)

/**
 * K5.2 (§9.3): portable Bluetooth thermal printer. Android: classic Bluetooth SPP; iOS: the
 * iOS developer's CoreBluetooth / MFi implementation (Zebra printers need the MFi SDK on iOS).
 */
interface LabelPrinter {
    /** Paired printers; empty when Bluetooth is off or permission is missing. */
    fun printers(): List<PrinterInfo>

    /** Sends raw printer language (ZPL) to the printer. */
    suspend fun print(address: String, data: ByteArray): Result<Unit>
}

object NoPrinter : LabelPrinter {
    override fun printers(): List<PrinterInfo> = emptyList()
    override suspend fun print(address: String, data: ByteArray): Result<Unit> = Result.failure(IllegalStateException("no printer support"))
}

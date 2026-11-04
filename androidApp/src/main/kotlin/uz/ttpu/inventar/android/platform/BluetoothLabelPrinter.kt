package uz.ttpu.inventar.android.platform

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.ttpu.inventar.platform.LabelPrinter
import uz.ttpu.inventar.platform.PrinterInfo
import java.io.IOException
import java.util.UUID

/**
 * K5.2 (§9.3): portable thermal printer over classic Bluetooth (SPP / RFCOMM), e.g. Zebra ZQ series.
 * The printer is paired once in Android settings; the app lists paired devices and sends ZPL.
 * Needs BLUETOOTH_CONNECT on Android 12+ (asked by the screen); older phones use the legacy permission.
 */
class BluetoothLabelPrinter(private val context: Context) : LabelPrinter {
    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    fun hasPermission(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // checked by hasPermission()
    override fun printers(): List<PrinterInfo> {
        if (!hasPermission()) return emptyList()
        val a = adapter ?: return emptyList()
        if (!a.isEnabled) return emptyList()
        return a.bondedDevices.orEmpty().map { PrinterInfo(it.address, it.name ?: it.address) }.sortedBy { it.name }
    }

    @SuppressLint("MissingPermission")
    override suspend fun print(address: String, data: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext Result.failure(SecurityException("Bluetooth permission missing"))
        val a = adapter ?: return@withContext Result.failure(IOException("Bluetooth not available"))
        runCatching {
            a.cancelDiscovery() // discovery slows down RFCOMM connects
            a.getRemoteDevice(address).createRfcommSocketToServiceRecord(SPP).use { socket ->
                socket.connect()
                socket.outputStream.write(data)
                socket.outputStream.flush()
                // Give the printer time to read the buffer before the socket closes.
                Thread.sleep(FLUSH_MS)
            }
        }
    }

    private companion object {
        val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        const val FLUSH_MS = 300L
    }
}

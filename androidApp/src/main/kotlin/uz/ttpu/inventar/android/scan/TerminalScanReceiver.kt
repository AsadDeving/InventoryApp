package uz.ttpu.inventar.android.scan

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import uz.ttpu.inventar.domain.scan.ScanSource

/**
 * Data-collection terminals (FT-14.3) deliver scans as a broadcast intent.
 *
 * Device setup (see docs/scanners.md):
 * - Zebra DataWedge profile → Intent output, action [ACTION], delivery "Broadcast intent".
 * - Honeywell scanner settings → Data Intent, action [ACTION].
 *
 * The receiver is exported because DataWedge / Honeywell are other apps. A fake broadcast can at
 * most inject text, which still has to pass the QR domain check (FT-4.2) like any other scan.
 */
object TerminalScan {
    const val ACTION = "uz.ttpu.inventar.SCAN"

    /** Extra keys used by the two vendors, checked in order. */
    val DATA_KEYS = listOf(
        "com.symbol.datawedge.data_string", // Zebra DataWedge
        "data", // Honeywell Data Intent
        "barcode_string", // common on other Android terminals
    )

    fun extract(intent: Intent): String? =
        DATA_KEYS.firstNotNullOfOrNull { key -> intent.getStringExtra(key)?.takeIf { it.isNotBlank() } }
}

/** Listens for terminal scans while the calling screen is on screen. */
@Composable
fun TerminalScanEffect(scanner: AndroidScanner) {
    val context = LocalContext.current
    DisposableEffect(context, scanner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                TerminalScan.extract(intent)?.let { scanner.submit(it, ScanSource.TERMINAL) }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(TerminalScan.ACTION), ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
}

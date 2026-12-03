package uz.ttpu.inventar.android.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.LaunchedEffect
import uz.ttpu.inventar.domain.scan.RawScan

/**
 * Forwards HID / terminal scans to [onScan] while this screen is on screen and the app is in the
 * foreground. Only the visible scanning screen reacts to a trigger pull.
 */
@Composable
fun HardwareScansEffect(scanner: AndroidScanner, onScan: (RawScan) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(onScan)
    LaunchedEffect(scanner, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            scanner.scans.collect { latest(it) }
        }
    }
}

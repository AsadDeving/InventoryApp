package uz.ttpu.inventar.android.scan

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint

/**
 * Makes this element take keyboard focus and turn Bluetooth HID scanner keystrokes into codes.
 *
 * Found on a real phone: without a focused sink, the scanner's Enter key went to whatever had
 * focus — the bottom-navigation "Home" tab — and every scan jumped the user to Home.
 */
@Composable
fun Modifier.hidKeyCapture(onCode: (String) -> Unit): Modifier {
    val focus = remember { FocusRequester() }
    val latest by rememberUpdatedState(onCode)
    val buffer = remember { HidKeyBuffer { latest(it) } }
    LaunchedEffect(Unit) { focus.requestFocus() }
    return this
        .focusRequester(focus)
        .focusable()
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val terminator = event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Tab
            buffer.onKey(event.utf16CodePoint, terminator)
        }
}

package uz.ttpu.inventar.android.scan

/**
 * Collects the characters a Bluetooth HID scanner "types" and hands over the whole code when
 * the scanner sends its terminator (Enter, or Tab on some models). Pure Kotlin so it is unit-tested.
 *
 * Found on a real phone (Galaxy S22): feeding the scanner into a text field made the soft
 * keyboard pop up and cover the screen, and keystrokes were lost. Reading raw key events from a
 * focused (non-text) element avoids the IME entirely.
 */
class HidKeyBuffer(private val onCode: (String) -> Unit) {
    private val buffer = StringBuilder()

    /** @return true when the key was consumed. */
    fun onKey(codePoint: Int, isTerminator: Boolean): Boolean {
        if (isTerminator) {
            val code = buffer.toString().trim()
            buffer.clear()
            if (code.isNotEmpty()) onCode(code)
            return true
        }
        if (codePoint <= 0 || Character.isISOControl(codePoint)) return false
        if (buffer.length < MAX_LENGTH) buffer.appendCodePoint(codePoint)
        return true
    }

    private companion object {
        /** A QR link is far shorter; this only stops a stuck key from growing the buffer forever. */
        const val MAX_LENGTH = 512
    }
}

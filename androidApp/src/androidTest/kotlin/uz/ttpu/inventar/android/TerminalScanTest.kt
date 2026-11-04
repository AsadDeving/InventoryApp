package uz.ttpu.inventar.android

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import uz.ttpu.inventar.android.scan.TerminalScan

class TerminalScanTest {
    @Test
    fun readsZebraAndHoneywellExtras() {
        val zebra = Intent(TerminalScan.ACTION).putExtra("com.symbol.datawedge.data_string", "https://inventar.ttpu.uz/a/A1")
        val honeywell = Intent(TerminalScan.ACTION).putExtra("data", "https://inventar.ttpu.uz/a/B2")
        assertEquals("https://inventar.ttpu.uz/a/A1", TerminalScan.extract(zebra))
        assertEquals("https://inventar.ttpu.uz/a/B2", TerminalScan.extract(honeywell))
        assertNull(TerminalScan.extract(Intent(TerminalScan.ACTION)))
    }
}

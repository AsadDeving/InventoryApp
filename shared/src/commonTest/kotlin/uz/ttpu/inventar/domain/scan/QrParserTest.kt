package uz.ttpu.inventar.domain.scan

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QrParserTest {
    private val parser = QrParser(setOf("inventar.ttpu.uz"))

    @Test
    fun parsesItemAndRoomLinks() {
        assertEquals(ScanTarget.Item("AV-004311"), parser.parse("https://inventar.ttpu.uz/a/AV-004311"))
        assertEquals(ScanTarget.Room("B-105"), parser.parse("https://inventar.ttpu.uz/r/B-105"))
    }

    @Test
    fun toleratesScannerQuirks() {
        // Trailing whitespace/newline from HID scanners, upper-case host, www, trailing slash, query, port.
        assertEquals(ScanTarget.Item("X1"), parser.parse("  HTTPS://Inventar.TTPU.uz/a/X1/\n"))
        assertEquals(ScanTarget.Item("X1"), parser.parse("https://www.inventar.ttpu.uz/a/X1?utm=label"))
        assertEquals(ScanTarget.Item("X1"), parser.parse("http://inventar.ttpu.uz:8080/a/X1"))
    }

    @Test
    fun rejectsForeignAndMalformedCodes() {
        listOf(
            "https://evil.example/a/X1", // other domain
            "https://inventar.ttpu.uz.evil.example/a/X1", // look-alike domain
            "https://inventar.ttpu.uz/x/X1", // unknown kind
            "https://inventar.ttpu.uz/a/", // no id
            "https://inventar.ttpu.uz/a/X1/extra", // extra path
            "https://inventar.ttpu.uz/a/<script>",
            "TTPU-AV-004311", // plain text from a scanner
            "",
        ).forEach { assertNull(parser.parse(it), it) }
    }

    @Test
    fun manualEntryIsInventoryNumberOrLink() {
        assertEquals(ScanTarget.InventoryNumber("TTPU-AV-004311"), parser.parseManual(" ttpu-av-004311 "))
        assertEquals(ScanTarget.Item("X1"), parser.parseManual("https://inventar.ttpu.uz/a/X1"))
        assertNull(parser.parseManual("https://evil.example/a/X1"))
        assertNull(parser.parseManual("   "))
        assertNull(parser.parseManual("x".repeat(65)))
    }
}

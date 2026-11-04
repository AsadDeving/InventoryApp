package uz.ttpu.inventar.android.scan

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HidKeyBufferTest {
    private val codes = mutableListOf<String>()
    private val buffer = HidKeyBuffer { codes += it }

    private fun type(text: String) = text.forEach { buffer.onKey(it.code, isTerminator = false) }

    @Test
    fun deliversWholeCodeOnEnter() {
        type("https://inventar.ttpu.uz/a/AV-1")
        assertTrue(codes.isEmpty(), "nothing before the terminator")
        buffer.onKey(0, isTerminator = true)
        assertEquals(listOf("https://inventar.ttpu.uz/a/AV-1"), codes)
    }

    @Test
    fun twoScansInARowAreSeparate() {
        type("A1"); buffer.onKey(0, true)
        type("B2"); buffer.onKey(0, true)
        assertEquals(listOf("A1", "B2"), codes)
    }

    @Test
    fun emptyEnterAndControlKeysAreIgnored() {
        buffer.onKey(0, true)
        buffer.onKey(27, false) // ESC
        type(" "); buffer.onKey(0, true)
        assertTrue(codes.isEmpty())
    }
}

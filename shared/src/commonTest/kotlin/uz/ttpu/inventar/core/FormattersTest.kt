package uz.ttpu.inventar.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FormattersTest {
    private val nb = " "

    @Test
    fun datesAreDayMonthYear() {
        assertEquals("12.09.2024", Formatters.date("2024-09-12"))
        assertEquals("03.11.2026", Formatters.date("2026-11-03T10:15:00+05:00"))
        assertEquals("garbage", Formatters.date("garbage"))
        assertNull(Formatters.date(null))
    }

    @Test
    fun moneyUsesSpaceThousandsAndSom() {
        assertEquals("12${nb}000${nb}000${nb}so'm", Formatters.money(12_000_000))
        assertEquals("950${nb}so'm", Formatters.money(950))
        assertEquals("0${nb}so'm", Formatters.money(0))
        assertEquals("-1${nb}500${nb}so'm", Formatters.money(-1500))
        assertNull(Formatters.money(null))
    }
}

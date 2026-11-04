package uz.ttpu.inventar.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Today's date in the phone's time zone (Tashkent for TTPU). Swappable in tests. */
fun interface Today {
    fun date(): LocalDate

    companion object {
        val System = Today { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    }
}

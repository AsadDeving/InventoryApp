package uz.ttpu.inventar.core

/**
 * NFT-4.5: dates as DD.MM.YYYY, money in so'm with thousands separated by spaces.
 * Shared so Android and iOS print identical values.
 */
object Formatters {

    /** `2024-09-12` or `2026-11-03T10:15:00+05:00` → `12.09.2024` / `03.11.2026`. Unparseable input is returned as is. */
    fun date(iso: String?): String? {
        if (iso == null) return null
        val match = ISO_DATE.find(iso) ?: return iso
        val (y, m, d) = match.destructured
        return "$d.$m.$y"
    }

    /** `12000000` → `12 000 000 so'm`. Uses a no-break space so the number never wraps. */
    fun money(amount: Long?): String? {
        if (amount == null) return null
        val digits = kotlin.math.abs(amount).toString()
        val grouped = digits.reversed().chunked(3).joinToString(NBSP).reversed()
        return (if (amount < 0) "-" else "") + grouped + NBSP + "so'm"
    }

    private const val NBSP = " "
    private val ISO_DATE = Regex("""^(\d{4})-(\d{2})-(\d{2})""")
}

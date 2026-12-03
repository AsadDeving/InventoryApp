package uz.ttpu.inventar.domain.property

import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary

/** K3.4 / FT-14.1 "Mening mulkim": items assigned to the current user. Implemented in the data layer. */
interface PropertyRepository {
    suspend fun myItems(): Result<List<ItemSummary>>
}

data class StatusCount(val status: AccountStatus, val count: Int)

/**
 * FT-14.1: the list shows each item with its status. This pure rule filters and counts it,
 * so Android and iOS show the same numbers.
 */
object PropertyFilter {
    /** Items matching [status] (null = all) and [query] (name, inventory or serial number, room). */
    fun apply(items: List<ItemSummary>, status: AccountStatus?, query: String): List<ItemSummary> {
        val q = query.trim()
        return items.filter { item ->
            (status == null || item.status == status) &&
                (q.isEmpty() || listOfNotNull(item.name, item.inventoryNumber, item.serialNumber, item.roomName).any { it.contains(q, ignoreCase = true) })
        }
    }

    /** Count per status, in TZ §6.3 order, only statuses that occur (for the filter chips). */
    fun counts(items: List<ItemSummary>): List<StatusCount> =
        AccountStatus.entries.mapNotNull { s -> items.count { it.status == s }.takeIf { it > 0 }?.let { StatusCount(s, it) } }
}

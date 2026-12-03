package uz.ttpu.inventar.domain.gate

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary

/** FT-6.5: a permit to take an item off the premises for a purpose until a return date. */
@Serializable
data class ExitPermit(
    val id: String,
    val purpose: String,
    /** ISO date `YYYY-MM-DD`, inclusive: the item may leave on that day. */
    val validUntil: String,
    val issuedTo: String? = null,
)

/** What the server knows about a scanned item at the gate. */
data class GateCheck(val item: ItemSummary, val permit: ExitPermit?)

enum class DenyReason {
    /** No permit was issued for this item. */
    NO_PERMIT,

    /** The permit's return date has passed (FT-6.5 / FT-13.4). */
    EXPIRED,

    /** Written-off items are archived (FT-11.6) and must not leave as inventory. */
    WRITTEN_OFF,

    /** The QR is ours but the server has no such item. */
    UNKNOWN_ITEM,
}

/** Full-screen answer for the guard: green or red, nothing in between (plan K3.5). */
sealed class GateVerdict {
    data class Allowed(val item: ItemSummary, val permit: ExitPermit) : GateVerdict()
    data class Denied(val item: ItemSummary?, val reason: DenyReason) : GateVerdict()
}

/**
 * K3.5 / FT-6.5 decision rule, pure so it is tested once and identical on Android and iOS.
 * The server also decides (NFT-3.1); the app re-checks the date so a stale or wrong permit
 * is never shown green.
 */
object GateRules {
    fun verdict(check: GateCheck?, today: LocalDate): GateVerdict {
        if (check == null) return GateVerdict.Denied(null, DenyReason.UNKNOWN_ITEM)
        val item = check.item
        if (item.status == AccountStatus.WRITTEN_OFF) return GateVerdict.Denied(item, DenyReason.WRITTEN_OFF)
        val permit = check.permit ?: return GateVerdict.Denied(item, DenyReason.NO_PERMIT)
        val until = runCatching { LocalDate.parse(permit.validUntil.take(10)) }.getOrNull()
            ?: return GateVerdict.Denied(item, DenyReason.NO_PERMIT)
        return if (until >= today) GateVerdict.Allowed(item, permit) else GateVerdict.Denied(item, DenyReason.EXPIRED)
    }
}

/** K3.5 gate endpoint. A 404 (unknown item) is returned as success with `null`. */
interface GateRepository {
    suspend fun check(itemId: String): Result<GateCheck?>
}

package uz.ttpu.inventar.domain.item

/** A card plus whether it came from the cache because the network failed. */
data class CardResult(val card: ItemCard, val history: List<HistoryEntry>, val fromCache: Boolean)

/** K2.2 item cards (FT-8.1) and number lookup (FT-9.6). Implemented in the data layer. */
interface ItemRepository {
    /** Card + history; falls back to the last-viewed cache when offline (NFT-1.1). */
    suspend fun load(id: String): Result<CardResult>

    /** Card only (one request) — for flows that just need the status, e.g. issuing. */
    suspend fun card(id: String): Result<ItemCard>
    suspend fun findByNumber(number: String): Result<List<ItemSummary>>
}

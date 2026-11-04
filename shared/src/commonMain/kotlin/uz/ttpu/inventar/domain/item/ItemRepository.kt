package uz.ttpu.inventar.domain.item

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.network.ItemApi
import uz.ttpu.inventar.network.asAppError

/** A card plus whether it came from the cache because the network failed. */
data class CardResult(val card: ItemCard, val history: List<HistoryEntry>, val fromCache: Boolean)

/**
 * K2.2: loads item cards, keeping the last [cacheSize] viewed cards in memory so re-opening a card
 * (or opening it without signal) is instant — part of NFT-1.1 "scan → card < 2 s".
 * The full offline list for counting comes from SQLDelight in K4.1, not from this cache.
 */
class ItemRepository(private val api: ItemApi, private val cacheSize: Int = 20) {

    private val cache = LinkedHashMap<String, Pair<ItemCard, List<HistoryEntry>>>()
    private val mutex = Mutex()

    suspend fun load(id: String): Result<CardResult> {
        val card = api.card(id)
        card.onSuccess { fresh ->
            // History is secondary: a failure there must not hide the card.
            val history = api.history(id).getOrElse { cached(id)?.second.orEmpty() }
            remember(id, fresh, history)
            return Result.success(CardResult(fresh, history, fromCache = false))
        }
        val error = card.exceptionOrNull()!!.asAppError()
        val offline = error == AppError.NoConnection || error == AppError.Timeout
        cached(id)?.takeIf { offline }?.let { (c, h) -> return Result.success(CardResult(c, h, fromCache = true)) }
        return Result.failure(card.exceptionOrNull()!!)
    }

    suspend fun findByNumber(number: String): Result<List<ItemSummary>> = api.findByNumber(number)

    private suspend fun cached(id: String) = mutex.withLock { cache[id] }

    private suspend fun remember(id: String, card: ItemCard, history: List<HistoryEntry>) = mutex.withLock {
        cache.remove(id)
        cache[id] = card to history
        while (cache.size > cacheSize) cache.remove(cache.keys.first())
    }
}

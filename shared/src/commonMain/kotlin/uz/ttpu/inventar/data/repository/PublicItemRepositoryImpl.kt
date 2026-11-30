package uz.ttpu.inventar.data.repository

import uz.ttpu.inventar.data.remote.ItemApi
import uz.ttpu.inventar.domain.item.PublicItem
import uz.ttpu.inventar.domain.item.PublicItemRepository

class PublicItemRepositoryImpl(private val api: ItemApi) : PublicItemRepository {
    override suspend fun lookup(id: String): Result<PublicItem> = api.publicCard(id)
}

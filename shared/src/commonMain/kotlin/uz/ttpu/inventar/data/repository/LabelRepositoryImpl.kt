package uz.ttpu.inventar.data.repository

import uz.ttpu.inventar.data.remote.LabelApi
import uz.ttpu.inventar.data.remote.LabelVerificationDto
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.label.LabelRepository

class LabelRepositoryImpl(private val api: LabelApi) : LabelRepository {
    override suspend fun queue(): Result<List<ItemSummary>> = api.queue()

    override suspend fun verify(itemId: String, scannedCode: String, clientId: String): Result<Unit> =
        api.verify(itemId, LabelVerificationDto(scannedCode = scannedCode, clientId = clientId)).map { }
}

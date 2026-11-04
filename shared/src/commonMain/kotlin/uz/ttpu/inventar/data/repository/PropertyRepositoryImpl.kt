package uz.ttpu.inventar.data.repository

import uz.ttpu.inventar.data.remote.ApprovalDecisionDto
import uz.ttpu.inventar.data.remote.PropertyApi
import uz.ttpu.inventar.domain.approval.Approval
import uz.ttpu.inventar.domain.approval.ApprovalRepository
import uz.ttpu.inventar.domain.approval.ApprovalType
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.property.PropertyRepository

class PropertyRepositoryImpl(private val api: PropertyApi) : PropertyRepository {
    override suspend fun myItems(): Result<List<ItemSummary>> = api.myItems()
}

class ApprovalRepositoryImpl(private val api: PropertyApi) : ApprovalRepository {
    override suspend fun pending(): Result<List<Approval>> = api.approvals().map { list ->
        list.map { Approval(it.id, ApprovalType.parse(it.type), it.title, it.item, it.requestedBy, it.requestedAt, it.note) }
    }

    override suspend fun approve(id: String, clientId: String): Result<Unit> = api.approve(id, ApprovalDecisionDto(clientId))

    override suspend fun reject(id: String, reason: String, clientId: String): Result<Unit> =
        api.reject(id, ApprovalDecisionDto(clientId, reason.trim()))
}

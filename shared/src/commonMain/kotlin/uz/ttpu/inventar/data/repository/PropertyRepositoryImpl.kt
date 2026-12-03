package uz.ttpu.inventar.data.repository

import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.AppException
import uz.ttpu.inventar.data.remote.ApprovalDecisionDto
import uz.ttpu.inventar.data.remote.ItemApi
import uz.ttpu.inventar.data.remote.PropertyApi
import uz.ttpu.inventar.domain.approval.Approval
import uz.ttpu.inventar.domain.approval.ApprovalRepository
import uz.ttpu.inventar.domain.approval.ApprovalType
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.property.PropertyRepository

class PropertyRepositoryImpl(private val api: PropertyApi) : PropertyRepository {
    override suspend fun myItems(): Result<List<ItemSummary>> = api.myItems()
}

internal class BackendPropertyRepository(
    private val items: ItemApi,
    private val session: SessionRepository,
) : PropertyRepository {
    override suspend fun myItems(): Result<List<ItemSummary>> {
        val user = (session.state.value as? SessionState.LoggedIn)?.user
            ?: return Result.failure(AppException(AppError.SessionExpired))
        val employeeId = user.employeeId ?: return Result.success(emptyList())
        return items.itemsForCustodian(employeeId)
    }
}

class ApprovalRepositoryImpl(private val api: PropertyApi) : ApprovalRepository {
    override suspend fun pending(): Result<List<Approval>> = api.approvals().map { list ->
        list.map { Approval(it.id, ApprovalType.parse(it.type), it.title, it.item, it.requestedBy, it.requestedAt, it.note) }
    }

    override suspend fun approve(id: String, clientId: String): Result<Unit> = api.approve(id, ApprovalDecisionDto(clientId))

    override suspend fun reject(id: String, reason: String, clientId: String): Result<Unit> =
        api.reject(id, ApprovalDecisionDto(clientId, reason.trim()))
}

package uz.ttpu.inventar.data.repository

import uz.ttpu.inventar.data.remote.ConfirmRequestDto
import uz.ttpu.inventar.data.remote.IssueRequestDto
import uz.ttpu.inventar.data.remote.MovementApi
import uz.ttpu.inventar.data.remote.RejectRequestDto
import uz.ttpu.inventar.data.remote.TransferRequestDto
import uz.ttpu.inventar.domain.movement.TransferOrder
import uz.ttpu.inventar.domain.movement.EmployeeSummary
import uz.ttpu.inventar.domain.movement.IssueOrder
import uz.ttpu.inventar.domain.movement.MovementRepository
import uz.ttpu.inventar.domain.movement.OneTimeCode
import uz.ttpu.inventar.domain.movement.PendingAcceptance

class MovementRepositoryImpl(private val api: MovementApi) : MovementRepository {
    override suspend fun searchEmployees(query: String): Result<List<EmployeeSummary>> = api.searchEmployees(query)

    override suspend fun issue(order: IssueOrder): Result<String> = api.issue(
        IssueRequestDto(
            clientId = order.clientId,
            itemId = order.itemId,
            roomId = order.roomId,
            recipientId = order.recipientId,
            serviceLetterNumber = order.basis.serviceLetterNumber?.trim()?.ifEmpty { null },
            exceptionNote = order.basis.exceptionNote?.trim()?.ifEmpty { null },
        ),
    ).map { it.issueId }

    override suspend fun transfer(order: TransferOrder): Result<String> = api.transfer(
        TransferRequestDto(order.clientId, order.itemId, order.roomId, order.newResponsibleId, order.reason?.trim()?.ifEmpty { null }),
    ).map { it.transferId }

    override suspend fun pendingAcceptances(): Result<List<PendingAcceptance>> = api.pendingAcceptances()

    override suspend fun requestCode(issueId: String): Result<OneTimeCode> =
        api.requestCode(issueId).map { OneTimeCode(it.sentTo, it.expiresInSeconds) }

    override suspend fun confirm(issueId: String, code: String, clientId: String): Result<Unit> =
        api.confirm(issueId, ConfirmRequestDto(code, clientId))

    override suspend fun reject(issueId: String, reason: String, clientId: String): Result<Unit> =
        api.reject(issueId, RejectRequestDto(reason, clientId))
}

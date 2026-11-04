package uz.ttpu.inventar.data.repository

import uz.ttpu.inventar.data.remote.FaultApi
import uz.ttpu.inventar.domain.fault.FaultReceipt
import uz.ttpu.inventar.domain.fault.FaultReport
import uz.ttpu.inventar.domain.fault.FaultRepository

class FaultRepositoryImpl(private val api: FaultApi) : FaultRepository {
    override suspend fun report(report: FaultReport): Result<FaultReceipt> =
        api.report(report.clientId, report.itemId, report.description.trim(), report.urgency.name, report.photo)
            .map { FaultReceipt(it.ticketId, it.underWarranty, it.supplierContact) }
}

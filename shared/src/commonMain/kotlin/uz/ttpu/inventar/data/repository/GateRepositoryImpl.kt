package uz.ttpu.inventar.data.repository

import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.data.remote.GateApi
import uz.ttpu.inventar.domain.gate.GateCheck
import uz.ttpu.inventar.domain.gate.GateRepository

class GateRepositoryImpl(private val api: GateApi) : GateRepository {
    override suspend fun check(itemId: String): Result<GateCheck?> =
        api.check(itemId).fold(
            onSuccess = { Result.success(GateCheck(it.item, it.permit)) },
            // Unknown item is an answer ("no permit"), not an error the guard must retry.
            onFailure = { e -> if (e.asAppError() == AppError.NotFound) Result.success(null) else Result.failure(e) },
        )
}

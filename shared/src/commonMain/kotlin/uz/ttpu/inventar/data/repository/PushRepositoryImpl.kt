package uz.ttpu.inventar.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.AppException
import uz.ttpu.inventar.data.remote.apiCall
import uz.ttpu.inventar.domain.push.PushRepository
import uz.ttpu.inventar.platform.SecureStore

@Serializable
data class PushTokenDto(val pushToken: String)

/**
 * K3.6: `PUT /devices/{deviceId}/push-token`. The device ID is the one created at login
 * (SessionRepositoryImpl, same secure-store key); without it the phone isn't registered yet.
 */
class PushRepositoryImpl(private val client: HttpClient, private val store: SecureStore) : PushRepository {
    override suspend fun register(token: String): Result<Unit> {
        val deviceId = store.get(KEY_DEVICE_ID) ?: return Result.failure(AppException(AppError.Unknown("device not registered")))
        return apiCall {
            client.put("api/v1/devices/${deviceId.encodeURLPathPart()}/push-token") { setBody(PushTokenDto(token)) }.let { }
        }
    }

    private companion object {
        const val KEY_DEVICE_ID = "device.id"
    }
}

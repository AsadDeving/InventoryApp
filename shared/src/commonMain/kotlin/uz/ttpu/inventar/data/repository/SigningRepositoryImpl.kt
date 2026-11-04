package uz.ttpu.inventar.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.data.remote.apiCall
import uz.ttpu.inventar.domain.signing.SignChallenge
import uz.ttpu.inventar.domain.signing.SignPurpose
import uz.ttpu.inventar.domain.signing.SignStatus
import uz.ttpu.inventar.domain.signing.SigningRepository

@Serializable
data class SignStartDto(val purpose: String, val documentId: String, val clientId: String)

@Serializable
data class SignChallengeDto(val challengeId: String, val deepLink: String, val expiresInSeconds: Int = 120)

@Serializable
data class SignStatusDto(val status: String)

/** K5.1 draft endpoints: `POST /signing/challenges`, `GET /signing/challenges/{id}`. */
class SigningRepositoryImpl(private val client: HttpClient) : SigningRepository {
    override suspend fun start(purpose: SignPurpose, documentId: String, clientId: String): Result<SignChallenge> =
        apiCall<SignChallengeDto> {
            client.post("api/v1/signing/challenges") { setBody(SignStartDto(purpose.name, documentId, clientId)) }.body()
        }.map { SignChallenge(it.challengeId, it.deepLink, it.expiresInSeconds) }

    override suspend fun status(challengeId: String): Result<SignStatus> = apiCall<SignStatusDto> {
        client.get("api/v1/signing/challenges/${challengeId.encodeURLPathPart()}").body()
    }.map { dto -> SignStatus.entries.firstOrNull { it.name == dto.status } ?: SignStatus.PENDING }
}

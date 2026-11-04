package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.domain.movement.EmployeeSummary
import uz.ttpu.inventar.domain.movement.PendingAcceptance

@Serializable
data class IssueRequestDto(
    val clientId: String,
    val itemId: String,
    val roomId: String,
    val recipientId: String,
    val serviceLetterNumber: String? = null,
    val exceptionNote: String? = null,
)

@Serializable
data class TransferRequestDto(
    val clientId: String,
    val itemId: String,
    val roomId: String,
    val newResponsibleId: String,
    val reason: String? = null,
)

@Serializable
data class TransferCreatedDto(val transferId: String)

@Serializable
data class IssueCreatedDto(val issueId: String, val status: String)

@Serializable
data class OtpSentDto(
    /** Masked destination, e.g. "+998 ** *** 12 34". */
    val sentTo: String,
    val expiresInSeconds: Int,
)

@Serializable
data class ConfirmRequestDto(val code: String, val clientId: String)

@Serializable
data class RejectRequestDto(val reason: String, val clientId: String)

/** Issue / acceptance endpoints from api/openapi.yaml (draft, K3.1). */
class MovementApi(private val client: HttpClient) {

    suspend fun searchEmployees(query: String): Result<List<EmployeeSummary>> = apiCall {
        client.get("api/v1/employees") { parameter("query", query) }.body()
    }

    /** FT-5.2: warehouse issues an item to a room and a recipient; it becomes "Yo'lda". */
    suspend fun issue(body: IssueRequestDto): Result<IssueCreatedDto> = apiCall {
        client.post("api/v1/issues") { setBody(body) }.body()
    }

    /** FT-6.1 transfer between rooms / responsible persons. */
    suspend fun transfer(body: TransferRequestDto): Result<TransferCreatedDto> = apiCall {
        client.post("api/v1/transfers") { setBody(body) }.body()
    }

    suspend fun pendingAcceptances(): Result<List<PendingAcceptance>> = apiCall {
        client.get("api/v1/acceptances/pending").body()
    }

    /** FT-5.3: one-time code sent to the recipient (E-IMZO signing replaces this in M5). */
    suspend fun requestCode(issueId: String): Result<OtpSentDto> = apiCall {
        client.post("api/v1/acceptances/${issueId.encodeURLPathPart()}/otp").body()
    }

    suspend fun confirm(issueId: String, body: ConfirmRequestDto): Result<Unit> = apiCall {
        client.post("api/v1/acceptances/${issueId.encodeURLPathPart()}/confirm") { setBody(body) }.let { }
    }

    /** FT-5.4: rejecting with a reason returns the item to the warehouse. */
    suspend fun reject(issueId: String, body: RejectRequestDto): Result<Unit> = apiCall {
        client.post("api/v1/acceptances/${issueId.encodeURLPathPart()}/reject") { setBody(body) }.let { }
    }
}

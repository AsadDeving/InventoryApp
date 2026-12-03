package uz.ttpu.inventar.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.serialization.Serializable

@Serializable
data class FaultCreatedDto(
    val ticketId: String,
    val underWarranty: Boolean = false,
    val supplierContact: String? = null,
)

/** FT-7.1 fault report as multipart: fields + optional photo (draft OpenAPI, K3.3). */
class FaultApi(private val client: HttpClient) {
    suspend fun report(
        clientId: String,
        itemId: String,
        description: String,
        urgency: String,
        photo: ByteArray?,
    ): Result<FaultCreatedDto> = apiCall {
        client.submitFormWithBinaryData(
            url = "api/v1/faults",
            formData = formData {
                append("clientId", clientId)
                append("itemId", itemId)
                append("description", description)
                append("urgency", urgency)
                if (photo != null) {
                    append(
                        "photo",
                        photo,
                        Headers.build {
                            append(HttpHeaders.ContentType, "image/jpeg")
                            append(HttpHeaders.ContentDisposition, "filename=\"fault.jpg\"")
                        },
                    )
                }
            },
        ).body()
    }
}

package uz.ttpu.inventar.data.repository

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.serialization.Serializable
import uz.ttpu.inventar.data.remote.apiCall
import uz.ttpu.inventar.domain.writeoff.WriteOffApplication
import uz.ttpu.inventar.domain.writeoff.WriteOffRepository

@Serializable
data class WriteOffCreatedDto(val applicationId: String)

/** FT-11.2 step 1 as multipart (`POST /write-offs`), same shape as fault reports (D62). Idempotent on clientId. */
class WriteOffRepositoryImpl(private val client: HttpClient) : WriteOffRepository {
    override suspend fun submit(application: WriteOffApplication): Result<String> = apiCall<WriteOffCreatedDto> {
        client.submitFormWithBinaryData(
            url = "api/v1/write-offs",
            formData = formData {
                append("clientId", application.clientId)
                append("itemId", application.itemId)
                append("reason", application.reason.name)
                append("description", application.description.trim())
                application.photos.forEachIndexed { i, jpeg ->
                    append(
                        "photo",
                        jpeg,
                        Headers.build {
                            append(HttpHeaders.ContentType, "image/jpeg")
                            append(HttpHeaders.ContentDisposition, "filename=\"writeoff-$i.jpg\"")
                        },
                    )
                }
            },
        ).body()
    }.map { it.applicationId }
}

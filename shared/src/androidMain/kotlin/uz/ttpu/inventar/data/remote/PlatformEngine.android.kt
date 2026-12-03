package uz.ttpu.inventar.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.CertificatePinner

actual fun platformHttpEngine(config: ApiConfig): HttpClientEngine = OkHttp.create {
    if (config.certificatePins.isNotEmpty()) {
        config {
            certificatePinner(
                CertificatePinner.Builder().apply { config.certificatePins.forEach { add(config.host, it) } }.build(),
            )
        }
    }
}

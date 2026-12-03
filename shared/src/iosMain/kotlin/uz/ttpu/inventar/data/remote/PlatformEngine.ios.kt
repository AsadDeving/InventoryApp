package uz.ttpu.inventar.data.remote

import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.engine.darwin.certificates.CertificatePinner

actual fun platformHttpEngine(config: ApiConfig): HttpClientEngine = Darwin.create {
    if (config.certificatePins.isNotEmpty()) {
        handleChallenge(
            CertificatePinner.Builder().apply { config.certificatePins.forEach { add(config.host, it) } }.build(),
        )
    }
}

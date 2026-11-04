package uz.ttpu.inventar.data.remote

/**
 * Where the API lives. Supplied by each app at startup:
 * - Android debug: Prism mock on the laptop, `http://10.0.2.2:4010/` (emulator → host)
 * - release: the university server (TLS 1.2+, NFT-3.3)
 */
data class ApiConfig(
    val baseUrl: String,
    val appVersion: String,
    val requestTimeoutMillis: Long = 15_000,
    val connectTimeoutMillis: Long = 10_000,
)

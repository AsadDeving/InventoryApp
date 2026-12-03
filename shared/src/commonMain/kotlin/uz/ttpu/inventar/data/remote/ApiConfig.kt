package uz.ttpu.inventar.data.remote

/**
 * Where the API lives. Supplied by each app at startup:
 * - Android debug: the Prism mock on port 4010 or the backend on port 8080 (emulator → host)
 * - release: the university server (TLS 1.2+, NFT-3.3)
 */
data class ApiConfig(
    val baseUrl: String,
    val appVersion: String,
    val requestTimeoutMillis: Long = 15_000,
    val connectTimeoutMillis: Long = 10_000,
    /**
     * K6.1 certificate pinning: SHA-256 SPKI pins (`sha256/AAAA…=`) for the API host. Give at least
     * two (current + backup key) so a certificate renewal doesn't lock every phone out.
     * Empty = no pinning (debug against the Prism mock).
     */
    val certificatePins: List<String> = emptyList(),
    /** K6.1: HTTP log lines (method, URL, status). Off in release builds. */
    val logHttp: Boolean = true,
    /** Use the backend export for flows that have been integrated with it. */
    val useBackendApi: Boolean = false,
) {
    /** Host part of [baseUrl], for pinning. */
    val host: String get() = baseUrl.substringAfter("://").substringBefore('/').substringBefore(':')
}

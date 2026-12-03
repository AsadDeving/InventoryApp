package uz.ttpu.inventar.data.remote

import io.ktor.client.engine.HttpClientEngine

/**
 * OkHttp on Android, Darwin (NSURLSession) on iOS. When [ApiConfig.certificatePins] is set, the
 * engine refuses any TLS certificate for [ApiConfig.host] whose key isn't pinned (K6.1, NFT-3.3):
 * a proxy with a user-installed CA can't read tokens or inventory data.
 */
expect fun platformHttpEngine(config: ApiConfig): HttpClientEngine

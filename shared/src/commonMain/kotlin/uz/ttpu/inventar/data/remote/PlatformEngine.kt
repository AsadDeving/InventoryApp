package uz.ttpu.inventar.data.remote

import io.ktor.client.engine.HttpClientEngine

/** OkHttp on Android, Darwin (NSURLSession) on iOS. */
expect fun platformHttpEngine(): HttpClientEngine

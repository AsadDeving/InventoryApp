package uz.ttpu.inventar.di

import org.koin.dsl.module
import uz.ttpu.inventar.network.AuthApi
import uz.ttpu.inventar.network.ItemApi
import uz.ttpu.inventar.network.LabelApi
import uz.ttpu.inventar.network.InitialLabelingApi
import uz.ttpu.inventar.network.MovementApi
import uz.ttpu.inventar.network.SessionEvents
import uz.ttpu.inventar.network.createHttpClient
import uz.ttpu.inventar.network.platformHttpEngine

/**
 * Needs from the app: an [uz.ttpu.inventar.network.ApiConfig] and a [uz.ttpu.inventar.network.TokenStore].
 * The engine is a separate definition so tests can swap in Ktor's MockEngine.
 */
val networkModule = module {
    single { SessionEvents() }
    single { platformHttpEngine() }
    single {
        val events: SessionEvents = get()
        createHttpClient(
            engine = get(),
            config = get(),
            tokenStore = get(),
            onSessionExpired = { events.notifyExpired() },
        )
    }
    single { AuthApi(get()) }
    single { ItemApi(get()) }
    single { LabelApi(get()) }
    single { InitialLabelingApi(get()) }
    single { MovementApi(get()) }
}

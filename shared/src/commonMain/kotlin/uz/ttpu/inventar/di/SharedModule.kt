package uz.ttpu.inventar.di

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import uz.ttpu.inventar.domain.auth.InactivityTimer
import uz.ttpu.inventar.domain.auth.SecureTokenStore
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.feature.home.HomeViewModel
import uz.ttpu.inventar.feature.login.LoginViewModel
import uz.ttpu.inventar.feature.root.RootViewModel
import uz.ttpu.inventar.network.TokenStore
import uz.ttpu.inventar.platform.currentPlatform

/** Qualifier for the process-wide scope (outlives any screen). */
val AppScope = named("appScope")

/**
 * Dependencies shared by Android and iOS.
 * Needs from the platform module: [uz.ttpu.inventar.platform.SecureStore] and
 * [uz.ttpu.inventar.network.ApiConfig].
 */
val sharedModule: Module = module {
    single { currentPlatform() }
    single<CoroutineScope>(AppScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single<TokenStore> { SecureTokenStore(get()) }
    single { InactivityTimer() }
    single {
        SessionRepository(
            api = get(),
            tokens = get(),
            secureStore = get(),
            platform = get(),
            config = get(),
            events = get(),
            inactivity = get(),
            scope = get(AppScope),
        )
    }
    viewModel { HomeViewModel(get()) }
    viewModel { RootViewModel(get()) }
    viewModel { LoginViewModel(get()) }
}

/**
 * Single entry point both apps call at startup.
 * Android passes `androidContext(...)` through [appDeclaration]; iOS calls [initKoinIos].
 */
fun initKoin(extraModules: List<Module> = emptyList(), appDeclaration: KoinAppDeclaration = {}): KoinApplication =
    startKoin {
        appDeclaration()
        modules(listOf(sharedModule, networkModule) + extraModules)
    }

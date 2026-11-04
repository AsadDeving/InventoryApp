package uz.ttpu.inventar.di

import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import uz.ttpu.inventar.feature.home.HomeViewModel
import uz.ttpu.inventar.platform.currentPlatform

/** Dependencies shared by Android and iOS. Network, DB and sync modules get added here in K1.2+ . */
val sharedModule: Module = module {
    single { currentPlatform() }
    viewModel { HomeViewModel(get()) }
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

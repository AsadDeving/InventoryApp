package uz.ttpu.inventar.di

import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.dsl.module
import uz.ttpu.inventar.feature.home.HomeViewModel
import uz.ttpu.inventar.feature.login.LoginViewModel
import uz.ttpu.inventar.feature.root.RootViewModel
import uz.ttpu.inventar.network.ApiConfig
import uz.ttpu.inventar.platform.KeychainSecureStore
import uz.ttpu.inventar.platform.SecureStore

/** Swift has no default arguments or reified generics, so iOS gets plain functions. */
fun initKoinIos(baseUrl: String, appVersion: String) {
    initKoin(
        extraModules = listOf(
            module {
                single<SecureStore> { KeychainSecureStore() }
                single { ApiConfig(baseUrl = baseUrl, appVersion = appVersion) }
            },
        ),
    )
}

object IosViewModels : KoinComponent {
    fun home(): HomeViewModel = get()
    fun root(): RootViewModel = get()
    fun login(): LoginViewModel = get()
}

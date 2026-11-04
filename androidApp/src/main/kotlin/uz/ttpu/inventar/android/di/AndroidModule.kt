package uz.ttpu.inventar.android.di

import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import uz.ttpu.inventar.android.BuildConfig
import uz.ttpu.inventar.network.ApiConfig
import uz.ttpu.inventar.platform.KeystoreSecureStore
import uz.ttpu.inventar.platform.SecureStore

/** What the shared graph needs from Android (see SharedModuleTest for the contract). */
val androidModule = module {
    single<SecureStore> { KeystoreSecureStore(androidContext()) }
    single { ApiConfig(baseUrl = BuildConfig.API_BASE_URL, appVersion = BuildConfig.VERSION_NAME) }
}

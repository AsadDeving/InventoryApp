package uz.ttpu.inventar.di

import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.dsl.module
import uz.ttpu.inventar.feature.home.HomeViewModel
import uz.ttpu.inventar.feature.login.LoginViewModel
import uz.ttpu.inventar.feature.root.RootViewModel
import uz.ttpu.inventar.network.ApiConfig
import uz.ttpu.inventar.platform.KeychainSecureStore
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.platform.Scanner
import uz.ttpu.inventar.platform.SecureStore
import uz.ttpu.inventar.feature.scan.ScannerViewModel
import uz.ttpu.inventar.feature.item.ItemCardViewModel
import uz.ttpu.inventar.feature.label.LabelVerificationViewModel
import uz.ttpu.inventar.feature.labeling.InitialLabelingViewModel

/** Swift has no default arguments or reified generics, so iOS gets plain functions. */
fun initKoinIos(
    baseUrl: String,
    appVersion: String,
    qrDomains: List<String>,
    scanner: Scanner,
    scanFeedback: ScanFeedback,
) {
    initKoin(
        extraModules = listOf(
            module {
                single<SecureStore> { KeychainSecureStore() }
                single { ApiConfig(baseUrl = baseUrl, appVersion = appVersion) }
                single { ScanConfig(qrDomains.toSet()) }
                single { scanner }
                single { scanFeedback }
            },
        ),
    )
}

object IosViewModels : KoinComponent {
    fun home(): HomeViewModel = get()
    fun root(): RootViewModel = get()
    fun login(): LoginViewModel = get()
    fun scanner(): ScannerViewModel = get()
    fun itemCard(): ItemCardViewModel = get()
    fun labelVerification(): LabelVerificationViewModel = get()
    fun initialLabeling(): InitialLabelingViewModel = get()
}

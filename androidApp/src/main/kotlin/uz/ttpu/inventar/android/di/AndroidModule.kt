package uz.ttpu.inventar.android.di

import org.koin.android.ext.koin.androidContext
import app.cash.sqldelight.db.SqlDriver
import org.koin.dsl.module
import uz.ttpu.inventar.android.platform.BluetoothLabelPrinter
import uz.ttpu.inventar.platform.LabelPrinter
import uz.ttpu.inventar.android.platform.AndroidSigner
import uz.ttpu.inventar.platform.Signer
import uz.ttpu.inventar.android.sync.AndroidConnectivity
import uz.ttpu.inventar.platform.Connectivity
import uz.ttpu.inventar.data.local.openEncryptedDatabase
import uz.ttpu.inventar.android.BuildConfig
import uz.ttpu.inventar.android.scan.AndroidScanFeedback
import uz.ttpu.inventar.android.scan.AndroidScanner
import uz.ttpu.inventar.di.ScanConfig
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.platform.KeystoreSecureStore
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.platform.Scanner
import uz.ttpu.inventar.platform.SecureStore

/** What the shared graph needs from Android (see SharedModuleTest for the contract). */
val androidModule = module {
    single<SecureStore> { KeystoreSecureStore(androidContext()) }
    single {
        ApiConfig(
            baseUrl = BuildConfig.API_BASE_URL,
            appVersion = BuildConfig.VERSION_NAME,
            certificatePins = BuildConfig.CERT_PINS.split(',').map(String::trim).filter(String::isNotEmpty),
            logHttp = BuildConfig.DEBUG, // K6.1: no request logs in release
            useBackendApi = BuildConfig.USE_BACKEND_API,
        )
    }
    single { ScanConfig(BuildConfig.QR_DOMAINS.split(',').map(String::trim).filter(String::isNotEmpty).toSet()) }
    single { AndroidScanner() }
    single<Scanner> { get<AndroidScanner>() }
    single<ScanFeedback> { AndroidScanFeedback(androidContext()) }
    // K4.1/K6.1: encrypted offline database.
    single<SqlDriver> { openEncryptedDatabase(androidContext(), get()) }
    single<Connectivity> { AndroidConnectivity(androidContext()) }
    single<Signer> { AndroidSigner(androidContext()) }
    single<LabelPrinter> { BluetoothLabelPrinter(androidContext()) }
}

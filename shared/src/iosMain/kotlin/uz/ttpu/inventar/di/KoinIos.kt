package uz.ttpu.inventar.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import kotlinx.coroutines.launch
import org.koin.dsl.module
import org.koin.mp.KoinPlatform
import uz.ttpu.inventar.presentation.home.HomeViewModel
import uz.ttpu.inventar.presentation.item.ItemCardViewModel
import uz.ttpu.inventar.presentation.label.LabelVerificationViewModel
import uz.ttpu.inventar.presentation.labeling.InitialLabelingViewModel
import uz.ttpu.inventar.presentation.issue.IssueViewModel
import uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel
import uz.ttpu.inventar.presentation.login.LoginViewModel
import uz.ttpu.inventar.presentation.root.RootViewModel
import uz.ttpu.inventar.presentation.scan.ScannerViewModel
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.platform.KeychainSecureStore
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.platform.SecureStore
import kotlin.reflect.KClass
import uz.ttpu.inventar.domain.movement.MovementKind

/**
 * Call once from the iOS app's `init` (see docs/ios-integration.md).
 * Swift has no default arguments or reified generics, so iOS gets plain functions.
 *
 * Hardware/camera scans are not a stream on iOS: Swift calls `viewModel.onScan(...)` /
 * `onCameraCode(...)` directly from the screen that is visible.
 */
fun initKoinIos(
    baseUrl: String,
    appVersion: String,
    qrDomains: List<String>,
    scanFeedback: ScanFeedback,
) = initKoinIos(baseUrl, appVersion, qrDomains, scanFeedback, uz.ttpu.inventar.platform.AssumeOnline)

/**
 * K4.5: same as above plus a real network watcher (Swift class implementing `Connectivity`
 * with NWPathMonitor), so the outbox uploads the moment the phone is back online (FT-14.5).
 */
fun initKoinIos(
    baseUrl: String,
    appVersion: String,
    qrDomains: List<String>,
    scanFeedback: ScanFeedback,
    connectivity: uz.ttpu.inventar.platform.Connectivity,
) {
    initKoin(
        extraModules = listOf(
            module {
                single<SecureStore> { KeychainSecureStore() }
                single { ApiConfig(baseUrl = baseUrl, appVersion = appVersion) }
                single { ScanConfig(qrDomains.toSet()) }
                single { scanFeedback }
                single<app.cash.sqldelight.db.SqlDriver> { uz.ttpu.inventar.data.local.openIosDatabase() }
                single<uz.ttpu.inventar.platform.Connectivity> { connectivity }
            },
        ),
    )
    // K4.3: start uploading the outbox and syncing the push token for the whole app lifetime.
    KoinPlatform.getKoin().get<uz.ttpu.inventar.domain.sync.SyncScheduler>()
    KoinPlatform.getKoin().get<uz.ttpu.inventar.domain.push.PushTokenSync>()
}

/** K4.3: iOS background task (BGProcessingTask) calls this to upload the outbox; completion gets true on success. */
fun syncOutboxNow(completion: (Boolean) -> Unit) {
    val scope = KoinPlatform.getKoin().get<kotlinx.coroutines.CoroutineScope>(AppScope)
    scope.launch { completion(KoinPlatform.getKoin().get<uz.ttpu.inventar.domain.sync.SyncRepository>().syncNow().isSuccess) }
}

/** K3.6: call from `didRegisterForRemoteNotifications` / FCM token callback. */
fun onPushToken(token: String) = KoinPlatform.getKoin().get<uz.ttpu.inventar.domain.push.PushTokenSync>().onNewToken(token)

/** K3.6: call when the user taps a notification; `userInfo` as String→String. The shell then navigates. */
fun onPushOpened(data: Map<String, String>) = KoinPlatform.getKoin().get<uz.ttpu.inventar.domain.push.PushInbox>().open(data)

/**
 * Owns the ViewModels of one SwiftUI screen. Keep it in the screen's holder object and call
 * [clear] when the screen goes away, so `viewModelScope` is cancelled (no leaked requests).
 * Asking twice for the same type returns the same instance.
 */
class IosScreenScope : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    private val provider = ViewModelProvider.create(
        owner = this,
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
                if (modelClass == IssueViewModel::class) {
                    val kind = if (extras[ViewModelProvider.VIEW_MODEL_KEY]?.endsWith("TRANSFER") == true) MovementKind.TRANSFER else MovementKind.ISSUE
                    @Suppress("UNCHECKED_CAST")
                    KoinPlatform.getKoin().get<IssueViewModel> { org.koin.core.parameter.parametersOf(kind) } as T
                } else {
                    KoinPlatform.getKoin().get(modelClass)
                }
        },
    )

    fun root(): RootViewModel = provider[RootViewModel::class]
    fun home(): HomeViewModel = provider[HomeViewModel::class]
    fun login(): LoginViewModel = provider[LoginViewModel::class]
    fun scanner(): ScannerViewModel = provider[ScannerViewModel::class]
    fun itemCard(): ItemCardViewModel = provider[ItemCardViewModel::class]
    fun labelVerification(): LabelVerificationViewModel = provider[LabelVerificationViewModel::class]
    fun initialLabeling(): InitialLabelingViewModel = provider[InitialLabelingViewModel::class]
    /** Issue (warehouse) and transfer share one ViewModel; Swift picks the kind once per screen. */
    fun issue(): IssueViewModel = provider.get(IssueViewModel::class.qualifiedName + ".ISSUE", IssueViewModel::class)
    fun transfer(): IssueViewModel = provider.get(IssueViewModel::class.qualifiedName + ".TRANSFER", IssueViewModel::class)
    fun acceptance(): AcceptanceViewModel = provider[AcceptanceViewModel::class]
    fun faultReport(): uz.ttpu.inventar.presentation.fault.FaultReportViewModel = provider[uz.ttpu.inventar.presentation.fault.FaultReportViewModel::class]

    fun myProperty(): uz.ttpu.inventar.presentation.property.MyPropertyViewModel = provider[uz.ttpu.inventar.presentation.property.MyPropertyViewModel::class]
    fun approvals(): uz.ttpu.inventar.presentation.approval.ApprovalsViewModel = provider[uz.ttpu.inventar.presentation.approval.ApprovalsViewModel::class]
    fun gate(): uz.ttpu.inventar.presentation.gate.GateViewModel = provider[uz.ttpu.inventar.presentation.gate.GateViewModel::class]
    fun shell(): uz.ttpu.inventar.presentation.shell.ShellViewModel = provider[uz.ttpu.inventar.presentation.shell.ShellViewModel::class]
    fun counting(): uz.ttpu.inventar.presentation.counting.CountingViewModel = provider[uz.ttpu.inventar.presentation.counting.CountingViewModel::class]
    fun conflicts(): uz.ttpu.inventar.presentation.counting.ConflictsViewModel = provider[uz.ttpu.inventar.presentation.counting.ConflictsViewModel::class]
    fun reprint(): uz.ttpu.inventar.presentation.label.ReprintViewModel = provider[uz.ttpu.inventar.presentation.label.ReprintViewModel::class]
    fun writeOff(): uz.ttpu.inventar.presentation.writeoff.WriteOffViewModel = provider[uz.ttpu.inventar.presentation.writeoff.WriteOffViewModel::class]
    fun profile(): uz.ttpu.inventar.presentation.profile.ProfileViewModel = provider[uz.ttpu.inventar.presentation.profile.ProfileViewModel::class]
    fun publicQr(): uz.ttpu.inventar.presentation.publicqr.PublicQrViewModel = provider[uz.ttpu.inventar.presentation.publicqr.PublicQrViewModel::class]

    fun clear() = viewModelStore.clear()
}

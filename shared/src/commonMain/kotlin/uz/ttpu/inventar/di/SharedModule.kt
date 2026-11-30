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
import uz.ttpu.inventar.presentation.writeoff.WriteOffViewModel
import uz.ttpu.inventar.domain.label.LabelTemplate
import uz.ttpu.inventar.platform.LabelPrinter
import uz.ttpu.inventar.platform.NoPrinter
import uz.ttpu.inventar.presentation.label.ReprintViewModel
import uz.ttpu.inventar.domain.signing.SigningFlow
import uz.ttpu.inventar.platform.NoSigner
import uz.ttpu.inventar.platform.Signer
import uz.ttpu.inventar.domain.sync.SyncScheduler
import uz.ttpu.inventar.platform.AssumeOnline
import uz.ttpu.inventar.platform.Connectivity
import uz.ttpu.inventar.presentation.counting.ConflictsViewModel
import uz.ttpu.inventar.presentation.counting.CountingViewModel
import uz.ttpu.inventar.domain.push.PushInbox
import uz.ttpu.inventar.domain.push.PushTokenSync
import uz.ttpu.inventar.presentation.shell.ShellViewModel
import uz.ttpu.inventar.core.Today
import uz.ttpu.inventar.presentation.gate.GateViewModel
import uz.ttpu.inventar.presentation.approval.ApprovalsViewModel
import uz.ttpu.inventar.presentation.property.MyPropertyViewModel
import uz.ttpu.inventar.domain.auth.InactivityTimer
import uz.ttpu.inventar.data.local.SecureTokenStore
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.data.repository.SessionRepositoryImpl
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.ScanSession
import uz.ttpu.inventar.presentation.scan.ScannerViewModel
import uz.ttpu.inventar.presentation.item.ItemCardViewModel
import uz.ttpu.inventar.domain.label.LabelVerifier
import uz.ttpu.inventar.presentation.label.LabelVerificationViewModel
import uz.ttpu.inventar.presentation.labeling.InitialLabelingViewModel
import uz.ttpu.inventar.presentation.issue.IssueViewModel
import uz.ttpu.inventar.presentation.fault.FaultReportViewModel
import uz.ttpu.inventar.domain.movement.MovementKind
import uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel
import uz.ttpu.inventar.domain.labeling.InitialLabelingDraftStore
import uz.ttpu.inventar.data.local.SecureInitialLabelingDraftStore
import uz.ttpu.inventar.data.local.SecureUserSettingsRepository
import uz.ttpu.inventar.domain.settings.UserSettingsRepository
import uz.ttpu.inventar.presentation.home.HomeViewModel
import uz.ttpu.inventar.presentation.login.LoginViewModel
import uz.ttpu.inventar.presentation.profile.ProfileViewModel
import uz.ttpu.inventar.presentation.publicqr.PublicQrViewModel
import uz.ttpu.inventar.presentation.root.RootViewModel
import uz.ttpu.inventar.data.remote.TokenStore
import uz.ttpu.inventar.platform.currentPlatform

/** FT-4.2: domains our QR labels link to. */
data class ScanConfig(val qrDomains: Set<String>)

/** Qualifier for the process-wide scope (outlives any screen). */
val AppScope = named("appScope")

/**
 * Dependencies shared by Android and iOS.
 * Needs from the platform module: [uz.ttpu.inventar.platform.SecureStore],
 * [uz.ttpu.inventar.data.remote.ApiConfig], [ScanConfig] and [uz.ttpu.inventar.platform.ScanFeedback].
 */
val sharedModule: Module = module {
    single { currentPlatform() }
    single<CoroutineScope>(AppScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single<TokenStore> { SecureTokenStore(get()) }
    single { InactivityTimer() }
    single<SessionRepository> {
        SessionRepositoryImpl(
            api = get(),
            tokens = get(),
            secureStore = get(),
            platform = get(),
            config = get(),
            events = get(),
            inactivity = get(),
            scope = get(AppScope),
            wipeLocalData = { getOrNull<uz.ttpu.inventar.data.local.LocalDatabase>()?.wipe() },
        )
    }
    single { QrParser(get<ScanConfig>().qrDomains) }
    factory { ScanSession(get()) }
    single<UserSettingsRepository> { SecureUserSettingsRepository(get()) }
    viewModel { HomeViewModel(get(), get(), get(), get()) }
    viewModel { ProfileViewModel(get(), get(), get(), get()) }
    viewModel { ScannerViewModel(get(), get()) }
    viewModel { ItemCardViewModel(get()) }
    single { LabelVerifier(get()) }
    viewModel { LabelVerificationViewModel(get(), get(), get()) }
    single<InitialLabelingDraftStore> { SecureInitialLabelingDraftStore(get()) }
    viewModel { InitialLabelingViewModel(get(), get(), get(), get(), get()) }
    viewModel { (kind: MovementKind) -> IssueViewModel(kind, get(), get(), get(), get()) }
    // K5.1: platforms override Signer (Android opens E-IMZO Mobile).
    single<Signer> { NoSigner }
    // K5.2: Android overrides with the Bluetooth printer; QR links use the first configured domain.
    single<LabelPrinter> { NoPrinter }
    single { LabelTemplate(get<ScanConfig>().qrDomains.first()) }
    viewModel { ReprintViewModel(get(), get(), get(), get()) }
    viewModel { WriteOffViewModel(get(), get()) }
    factory { SigningFlow(get(), get()) }
    viewModel { AcceptanceViewModel(get(), get()) }
    viewModel { FaultReportViewModel(get(), get()) }
    viewModel { MyPropertyViewModel(get(), get()) }
    viewModel { ApprovalsViewModel(get()) }
    single { Today.System }
    viewModel { GateViewModel(get(), get(), get(), get()) }
    single { PushInbox() }
    single(createdAtStart = false) { PushTokenSync(get(), get(), get(), get(AppScope)).also { it.start() } }
    viewModel { ShellViewModel(get()) }
    viewModel { CountingViewModel(get(), get(), get(), get(), get()) }
    viewModel { ConflictsViewModel(get()) }
    // K4.3: platforms may override with a real network watcher (Android does; iOS can from Swift).
    single<Connectivity> { AssumeOnline }
    single { SyncScheduler(get(), get(), get(), get(), get(AppScope)).also { it.start() } }
    viewModel { RootViewModel(get()) }
    viewModel { LoginViewModel(get()) }
    viewModel { PublicQrViewModel(get(), get()) }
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

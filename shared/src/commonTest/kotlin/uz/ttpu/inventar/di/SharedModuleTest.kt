package uz.ttpu.inventar.di

import kotlinx.coroutines.flow.emptyFlow
import org.koin.core.context.stopKoin
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSession
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.platform.Scanner
import org.koin.dsl.module
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.presentation.home.HomeViewModel
import uz.ttpu.inventar.presentation.login.LoginViewModel
import uz.ttpu.inventar.data.remote.ApiConfig
import uz.ttpu.inventar.platform.Platform
import uz.ttpu.inventar.platform.SecureStore
import uz.ttpu.inventar.testing.FakePlatform
import uz.ttpu.inventar.testing.FakeSecureStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Guards the DI graph: if a dependency is missing, this fails in CI instead of crashing the app at startup. */
class SharedModuleTest {

    @AfterTest
    fun tearDown() = stopKoin()

    @Test
    fun graphResolvesWithWhatThePlatformProvides() {
        // Exactly what each app's platform module must supply.
        val platformModule = module {
            single<Platform> { FakePlatform }
            single<SecureStore> { FakeSecureStore() }
            single { ApiConfig(baseUrl = "https://test.local/", appVersion = "test") }
            single { ScanConfig(setOf("inventar.ttpu.uz")) }
            single<Scanner> { object : Scanner { override val scans = emptyFlow<RawScan>() } }
            single<app.cash.sqldelight.db.SqlDriver> { uz.ttpu.inventar.testing.testSqlDriver() }
            single<ScanFeedback> { object : ScanFeedback { override fun success() {}; override fun warning() {}; override fun error() {} } }
        }
        val koin = initKoin(extraModules = listOf(platformModule)) { allowOverride(true) }.koin

        assertEquals("Raqamli inventar", koin.get<HomeViewModel>().state.value.appName)
        assertNotNull(koin.get<SessionRepository>())
        assertNotNull(koin.get<LoginViewModel>())
        assertNotNull(koin.get<ScanSession>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.item.ItemCardViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.domain.label.LabelVerifier>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.labeling.InitialLabelingViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.fault.FaultReportViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.property.MyPropertyViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.approval.ApprovalsViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.gate.GateViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.shell.ShellViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.domain.push.PushTokenSync>())
        assertNotNull(koin.get<uz.ttpu.inventar.domain.counting.CountingRepository>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.counting.CountingViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.counting.ConflictsViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.label.ReprintViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.writeoff.WriteOffViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.profile.ProfileViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.publicqr.PublicQrViewModel>())
        assertNotNull(koin.get<uz.ttpu.inventar.presentation.issue.IssueViewModel> { org.koin.core.parameter.parametersOf(uz.ttpu.inventar.domain.movement.MovementKind.TRANSFER) })
    }
}

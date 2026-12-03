package uz.ttpu.inventar

import androidx.lifecycle.viewModelScope
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.local.OutboxRepositoryImpl
import uz.ttpu.inventar.data.local.db.InventarDatabase
import uz.ttpu.inventar.data.remote.CountingApi
import uz.ttpu.inventar.data.repository.CountingRepositoryImpl
import uz.ttpu.inventar.data.repository.CountingRepositoryTest
import uz.ttpu.inventar.data.repository.SyncRepositoryImpl
import uz.ttpu.inventar.domain.auth.LoginStep
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.RawScan
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.domain.sync.SyncScheduler
import uz.ttpu.inventar.platform.AssumeOnline
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.presentation.counting.CountingStep
import uz.ttpu.inventar.presentation.counting.CountingViewModel
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import java.util.Properties
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * K6.3: "scan feedback under 300 ms" with a full 5 500-item session on disk.
 * Measures trigger pull → beep/vibration call (lookup + classify + DB write + outbox write).
 * JVM numbers are a floor; the field test (K6.2) repeats this on a cheap Android 10 phone.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScanLatencyTest {
    private val http = MockHttp { path, _ ->
        if (path.endsWith("/package")) json(CountingRepositoryTest.samplePackage(rooms = 50, itemsPerRoom = 110))
        else json("""[{"id":"S1","name":"Yillik","startsOn":"2026-11-01","endsOn":"2026-11-30"}]""")
    }
    private val file = java.io.File.createTempFile("latency", ".db").also { it.delete(); it.deleteOnExit() }
    private val local = LocalDatabase(JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}", Properties(), InventarDatabase.Schema))
    private val outbox = OutboxRepositoryImpl(local)
    private val feedbackAt = mutableListOf<Long>()
    private val feedback = object : ScanFeedback {
        override fun success() { feedbackAt += System.nanoTime() }
        override fun warning() { feedbackAt += System.nanoTime() }
        override fun error() { feedbackAt += System.nanoTime() }
    }
    private val loggedOut = object : SessionRepository {
        override val state = MutableStateFlow<SessionState>(SessionState.LoggedOut())
        override suspend fun restore() {}
        override suspend fun login(username: String, password: String, totpCode: String?) = Result.success<LoginStep>(LoginStep.Done)
        override suspend fun verifyTwoFactor(challengeId: String, code: String) = Result.success<LoginStep>(LoginStep.Done)
        override suspend fun logout() {}
        override suspend fun checkInactivity() {}
        override fun onUserActivity() {}
    }
    private val scope = CoroutineScope(Dispatchers.Default)
    private lateinit var vm: CountingViewModel

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        // Join, not just cancel: children finishing on Default must not resume on Main after resetMain.
        runBlocking {
            vm.viewModelScope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
            scope.coroutineContext[kotlinx.coroutines.Job]!!.cancelAndJoin()
        }
        Dispatchers.resetMain()
    }

    @Test
    fun scanToFeedbackStaysUnder300ms() = runBlocking {
        val sync = SyncScheduler(SyncRepositoryImpl(CountingApi(http.client), local), outbox, AssumeOnline, loggedOut, scope)
        vm = CountingViewModel(CountingRepositoryImpl(CountingApi(http.client), local, outbox), outbox, QrParser(setOf("inventar.ttpu.uz")), feedback, sync)
        withTimeout(10_000) { vm.state.first { !it.loading && it.sessions.isNotEmpty() } }
        vm.openSession(vm.state.value.sessions.single())
        withTimeout(10_000) { vm.state.first { it.step == CountingStep.ROOMS && it.rooms.size == 50 } }
        vm.openRoom("R25")
        withTimeout(10_000) { vm.state.first { it.sheet?.room?.id == "R25" } }

        val latencies = (0 until 40).map { i ->
            val start = System.nanoTime()
            val before = feedbackAt.size
            // Mix: items of this room (green) and of other rooms (yellow).
            val id = if (i % 4 == 0) "R7-I$i" else "R25-I$i"
            vm.onHardwareScan(RawScan("https://inventar.ttpu.uz/a/$id", ScanSource.HID))
            withTimeout(5_000) { while (feedbackAt.size == before) kotlinx.coroutines.delay(1) }
            (feedbackAt.last() - start) / 1_000_000.0
        }.sorted()
        val p50 = latencies[latencies.size / 2]
        val p95 = latencies[(latencies.size * 95) / 100]
        println("K6.3 scan→feedback over 5 500 items: p50 = %.1f ms, p95 = %.1f ms, max = %.1f ms".format(p50, p95, latencies.last()))
        assertTrue(p95 < 300, "p95 $p95 ms must stay under 300 ms")
    }
}

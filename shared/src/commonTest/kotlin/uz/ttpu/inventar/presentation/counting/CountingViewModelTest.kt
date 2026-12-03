package uz.ttpu.inventar.presentation.counting

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.local.OutboxRepositoryImpl
import uz.ttpu.inventar.data.remote.CountingApi
import uz.ttpu.inventar.data.repository.CountingRepositoryImpl
import uz.ttpu.inventar.data.repository.CountingRepositoryTest
import uz.ttpu.inventar.domain.counting.CountMark
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import uz.ttpu.inventar.testing.MockHttp.Companion.notFound
import uz.ttpu.inventar.testing.testSqlDriver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CountingViewModelTest {
    private var offline = false
    private val http = MockHttp { path, _ ->
        if (offline) throw kotlinx.io.IOException("offline")
        when (path) {
            "counting/sessions" -> json("""[{"id":"S1","name":"Yillik 2026","startsOn":"2026-11-01","endsOn":"2026-11-30"}]""")
            "counting/sessions/S1/package" -> json(CountingRepositoryTest.samplePackage(itemsPerRoom = 3))
            else -> notFound()
        }
    }
    private val sounds = mutableListOf<String>()
    private val feedback = object : ScanFeedback {
        override fun success() { sounds += "ok" }
        override fun warning() { sounds += "warn" }
        override fun error() { sounds += "err" }
    }
    private val local = LocalDatabase(testSqlDriver())
    private val outbox = OutboxRepositoryImpl(local)
    private val vmLazy = lazy {
        val sync = uz.ttpu.inventar.domain.sync.SyncScheduler(
            uz.ttpu.inventar.data.repository.SyncRepositoryImpl(CountingApi(http.client), local),
            outbox, uz.ttpu.inventar.platform.AssumeOnline,
            FakeLoggedOut, kotlinx.coroutines.CoroutineScope(Dispatchers.Default),
        ) // not started: uploads are tested in SyncTest
        CountingViewModel(CountingRepositoryImpl(CountingApi(http.client), local, outbox), outbox, QrParser(setOf("inventar.ttpu.uz")), feedback, sync)
    }
    private val vm by vmLazy

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        // Stop the database collectors before Main goes away, so nothing leaks into the next test.
        // cancelAndJoin: children finishing on Dispatchers.Default must not resume on Main after resetMain.
        if (vmLazy.isInitialized()) runTest { vm.viewModelScope.coroutineContext[Job]!!.cancelAndJoin() }
        Dispatchers.resetMain()
    }

    // Database flows emit on Dispatchers.Default; wait in real time for the state rather than assuming timing.
    private suspend fun await(predicate: (CountingUiState) -> Boolean) =
        kotlinx.coroutines.withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { vm.state.first(predicate) } }

    @Test
    fun fullOfflineRoomCount() = runTest {
        val sessions = await { !it.loading }.sessions
        vm.openSession(sessions.single())
        await { it.step == CountingStep.ROOMS && it.rooms.size == 2 }

        offline = true // from here on, no network at all (FT-9.5 basement rooms)
        vm.onHardwareScan(uz.ttpu.inventar.domain.scan.RawScan("https://inventar.ttpu.uz/r/R1", uz.ttpu.inventar.domain.scan.ScanSource.HID))
        await { it.step == CountingStep.ROOM && it.sheet?.room?.id == "R1" }

        vm.onCameraCode("https://inventar.ttpu.uz/a/R1-I0")
        await { (it.lastScan as? CountScanResult.Marked)?.mark == CountMark.EXPECTED }
        vm.onCameraCode("https://inventar.ttpu.uz/a/R2-I1")
        await { (it.lastScan as? CountScanResult.Marked)?.mark == CountMark.OTHER_ROOM }
        vm.onCameraCode("https://inventar.ttpu.uz/a/ZZZ")
        await { (it.lastScan as? CountScanResult.Marked)?.mark == CountMark.UNKNOWN }
        vm.onCameraCode("https://evil.example/a/R1-I1")
        await { it.lastScan == CountScanResult.Foreign }

        // FT-9.6: damaged label → found by inventory number.
        vm.onNumberQuery("TTPU-R1-I2")
        val match = await { it.numberMatches.isNotEmpty() }.numberMatches.single()
        vm.chooseByNumber(match)
        // Wait for the scan result itself: the database flow can update the sheet before the beep is played.
        val s = await { (it.lastScan as? CountScanResult.Marked)?.title == match.name && it.sheet?.room?.found == 2 && it.sheet.extras.size == 2 }
        assertEquals(1, s.missingInRoom)
        assertEquals(listOf("ok" /* room plate */, "ok", "warn", "warn", "err", "ok"), sounds)
        await { it.pendingUploads == 4L }

        // FT-14.4: same item again in the same room → warning, not counted twice.
        vm.onHardwareScan(uz.ttpu.inventar.domain.scan.RawScan("https://inventar.ttpu.uz/a/R1-I0", uz.ttpu.inventar.domain.scan.ScanSource.HID))
        assertIs<CountScanResult.Duplicate>(await { it.lastScan is CountScanResult.Duplicate }.lastScan)

        // FT-9.5: condition, comment and photo.
        val line = s.sheet!!.lines.first { it.item.itemId == "R1-I0" }.entry!!
        vm.edit(line)
        vm.onCondition(TechCondition.NEEDS_REPAIR)
        vm.onComment("Ekrani singan")
        vm.onPhoto(byteArrayOf(9, 9))
        vm.saveEditor()
        val edited = await { st -> st.editor == null && st.sheet?.lines?.first { it.item.itemId == "R1-I0" }?.entry?.condition == TechCondition.NEEDS_REPAIR }
        assertEquals("Ekrani singan", edited.sheet!!.lines.first { it.item.itemId == "R1-I0" }.entry?.comment)

        vm.askFinishRoom()
        vm.finishRoom()
        // The outbox count flow may lag the rooms flow by one emission; wait for both.
        await { it.step == CountingStep.ROOMS && it.rooms.first { r -> r.id == "R1" }.finished && it.pendingUploads >= 5L }
    }

    @Test
    fun itemScanBeforeRoomAsksForTheRoomPlate() = runTest {
        vm.openSession(await { !it.loading }.sessions.single())
        await { it.step == CountingStep.ROOMS }
        vm.onCameraCode("https://inventar.ttpu.uz/a/R1-I0")
        assertEquals(CountScanResult.ScanRoomFirst, vm.state.value.lastScan)
    }

    @Test
    fun downloadedSessionStillListedOffline() = runTest {
        vm.openSession(await { !it.loading }.sessions.single())
        await { it.step == CountingStep.ROOMS }
        offline = true
        vm.back()
        val s = await { it.step == CountingStep.SESSIONS && !it.loading }
        assertEquals(listOf("S1"), s.sessions.map { it.id })
        assertEquals(null, s.error)
    }

    /** K4.4 / FT-13.9: "session opened, rooms assigned" push opens the session, downloading it first. */
    @Test
    fun sessionOpenedNotificationDownloadsAndOpensIt() = runTest {
        await { !it.loading }
        vm.openSessionById("S1")
        val s = await { it.step == CountingStep.ROOMS && it.rooms.size == 2 }
        assertEquals("S1", s.session?.id)
        assertTrue(s.session!!.downloaded)
    }

    @Test
    fun unknownSessionFromNotificationShowsNotFound() = runTest {
        await { !it.loading }
        vm.openSessionById("NOPE")
        assertEquals(uz.ttpu.inventar.core.AppError.NotFound, await { it.error != null }.error)
    }

    private object FakeLoggedOut : uz.ttpu.inventar.domain.auth.SessionRepository {
        override val state = kotlinx.coroutines.flow.MutableStateFlow<uz.ttpu.inventar.domain.auth.SessionState>(uz.ttpu.inventar.domain.auth.SessionState.LoggedOut())
        override suspend fun restore() {}
        override suspend fun login(username: String, password: String, totpCode: String?) = Result.success<uz.ttpu.inventar.domain.auth.LoginStep>(uz.ttpu.inventar.domain.auth.LoginStep.Done)
        override suspend fun verifyTwoFactor(challengeId: String, code: String) = Result.success<uz.ttpu.inventar.domain.auth.LoginStep>(uz.ttpu.inventar.domain.auth.LoginStep.Done)
        override suspend fun logout() {}
        override suspend fun checkInactivity() {}
        override fun onUserActivity() {}
    }
}

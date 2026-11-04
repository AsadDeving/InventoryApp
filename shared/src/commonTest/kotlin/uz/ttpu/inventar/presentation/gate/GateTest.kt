package uz.ttpu.inventar.presentation.gate

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.Today
import uz.ttpu.inventar.data.remote.GateApi
import uz.ttpu.inventar.data.repository.GateRepositoryImpl
import uz.ttpu.inventar.domain.gate.DenyReason
import uz.ttpu.inventar.domain.gate.ExitPermit
import uz.ttpu.inventar.domain.gate.GateCheck
import uz.ttpu.inventar.domain.gate.GateRules
import uz.ttpu.inventar.domain.gate.GateVerdict
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.platform.ScanFeedback
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import uz.ttpu.inventar.testing.MockHttp.Companion.notFound
import uz.ttpu.inventar.testing.MockHttp.Companion.problem
import uz.ttpu.inventar.testing.itemJson
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GateTest {
    private val today = LocalDate(2026, 11, 5)
    private val item = ItemSummary("A1", "Noutbuk", "TTPU-1", status = AccountStatus.IN_USE)

    // --- pure rule ---

    @Test
    fun permitValidThroughItsLastDay() {
        val v = GateRules.verdict(GateCheck(item, ExitPermit("P", "Konferensiya", "2026-11-05")), today)
        assertIs<GateVerdict.Allowed>(v)
    }

    @Test
    fun expiredMissingAndWrittenOffAreRed() {
        assertEquals(DenyReason.EXPIRED, (GateRules.verdict(GateCheck(item, ExitPermit("P", "x", "2026-11-04")), today) as GateVerdict.Denied).reason)
        assertEquals(DenyReason.NO_PERMIT, (GateRules.verdict(GateCheck(item, null), today) as GateVerdict.Denied).reason)
        assertEquals(DenyReason.NO_PERMIT, (GateRules.verdict(GateCheck(item, ExitPermit("P", "x", "garbage")), today) as GateVerdict.Denied).reason, "unparseable date is never green")
        val off = item.copy(status = AccountStatus.WRITTEN_OFF)
        assertEquals(DenyReason.WRITTEN_OFF, (GateRules.verdict(GateCheck(off, ExitPermit("P", "x", "2027-01-01")), today) as GateVerdict.Denied).reason)
        assertEquals(DenyReason.UNKNOWN_ITEM, (GateRules.verdict(null, today) as GateVerdict.Denied).reason)
    }

    // --- ViewModel over the real repository + MockEngine ---

    private val sounds = mutableListOf<String>()
    private val feedback = object : ScanFeedback {
        override fun success() { sounds += "ok" }
        override fun warning() { sounds += "warn" }
        override fun error() { sounds += "err" }
    }
    private val http = MockHttp { path, _ ->
        when (path) {
            "gate/items/A1" -> json("""{"item":${itemJson("A1", "IN_USE")},"permit":{"id":"P1","purpose":"Konferensiya","validUntil":"2026-11-10"}}""")
            "gate/items/A2" -> json("""{"item":${itemJson("A2", "IN_USE")}}""")
            "gate/items/A3" -> problem(HttpStatusCode.ServiceUnavailable, "x")
            else -> notFound()
        }
    }
    private val vm by lazy { GateViewModel(GateRepositoryImpl(GateApi(http.client)), QrParser(setOf("inventar.ttpu.uz")), feedback, Today { today }) }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun scanShowsGreenThenRedWithMatchingSound() = runTest {
        vm.onScan("https://inventar.ttpu.uz/a/A1")
        val green = vm.state.first { it.verdict != null }.verdict
        assertIs<GateVerdict.Allowed>(green)
        assertEquals("2026-11-10", green.permit.validUntil)

        vm.onScan("https://inventar.ttpu.uz/a/A2")
        val red = vm.state.first { (it.verdict as? GateVerdict.Denied)?.reason == DenyReason.NO_PERMIT }
        assertEquals("A2", (red.verdict as GateVerdict.Denied).item?.id)

        vm.onScan("https://inventar.ttpu.uz/a/ZZ")
        vm.state.first { (it.verdict as? GateVerdict.Denied)?.reason == DenyReason.UNKNOWN_ITEM }
        assertEquals(listOf("ok", "err", "err"), sounds)
    }

    @Test
    fun foreignQrAndNetworkErrorAreNotVerdicts() = runTest {
        vm.onScan("https://evil.example/a/A1")
        assertTrue(vm.state.value.foreignCode)
        assertTrue(http.requests.isEmpty(), "foreign QR never reaches the server (FT-4.2)")

        vm.onScan("https://inventar.ttpu.uz/a/A3")
        val s = vm.state.first { it.error != null }
        assertIs<AppError.Server>(s.error)
        assertEquals(null, s.verdict, "no colour without an answer")
        vm.dismiss()
        assertEquals(null, vm.state.value.error)
    }
}

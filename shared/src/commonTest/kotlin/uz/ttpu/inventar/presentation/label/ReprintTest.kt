package uz.ttpu.inventar.presentation.label

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.local.OutboxRepositoryImpl
import uz.ttpu.inventar.domain.label.LabelContent
import uz.ttpu.inventar.domain.label.LabelTemplate
import uz.ttpu.inventar.domain.scan.QrParser
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.platform.LabelPrinter
import uz.ttpu.inventar.platform.PrinterInfo
import uz.ttpu.inventar.testing.FakeSecureStore
import uz.ttpu.inventar.testing.testSqlDriver
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReprintTest {
    private val template = LabelTemplate("inventar.ttpu.uz")
    private val item = LabelContent("AV-004311", "TTPU-AV-004311", "Monitor Dell P2422H")

    @Test
    fun zplCarriesOnlyOurLinkAtLevelQ() {
        val zpl = template.zpl(item)
        assertTrue(zpl.startsWith("^XA") && zpl.endsWith("^XZ"))
        assertTrue("^FDQA,https://inventar.ttpu.uz/a/AV-004311^FS" in zpl, "error level Q + the FT-4.2 link only")
        // The printed QR must be accepted by our own scanner: same ID back (FT-9.6: the ID never changes).
        assertEquals(ScanTarget.Item("AV-004311"), QrParser(setOf("inventar.ttpu.uz")).parse(template.qrUrl("AV-004311")))
    }

    @Test
    fun zplControlCharactersInNamesAreNeutralised() {
        val zpl = template.zpl(item.copy(name = "Kabel ^XZ~JA hack"))
        assertEquals(1, Regex("\\^XZ").findAll(zpl).count(), "a name can't end the label early")
        assertFalse("~JA" in zpl)
    }

    // --- ViewModel ---

    private val sent = mutableListOf<Pair<String, String>>()
    private var fail = false
    private val printer = object : LabelPrinter {
        override fun printers() = listOf(PrinterInfo("00:11", "ZQ220"), PrinterInfo("00:22", "Other"))
        override suspend fun print(address: String, data: ByteArray): Result<Unit> =
            if (fail) Result.failure(IllegalStateException("Printer out of range")) else Result.success(Unit).also { sent += address to data.decodeToString() }
    }
    private val outbox = OutboxRepositoryImpl(LocalDatabase(testSqlDriver()))
    private val store = FakeSecureStore()
    private val vmLazy = lazy { ReprintViewModel(printer, template, outbox, store) }
    private val vm by vmLazy

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        // cancelAndJoin: children finishing on Dispatchers.Default must not resume on Main after resetMain.
        if (vmLazy.isInitialized()) runTest { vm.viewModelScope.coroutineContext[Job]!!.cancelAndJoin() }
        Dispatchers.resetMain()
    }

    @Test
    fun printsQueuesReasonAndRemembersPrinter() = runTest {
        vm.start(item)
        assertEquals(null, vm.state.value.selected, "two printers, none remembered: the user picks")
        vm.select(vm.state.value.printers.first())
        vm.onReason("yo'q")
        assertFalse(vm.state.value.canPrint, "reason too short")
        vm.onReason("Yorliq yirtilgan")
        vm.print()
        withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { vm.state.first { it.done } } }
        assertEquals("00:11", sent.single().first)
        assertEquals(1L, outbox.pendingCount().first(), "reason queued for the backend (works offline)")

        vm.start(item)
        assertEquals("00:11", vm.state.value.selected?.address, "last printer remembered")
    }

    @Test
    fun printerFailureIsShownAndNothingQueued() = runTest {
        fail = true
        vm.start(item)
        vm.select(vm.state.value.printers.first())
        vm.onReason("Yorliq yirtilgan")
        vm.print()
        val s = withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { vm.state.first { it.failure != null } } }
        assertEquals("Printer out of range", s.failure)
        assertEquals(0L, outbox.pendingCount().first())
    }
}

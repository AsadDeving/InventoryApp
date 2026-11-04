package uz.ttpu.inventar.presentation.writeoff

import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import uz.ttpu.inventar.data.remote.ItemApi
import uz.ttpu.inventar.data.remote.PropertyApi
import uz.ttpu.inventar.data.repository.ApprovalRepositoryImpl
import uz.ttpu.inventar.data.repository.ItemRepositoryImpl
import uz.ttpu.inventar.data.repository.WriteOffRepositoryImpl
import uz.ttpu.inventar.domain.approval.ApprovalType
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.writeoff.WriteOffReason
import uz.ttpu.inventar.domain.writeoff.WriteOffRules
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import uz.ttpu.inventar.testing.MockHttp.Companion.notFound
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WriteOffTest {
    @Test
    fun rules() {
        assertTrue(WriteOffRules.canApply(AccountStatus.IN_USE))
        assertTrue(WriteOffRules.canApply(AccountStatus.SEARCHING), "a lost item is written off from Qidiruvda")
        assertFalse(WriteOffRules.canApply(AccountStatus.WRITE_OFF_RECOMMENDED), "already on the path")
        assertFalse(WriteOffRules.canApply(AccountStatus.WRITTEN_OFF), "final (FT-11.6)")
        assertFalse(WriteOffRules.isValid(WriteOffReason.UNUSABLE, "Korpusi singan, tiklab bo'lmaydi", 0), "photo needed")
        assertTrue(WriteOffRules.isValid(WriteOffReason.STOLEN, "Xonadan o'g'irlangan, dalolatnoma bor", 0), "no photo of a stolen item")
        assertFalse(WriteOffRules.isValid(WriteOffReason.UNUSABLE, "qisqa", 1))
    }

    private var status = "IN_USE"
    private val uploads = mutableListOf<OutgoingContent>()
    private val http = MockHttp { path, request ->
        when (path) {
            "items/A1" -> json("""{"id":"A1","name":"Printer","inventoryNumber":"TTPU-1","category":"x","status":"$status","condition":"UNUSABLE"}""")
            "write-offs" -> { uploads += request.body; json("""{"applicationId":"WO-5"}""") }
            "approvals" -> json("""[{"id":"P9","type":"REPAIR_RETURN","title":"Proyektor ta'mirdan qaytdi","requestedBy":"Servis","requestedAt":"2026-11-05T09:00:00+05:00"}]""")
            else -> notFound()
        }
    }
    private val vm by lazy { WriteOffViewModel(ItemRepositoryImpl(ItemApi(http.client)), WriteOffRepositoryImpl(http.client)) }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun await(p: (WriteOffUiState) -> Boolean) =
        withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { vm.state.first(p) } }

    @Test
    fun applicationWithPhotosIsSentAsMultipart() = runTest {
        vm.start("A1")
        await { it.item != null }
        vm.onReason(WriteOffReason.UNUSABLE)
        vm.onDescription("Platasi kuygan, ta'mirga yaroqsiz")
        assertFalse(vm.state.value.canSend, "photo required for UNUSABLE")
        vm.addPhoto(byteArrayOf(1)); vm.addPhoto(byteArrayOf(2)); vm.addPhoto(byteArrayOf(3)); vm.addPhoto(byteArrayOf(4))
        assertEquals(3, vm.state.value.photoCount, "max 3 photos")
        vm.send()
        assertEquals("WO-5", await { it.step == WriteOffStep.DONE }.applicationId)
        assertTrue(uploads.single().contentType.toString().startsWith("multipart/form-data"))
    }

    @Test
    fun itemAlreadyWrittenOffCannotApply() = runTest {
        status = "WRITTEN_OFF"
        vm.start("A1")
        val s = await { it.item != null }
        assertTrue(s.notAllowed)
    }

    @Test
    fun repairReturnArrivesInTheApprovalInbox() = runTest {
        // FT-7.7: confirmation of a returned item is a one-tap approval (K3.4 inbox).
        val list = ApprovalRepositoryImpl(PropertyApi(http.client)).pending().getOrThrow()
        assertEquals(ApprovalType.REPAIR_RETURN, list.single().type)
    }
}

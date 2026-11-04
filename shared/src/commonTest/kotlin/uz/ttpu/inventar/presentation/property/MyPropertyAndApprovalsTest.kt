package uz.ttpu.inventar.presentation.property

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.data.remote.MovementApi
import uz.ttpu.inventar.data.remote.PropertyApi
import uz.ttpu.inventar.data.repository.ApprovalRepositoryImpl
import uz.ttpu.inventar.data.repository.MovementRepositoryImpl
import uz.ttpu.inventar.data.repository.PropertyRepositoryImpl
import uz.ttpu.inventar.domain.approval.ApprovalType
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.presentation.approval.ApprovalsViewModel
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import uz.ttpu.inventar.testing.MockHttp.Companion.noContent
import uz.ttpu.inventar.testing.MockHttp.Companion.notFound
import uz.ttpu.inventar.testing.MockHttp.Companion.problem
import uz.ttpu.inventar.testing.itemJson
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MyPropertyAndApprovalsTest {
    private var pendingFails = false
    private var approveFails = true

    private val http = MockHttp { path, _ ->
        when (path) {
            "me/items" -> json(
                "[" + listOf(
                    itemJson("A1", "IN_USE", "Monitor Dell", "105-xona"),
                    itemJson("A2", "IN_USE", "Proyektor Epson", "Aula"),
                    itemJson("A3", "IN_REPAIR", "Printer HP", "105-xona"),
                ).joinToString(",") + "]",
            )
            "acceptances/pending" -> if (pendingFails) problem(HttpStatusCode.InternalServerError, "x") else json(
                """[{"issueId":"I1","item":${itemJson("A9", "IN_TRANSIT")},"room":{"id":"R","name":"105"},"fromName":"Ombor","issuedAt":"2026-11-05T10:00:00+05:00"}]""",
            )
            "approvals" -> json(
                """[{"id":"P1","type":"EXIT_PERMIT","title":"Noutbukni olib chiqish","item":${itemJson("A1")},"requestedBy":"Jasur","requestedAt":"2026-11-05T09:00:00+05:00"},
                   {"id":"P2","type":"SOMETHING_NEW","title":"Yangi turdagi so'rov","requestedBy":"Aziz","requestedAt":"2026-11-05T09:00:00+05:00"}]""",
            )
            "approvals/P1/approve" -> if (approveFails) { approveFails = false; problem(HttpStatusCode.ServiceUnavailable, "x") } else noContent()
            "approvals/P2/reject" -> noContent()
            else -> notFound()
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun myPropertyListsItemsCountsStatusesAndPendingAcceptances() = runTest {
        val vm = MyPropertyViewModel(PropertyRepositoryImpl(PropertyApi(http.client)), MovementRepositoryImpl(MovementApi(http.client)))
        val s = vm.state.first { !it.loading }
        assertEquals(3, s.visible.size)
        assertEquals(1, s.pendingAcceptances, "FT-14.1: pending confirmations are shown")
        assertEquals(listOf(AccountStatus.IN_USE to 2, AccountStatus.IN_REPAIR to 1), s.counts.map { it.status to it.count })

        vm.onFilter(AccountStatus.IN_REPAIR)
        assertEquals(listOf("A3"), vm.state.value.visible.map { it.id })
        vm.onFilter(AccountStatus.IN_REPAIR) // second tap clears
        assertNull(vm.state.value.filter)

        vm.onQuery("105")
        assertEquals(listOf("A1", "A3"), vm.state.value.visible.map { it.id }, "search matches the room too")
        vm.onQuery("ttpu-a2")
        assertEquals(listOf("A2"), vm.state.value.visible.map { it.id }, "inventory number, case-insensitive")
    }

    @Test
    fun failedPendingCountDoesNotHideTheList() = runTest {
        pendingFails = true
        val vm = MyPropertyViewModel(PropertyRepositoryImpl(PropertyApi(http.client)), MovementRepositoryImpl(MovementApi(http.client)))
        val s = vm.state.first { !it.loading }
        assertEquals(3, s.all.size)
        assertNull(s.error)
        assertEquals(0, s.pendingAcceptances)
    }

    @Test
    fun approveIsOneTapAndRetryReusesClientId() = runTest {
        val vm = ApprovalsViewModel(ApprovalRepositoryImpl(PropertyApi(http.client)))
        val s = vm.state.first { !it.loading }
        assertEquals(listOf(ApprovalType.EXIT_PERMIT, ApprovalType.OTHER), s.items.map { it.type }, "unknown type is kept as OTHER")

        val p1 = s.items.first()
        vm.approve(p1)
        vm.state.first { it.busyId == null && it.error != null }
        assertTrue(vm.state.value.error is AppError.Server, "first try fails")
        assertEquals(2, vm.state.value.items.size, "item stays after a failure")
        vm.approve(p1)
        vm.state.first { it.lastDone != null }
        assertEquals(1, vm.state.value.items.size)
        assertEquals(p1 to true, vm.state.value.lastDone)

        val sent = http.requests.indices.filter { http.paths[it].endsWith("P1/approve") }.map { http.body(it) }
        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1], "same client UUID on retry (idempotent)")
    }

    @Test
    fun rejectNeedsAReason() = runTest {
        val vm = ApprovalsViewModel(ApprovalRepositoryImpl(PropertyApi(http.client)))
        val p2 = vm.state.first { !it.loading }.items.last()
        vm.startReject(p2)
        vm.onReason("yo'q")
        assertFalse(vm.state.value.canReject)
        vm.onReason("Hujjat yetarli emas")
        vm.reject()
        vm.state.first { it.lastDone != null }
        assertTrue(vm.state.value.items.none { it.id == "P2" })
        assertTrue(http.body(http.requests.lastIndex).contains("Hujjat yetarli emas"))
    }
}

package uz.ttpu.inventar.domain.signing

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.data.remote.MovementApi
import uz.ttpu.inventar.data.repository.MovementRepositoryImpl
import uz.ttpu.inventar.data.repository.SigningRepositoryImpl
import uz.ttpu.inventar.platform.Signer
import uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import uz.ttpu.inventar.testing.MockHttp.Companion.notFound
import uz.ttpu.inventar.testing.MockHttp.Companion.problem
import uz.ttpu.inventar.testing.itemJson
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** K5.1: start → open E-IMZO → poll until a final status; acceptance via ERI (FT-5.3). */
@OptIn(ExperimentalCoroutinesApi::class)
class SigningFlowTest {
    private var finalStatus = "SIGNED"
    private var polls = 0
    private val opened = mutableListOf<String>()
    private var installed = true
    private val signer = object : Signer {
        override fun isAvailable() = installed
        override fun open(deepLink: String): Boolean { opened += deepLink; return true }
    }
    private val http = MockHttp { path, _ ->
        when {
            path == "signing/challenges" -> json("""{"challengeId":"C1","deepLink":"eimzo://sign?qc=abc","expiresInSeconds":5}""")
            path == "signing/challenges/C1" -> {
                polls++
                when {
                    polls == 2 -> problem(HttpStatusCode.ServiceUnavailable, "x") // a network hiccup while the user is in E-IMZO
                    polls < 3 -> json("""{"status":"PENDING"}""")
                    else -> json("""{"status":"$finalStatus"}""")
                }
            }
            path == "acceptances/pending" -> json(
                """[{"issueId":"I1","item":${itemJson("A9", "IN_TRANSIT")},"room":{"id":"R","name":"105"},"fromName":"Ombor","issuedAt":"2026-11-05T10:00:00+05:00"}]""",
            )
            else -> notFound()
        }
    }
    private val flow = SigningFlow(SigningRepositoryImpl(http.client), signer, pollEvery = 10.milliseconds)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun signedAfterPollingThroughAHiccup() = runTest {
        val outcome = withContext(Dispatchers.Default) { flow.sign(SignPurpose.ACCEPTANCE, "I1", "uuid-1") }
        assertEquals(SignOutcome.Signed, outcome)
        assertEquals(listOf("eimzo://sign?qc=abc"), opened)
        assertTrue(http.body(0).contains("\"purpose\":\"ACCEPTANCE\""))
        assertEquals(3, polls)
    }

    @Test
    fun cancelledInEimzoIsRejected() = runTest {
        finalStatus = "REJECTED"
        assertEquals(SignOutcome.Rejected, withContext(Dispatchers.Default) { flow.sign(SignPurpose.ACCEPTANCE, "I1", "u") })
    }

    @Test
    fun missingAppNeverCallsTheServer() = runTest {
        installed = false
        assertEquals(SignOutcome.AppMissing, flow.sign(SignPurpose.ACCEPTANCE, "I1", "u"))
        assertTrue(http.requests.isEmpty())
    }

    @Test
    fun acceptanceSignedWithEimzoLeavesTheList() = runTest {
        val vm = AcceptanceViewModel(MovementRepositoryImpl(MovementApi(http.client)), flow)
        val wait: suspend ((uz.ttpu.inventar.presentation.acceptance.AcceptanceUiState) -> Boolean) -> Unit = { p ->
            withContext(Dispatchers.Default.limitedParallelism(1)) { withTimeout(5_000) { vm.state.first(p) } }
        }
        wait { !it.loading && it.pending.isNotEmpty() }
        assertTrue(vm.state.value.eimzoAvailable)
        vm.select(vm.state.value.pending.single())
        vm.confirmWithEimzo()
        wait { it.lastDone != null }
        assertTrue(vm.state.value.pending.isEmpty())
        assertFalse(vm.state.value.busy)
        assertEquals(null, vm.state.value.error as AppError?)
    }
}

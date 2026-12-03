package uz.ttpu.inventar.domain.push

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import uz.ttpu.inventar.data.repository.PushRepositoryImpl
import uz.ttpu.inventar.domain.auth.LoginStep
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.presentation.shell.MainTab
import uz.ttpu.inventar.presentation.shell.ShellViewModel
import uz.ttpu.inventar.testing.FakeSecureStore
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.noContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PushRouterTest {
    @Test
    fun eventsRouteToTheRightScreen() {
        assertEquals(PushDestination.Tasks, PushRouter.parse(mapOf("type" to "ACCEPTANCE_PENDING"))?.destination, "FT-13.2")
        assertEquals(PushDestination.Item("A1"), PushRouter.parse(mapOf("type" to "ITEM_SEARCHING", "itemId" to "A1"))?.destination, "FT-13.8")
        assertEquals(PushDestination.CountingSession("S9"), PushRouter.parse(mapOf("type" to "SESSION_OPENED", "sessionId" to "S9"))?.destination, "FT-13.9")
        assertEquals(PushDestination.MyProperty, PushRouter.parse(mapOf("type" to "EMPLOYEE_LEAVING"))?.destination, "FT-13.11")
        // K4.4: a session push without an ID still lands somewhere useful.
        assertEquals(PushDestination.Tasks, PushRouter.parse(mapOf("type" to "SESSION_OPENED"))?.destination)
    }

    @Test
    fun unknownOrIncompletePayloadsFallBackSafely() {
        assertNull(PushRouter.parse(mapOf("title" to "x")), "no type → not ours")
        assertEquals(PushDestination.Tasks, PushRouter.parse(mapOf("type" to "FROM_NEWER_BACKEND"))?.destination)
        assertEquals(PushDestination.MyProperty, PushRouter.parse(mapOf("type" to "RETURN_OVERDUE"))?.destination, "no itemId")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun shellPicksTabByRoleAndConsumesOnce() {
        kotlinx.coroutines.Dispatchers.setMain(UnconfinedTestDispatcher())
        try { shellCase() } finally { kotlinx.coroutines.Dispatchers.resetMain() }
    }

    private fun shellCase() {
        val inbox = PushInbox()
        val vm = ShellViewModel(inbox)
        inbox.open(mapOf("type" to "EMPLOYEE_LEAVING"))
        assertEquals(PushDestination.MyProperty, vm.state.value.destination)
        // Commission member has Counting instead of My property (D11).
        assertEquals(MainTab.HOME, vm.tabFor(PushDestination.MyProperty, listOf(MainTab.HOME, MainTab.SCAN, MainTab.COUNTING)))
        // K4.4: FT-13.9 opens the Counting tab for members; others go to Tasks.
        assertEquals(MainTab.COUNTING, vm.tabFor(PushDestination.CountingSession("S1"), listOf(MainTab.HOME, MainTab.SCAN, MainTab.COUNTING)))
        assertEquals(MainTab.TASKS, vm.tabFor(PushDestination.CountingSession("S1"), listOf(MainTab.HOME, MainTab.SCAN, MainTab.MY_PROPERTY, MainTab.TASKS)))
        vm.consumed()
        assertNull(vm.state.value.destination)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PushTokenSyncTest {
    private class FakeSession : SessionRepository {
        override val state = MutableStateFlow<SessionState>(SessionState.LoggedOut())
        override suspend fun restore() {}
        override suspend fun login(username: String, password: String, totpCode: String?) = Result.success<LoginStep>(LoginStep.Done)
        override suspend fun verifyTwoFactor(challengeId: String, code: String) = Result.success<LoginStep>(LoginStep.Done)
        override suspend fun logout() {}
        override suspend fun checkInactivity() {}
        override fun onUserActivity() {}
    }

    @Test
    fun tokenBeforeLoginIsSentOnceAfterLogin() = runTest(UnconfinedTestDispatcher()) {
        val http = MockHttp { _, _ -> noContent() }
        val store = FakeSecureStore().apply { put("device.id", "dev-1") }
        val session = FakeSession()
        val sync = PushTokenSync(PushRepositoryImpl(http.client, store), session, store, backgroundScope)
        sync.start()

        sync.onNewToken("tok-1")
        assertEquals(0, http.requests.size, "not logged in yet")

        session.state.value = SessionState.LoggedIn(User("u", "U", null, null, emptySet(), 30))
        waitFor { http.requests.size == 1 }
        assertEquals("PUT devices/dev-1/push-token", http.paths.single())
        waitFor { store.get(PushTokenSync.KEY_SENT) == "tok-1" }

        sync.onNewToken("tok-1") // same token again: nothing to do
        session.state.value = SessionState.LoggedOut()
        session.state.value = SessionState.LoggedIn(User("u", "U", null, null, emptySet(), 30))
        assertEquals(1, http.requests.size)

        sync.onNewToken("tok-2") // FCM rotated the token
        waitFor { http.requests.size == 2 }
    }

    /** The MockEngine answers on another thread; poll briefly instead of sleeping. */
    private suspend fun waitFor(condition: () -> Boolean) {
        repeat(200) {
            if (condition()) return
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { kotlinx.coroutines.delay(5) }
        }
        error("condition not met")
    }

}

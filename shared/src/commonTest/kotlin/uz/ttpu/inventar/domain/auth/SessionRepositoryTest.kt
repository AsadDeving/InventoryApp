package uz.ttpu.inventar.domain.auth

import io.ktor.http.content.TextContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.asAppError
import uz.ttpu.inventar.testing.FakeBackend
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SessionRepositoryTest {

    private fun TestScope.backend() = FakeBackend(backgroundScope)

    @Test
    fun startsLoggedOutWithoutSavedTokens() = runTest {
        val b = backend()
        b.session.restore()
        assertEquals(SessionState.LoggedOut(), b.session.state.value)
    }

    @Test
    fun loginSavesTokensRegistersDeviceAndLoadsUser() = runTest {
        val b = backend()

        assertEquals(LoginStep.Done, b.session.login("  jkarimov ", "secret").getOrThrow())

        val state = assertIs<SessionState.LoggedIn>(b.session.state.value)
        assertEquals("Jasur Karimov", state.user.fullName)
        assertEquals(setOf(Role.RESPONSIBLE_PERSON), state.user.roles, "unknown roles are ignored")
        assertEquals("a1", b.tokenStore.read()?.accessToken)
        assertEquals(listOf("auth/login", "devices", "me"), b.calls)
        val loginBody = (b.requests.first().body as TextContent).text
        assertTrue(loginBody.contains("\"username\":\"jkarimov\""), "username is trimmed")
        val deviceBody = (b.requests[1].body as TextContent).text
        assertTrue(deviceBody.contains("\"platform\":\"ANDROID\"") && deviceBody.contains("\"appVersion\":\"0.1.0\""))
    }

    @Test
    fun deviceIsRegisteredOnlyOncePerInstall() = runTest {
        val b = backend()
        b.session.login("u", "p")
        b.session.logout()
        b.calls.clear()

        b.session.login("u", "p")

        assertEquals(listOf("auth/login", "me"), b.calls)
    }

    @Test
    fun twoFactorRoleNeedsCodeBeforeLogin() = runTest {
        val b = backend().apply { twoFactorRequired = true }

        val step = b.session.login("admin", "p").getOrThrow()
        assertEquals(LoginStep.NeedsTwoFactor("ch-1"), step)
        assertIs<SessionState.Checking>(b.session.state.value, "not logged in before the code")
        assertNull(b.tokenStore.read())

        assertEquals(LoginStep.Done, b.session.verifyTwoFactor("ch-1", "123456").getOrThrow())
        assertIs<SessionState.LoggedIn>(b.session.state.value)
    }

    @Test
    fun wrongPasswordIsReportedAndNothingStored() = runTest {
        val b = backend().apply { loginFails = "INVALID_CREDENTIALS" }

        val error = b.session.login("u", "bad").exceptionOrNull()!!.asAppError()

        assertEquals(AppError.InvalidCredentials, error)
        assertNull(b.tokenStore.read())
    }

    @Test
    fun restoreWorksOfflineFromCachedProfile() = runTest {
        val b = backend()
        b.session.login("u", "p")
        b.offline = true

        b.session.restore()

        assertEquals("Jasur Karimov", assertIs<SessionState.LoggedIn>(b.session.state.value).user.fullName)
    }

    @Test
    fun logoutWipesTokensAndProfileButKeepsDeviceId() = runTest {
        val b = backend()
        b.session.login("u", "p")
        val deviceId = b.secureStore.get("device.id")

        b.secureStore.put("draft.initialLabeling.v1", "{}")
        b.session.logout()

        assertEquals(SessionState.LoggedOut(), b.session.state.value)
        assertNull(b.secureStore.get("draft.initialLabeling.v1"), "next user must not see this user's unsent room")
        assertNull(b.tokenStore.read())
        assertNull(b.secureStore.get("session.user"))
        assertEquals(deviceId, b.secureStore.get("device.id"))
    }

    @Test
    fun revokedDeviceWipesEverything() = runTest {
        val b = backend()
        b.session.login("u", "p")
        b.meFails = "DEVICE_REVOKED"

        b.session.restore()

        assertEquals(SessionState.LoggedOut(AppError.DeviceRevoked), b.session.state.value)
        assertTrue(b.secureStore.values.isEmpty(), "NFT-3.8: nothing left on a revoked phone")
        assertEquals(1, b.wipes, "K6.1: offline database (counts, outbox) wiped too")
    }

    @Test
    fun anotherUserOnTheSamePhoneDoesNotSeeThePreviousData() = runTest {
        val b = backend()
        b.session.login("u", "p")
        b.session.logout()
        b.session.login("u", "p") // same person again: keep their unsent counts
        assertEquals(0, b.wipes)
        b.session.logout()
        b.userId = "u-99"
        b.session.login("other", "p")
        assertEquals(1, b.wipes, "K6.1: a different user starts with an empty offline database")
    }

    @Test
    fun inactivityTimeoutFromServerLogsOut() = runTest {
        val b = backend()
        b.session.login("u", "p") // server says 15 minutes

        b.clock += 14.minutes
        b.session.checkInactivity()
        assertIs<SessionState.LoggedIn>(b.session.state.value)

        b.clock += 1.minutes
        b.session.checkInactivity()
        assertEquals(SessionState.LoggedOut(AppError.SessionExpired), b.session.state.value)
    }

    @Test
    fun refreshFailureFromNetworkLayerEndsSession() = runTest(UnconfinedTestDispatcher()) {
        val b = backend()
        b.session.login("u", "p")

        b.events.notifyExpired()
        // The collector runs in the app scope; wait (real time) until it has reacted.
        withContext(Dispatchers.Default) { withTimeout(5_000) { b.session.state.first { it is SessionState.LoggedOut } } }

        assertEquals(SessionState.LoggedOut(AppError.SessionExpired), b.session.state.value)
        assertNull(b.tokenStore.read())
    }
}

package uz.ttpu.inventar.presentation.login

import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.data.remote.AppJson
import uz.ttpu.inventar.data.remote.AuthTokens
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.testing.FakeBackend
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun submitIsDisabledUntilBothFieldsAreFilled() = runTest {
        val vm = LoginViewModel(FakeBackend(backgroundScope).session)
        assertFalse(vm.state.value.canSubmit)
        vm.onUsernameChanged("jkarimov")
        assertFalse(vm.state.value.canSubmit)
        vm.onPasswordChanged("secret")
        assertTrue(vm.state.value.canSubmit)
    }

    @Test
    fun successfulLoginFlipsSessionToLoggedIn() = runTest {
        val backend = FakeBackend(backgroundScope)
        val vm = LoginViewModel(backend.session)
        vm.onUsernameChanged("jkarimov")
        vm.onPasswordChanged("secret")

        vm.submit()
        vm.state.first { !it.isSubmitting }

        assertIs<SessionState.LoggedIn>(backend.session.state.value)
        assertEquals("", vm.state.value.password, "password is not kept in memory after login")
        assertFalse(vm.state.value.isSubmitting)
    }

    @Test
    fun wrongPasswordShowsErrorAndClearsPassword() = runTest {
        val backend = FakeBackend(backgroundScope).apply { loginFails = "INVALID_CREDENTIALS" }
        val vm = LoginViewModel(backend.session)
        vm.onUsernameChanged("jkarimov")
        vm.onPasswordChanged("bad")

        vm.submit()
        vm.state.first { !it.isSubmitting }

        assertEquals(AppError.InvalidCredentials, vm.state.value.error)
        assertEquals("jkarimov", vm.state.value.username)
        assertEquals("", vm.state.value.password)

        vm.onPasswordChanged("x")
        assertEquals(null, vm.state.value.error, "typing clears the error")
    }

    @Test
    fun twoFactorStepAcceptsOnlySixDigits() = runTest {
        val backend = FakeBackend(backgroundScope).apply { twoFactorRequired = true }
        val vm = LoginViewModel(backend.session)
        vm.onUsernameChanged("admin")
        vm.onPasswordChanged("secret")
        vm.submit()
        vm.state.first { !it.isSubmitting }
        assertEquals(LoginStage.TWO_FACTOR, vm.state.value.stage)

        vm.onCodeChanged("12a3-4567")
        assertEquals("123456", vm.state.value.code)
        assertTrue(vm.state.value.canSubmit)

        vm.submit()
        vm.state.first { !it.isSubmitting }
        assertIs<SessionState.LoggedIn>(backend.session.state.value)
    }

    @Test
    fun backFromTwoFactorReturnsToCredentials() = runTest {
        val backend = FakeBackend(backgroundScope).apply { twoFactorRequired = true }
        val vm = LoginViewModel(backend.session)
        vm.onUsernameChanged("admin")
        vm.onPasswordChanged("secret")
        vm.submit()
        vm.state.first { !it.isSubmitting }

        vm.backToCredentials()

        assertEquals(LoginStage.CREDENTIALS, vm.state.value.stage)
        assertEquals("", vm.state.value.code)
    }

    @Test
    fun backendLoginSendsBothFactorsTogetherAndLogsOutWithRefreshToken() = runTest {
        val backend = FakeBackend(backgroundScope, useBackendApi = true)
        val vm = LoginViewModel(backend.session)
        vm.onUsernameChanged(" jkarimov ")
        vm.onPasswordChanged("secret")
        vm.submit()

        assertTrue(backend.calls.isEmpty())
        assertEquals(LoginStage.TWO_FACTOR, vm.state.value.stage)
        vm.onCodeChanged("012345")
        vm.submit()
        vm.state.first { !it.isSubmitting }

        val user = assertIs<SessionState.LoggedIn>(backend.session.state.value).user
        assertEquals(setOf(Role.WAREHOUSE_MANAGER, Role.MANAGEMENT), user.roles)
        assertEquals(listOf("auth/login"), backend.calls)
        val login = backend.requests.single()
        val body = AppJson.parseToJsonElement((login.body as TextContent).text).jsonObject
        assertEquals("jkarimov", body.getValue("username").jsonPrimitive.content)
        assertEquals("secret", body.getValue("password").jsonPrimitive.content)
        assertEquals("012345", body.getValue("totpCode").jsonPrimitive.content)
        assertEquals("ANDROID", body.getValue("deviceType").jsonPrimitive.content)
        assertTrue(body.getValue("deviceId").jsonPrimitive.content.isNotBlank())
        assertNull(login.headers[HttpHeaders.Authorization])

        backend.session.restore()
        assertEquals(user, assertIs<SessionState.LoggedIn>(backend.session.state.value).user)
        backend.session.logout()
        assertEquals(listOf("auth/login", "security/devices", "auth/logout"), backend.calls)
        assertEquals("Bearer a1", backend.requests[1].headers[HttpHeaders.Authorization])
        val logout = backend.requests.last()
        assertEquals("""{"refreshToken":"r1"}""", (logout.body as TextContent).text)
        assertNull(logout.headers[HttpHeaders.Authorization])
        assertNull(backend.tokenStore.read())
    }

    @Test
    fun failedBackendLoginDoesNotTryToRefresh() = runTest {
        val backend = FakeBackend(backgroundScope, useBackendApi = true).apply { loginFails = "ERR_AUTH_FAILED" }
        val previousTokens = AuthTokens("previous", "previous-refresh")
        backend.tokenStore.save(previousTokens)
        val vm = LoginViewModel(backend.session)
        vm.onUsernameChanged("jkarimov")
        vm.onPasswordChanged("secret")
        vm.submit()
        vm.onCodeChanged("012345")
        vm.submit()
        vm.state.first { !it.isSubmitting }

        assertEquals(AppError.InvalidSignIn, vm.state.value.error)
        assertEquals("", vm.state.value.code)
        assertEquals(listOf("auth/login"), backend.calls)
        assertEquals(previousTokens, backend.tokenStore.read())
    }

    @Test
    fun backendRestoreWipesDataForARevokedDevice() = runTest {
        val backend = FakeBackend(backgroundScope, useBackendApi = true)
        backend.session.login("jkarimov", "secret", "012345").getOrThrow()
        backend.revokedDeviceId = backend.secureStore.get("device.id")

        backend.session.restore()

        assertEquals(AppError.DeviceRevoked, assertIs<SessionState.LoggedOut>(backend.session.state.value).reason)
        assertEquals(1, backend.wipes)
        assertNull(backend.tokenStore.read())
    }
}

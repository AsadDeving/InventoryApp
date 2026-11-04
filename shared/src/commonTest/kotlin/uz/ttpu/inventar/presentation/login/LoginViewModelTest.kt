package uz.ttpu.inventar.presentation.login

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.auth.SessionState
import uz.ttpu.inventar.testing.FakeBackend
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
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
}

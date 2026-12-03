package uz.ttpu.inventar.presentation.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.auth.LoginStep
import uz.ttpu.inventar.domain.auth.SessionRepository
import uz.ttpu.inventar.core.asAppError

enum class LoginStage { CREDENTIALS, TWO_FACTOR }

data class LoginUiState(
    val stage: LoginStage = LoginStage.CREDENTIALS,
    val username: String = "",
    val password: String = "",
    val code: String = "",
    val isSubmitting: Boolean = false,
    val error: AppError? = null,
    val requiresTotp: Boolean = false,
) {
    val canSubmit: Boolean
        get() = !isSubmitting && when (stage) {
            LoginStage.CREDENTIALS -> username.isNotBlank() && password.isNotEmpty()
            LoginStage.TWO_FACTOR -> code.length == CODE_LENGTH &&
                (!requiresTotp || (username.isNotBlank() && password.isNotEmpty()))
        }

    companion object {
        const val CODE_LENGTH = 6
    }
}

/**
 * K1.3 login: the backend takes the password and authenticator code in one request (NFT-3.2).
 * The draft API still uses a separate challenge when it asks for 2FA.
 * On success it does nothing visible itself: [SessionRepository.state] flips to LoggedIn and the
 * app's root switches screens. Same ViewModel drives the iOS login screen.
 */
class LoginViewModel(private val session: SessionRepository) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState(requiresTotp = session.requiresTotp))
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    private var challengeId: String? = null

    fun onUsernameChanged(value: String) = _state.update { it.copy(username = value, error = null) }

    fun onPasswordChanged(value: String) = _state.update { it.copy(password = value, error = null) }

    /** Both APIs accept six ASCII digits, including leading zeros. */
    fun onCodeChanged(value: String) = _state.update {
        it.copy(code = value.filter { digit -> digit in '0'..'9' }.take(LoginUiState.CODE_LENGTH), error = null)
    }

    fun backToCredentials() {
        challengeId = null
        _state.update { it.copy(stage = LoginStage.CREDENTIALS, code = "", error = null) }
    }

    fun submit() {
        val current = _state.value
        if (!current.canSubmit) return
        if (current.stage == LoginStage.CREDENTIALS && current.requiresTotp) {
            _state.update { it.copy(stage = LoginStage.TWO_FACTOR, error = null) }
            return
        }
        _state.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            val result = when (current.stage) {
                LoginStage.CREDENTIALS -> session.login(current.username, current.password)
                LoginStage.TWO_FACTOR -> if (current.requiresTotp) {
                    session.login(current.username, current.password, current.code)
                } else {
                    session.verifyTwoFactor(challengeId.orEmpty(), current.code)
                }
            }
            result.fold(
                onSuccess = { step ->
                    when (step) {
                        LoginStep.Done -> _state.update { it.copy(isSubmitting = false, password = "", code = "") }
                        is LoginStep.NeedsTwoFactor -> {
                            challengeId = step.challengeId
                            _state.update { it.copy(isSubmitting = false, stage = LoginStage.TWO_FACTOR) }
                        }
                    }
                },
                onFailure = { failure ->
                    // Clear the secret the user must retype; keep the username.
                    _state.update {
                        it.copy(
                            isSubmitting = false,
                            error = failure.asAppError(),
                            password = if (it.stage == LoginStage.CREDENTIALS) "" else it.password,
                            code = "",
                        )
                    }
                },
            )
        }
    }
}

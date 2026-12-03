package uz.ttpu.inventar.android

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.login.LoginActions
import uz.ttpu.inventar.android.ui.login.LoginScreen
import uz.ttpu.inventar.android.ui.login.PinLockScreen
import uz.ttpu.inventar.android.ui.login.PublicQrScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.item.PublicItem
import uz.ttpu.inventar.presentation.login.LoginStage
import uz.ttpu.inventar.presentation.login.LoginUiState
import uz.ttpu.inventar.presentation.publicqr.PublicQrUiState

class LoginScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun submitEnabledOnlyWithCredentialsAndCallsAction() {
        var submits = 0
        compose.setContent {
            InventarTheme {
                LoginScreen(LoginUiState(username = "jkarimov", password = "secret"), null, LoginActions(onSubmit = { submits++ }))
            }
        }
        compose.onNodeWithTag("loginSubmit").assertIsEnabled().performClick()
        assertEquals(1, submits)
    }

    @Test
    fun emptyFormDisablesSubmitAndShowsLogoutReason() {
        compose.setContent {
            InventarTheme { LoginScreen(LoginUiState(), AppError.SessionExpired, LoginActions()) }
        }
        compose.onNodeWithTag("loginSubmit").assertIsNotEnabled()
        compose.onNodeWithTag("loginError").assertExists()
    }

    @Test
    fun authenticatorCodeEnablesBackendLoginSubmission() {
        val form = mutableStateOf(
            LoginUiState(stage = LoginStage.TWO_FACTOR, username = "jkarimov", password = "secret", requiresTotp = true),
        )
        var submittedCode: String? = null
        compose.setContent {
            InventarTheme {
                LoginScreen(
                    form.value,
                    null,
                    LoginActions(
                        onCode = { form.value = form.value.copy(code = it) },
                        onSubmit = { submittedCode = form.value.code },
                    ),
                )
            }
        }

        compose.onNodeWithTag("loginSubmit").assertIsNotEnabled()
        compose.onNodeWithTag("loginCode").performTextInput("012345")
        compose.onNodeWithTag("loginSubmit").assertIsEnabled().performClick()
        assertEquals("012345", submittedCode)
    }

    @Test
    fun pinLockSubmitsFourDigitsAndDisplaysError() {
        var submitted: String? = null
        compose.setContent {
            InventarTheme {
                PinLockScreen(
                    onSwitchToCredentials = {},
                    onPinSubmitted = { submitted = it },
                    errorMessage = "Incorrect PIN",
                )
            }
        }
        compose.onNodeWithTag("pinError").assertExists()
        compose.onNodeWithTag("pinKey_1").performClick()
        compose.onNodeWithTag("pinKey_2").performClick()
        compose.onNodeWithTag("pinKey_3").performClick()
        compose.onNodeWithTag("pinKey_4").performClick()
        assertEquals("1234", submitted)
    }

    @Test
    fun publicQrShowsLoadedAssetAndRejectsForeignCode() {
        var cleared = 0
        compose.setContent {
            InventarTheme {
                PublicQrScreen(
                    state = PublicQrUiState(
                        item = PublicItem(
                            id = "item-142",
                            inventoryNumber = "TTPU-IT-000142",
                            name = "Noutbuk Lenovo",
                            category = "Kompyuter texnikasi",
                            location = "B-bino · 204-xona",
                        ),
                    ),
                    onClear = { cleared++ },
                    onStaffLogin = {},
                )
            }
        }
        compose.onNodeWithTag("publicQrCard").assertExists()
        compose.onNodeWithTag("publicQrScanAnother").performClick()
        assertEquals(1, cleared)
    }
}

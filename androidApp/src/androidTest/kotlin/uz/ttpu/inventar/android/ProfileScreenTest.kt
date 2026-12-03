package uz.ttpu.inventar.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.profile.ProfileActions
import uz.ttpu.inventar.android.ui.profile.ProfileScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.domain.settings.UserSettings
import uz.ttpu.inventar.presentation.profile.ProfileUiState

class ProfileScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val user = User(
        id = "u-42",
        fullName = "Jasur Karimov",
        position = "Katta o'qituvchi",
        department = "IT markazi",
        roles = setOf(Role.RESPONSIBLE_PERSON, Role.COMMISSION_MEMBER),
        sessionTimeoutMinutes = 30,
    )

    @Test
    fun togglesSecurityAndNotificationSettingsAndLocks() {
        var inAppValue: Boolean? = null
        var bioValue: Boolean? = null
        var locks = 0
        var refreshes = 0
        compose.setContent {
            InventarTheme {
                ProfileScreen(
                    user = user,
                    onLogout = {},
                    state = ProfileUiState(
                        settings = UserSettings(notifyInApp = true, pinEnabled = true, biometricEnabled = true),
                        downloadedSessions = 1,
                        pendingUploads = 2,
                    ),
                    actions = ProfileActions(
                        onToggleInApp = { inAppValue = it },
                        onToggleBiometric = { bioValue = it },
                        onLockNow = { locks++ },
                        onRefreshOffline = { refreshes++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag("toggle_in_app").performScrollTo().performClick()
        assertEquals(false, inAppValue)

        compose.onNodeWithTag("toggle_biometric").performScrollTo().performClick()
        assertEquals(false, bioValue)

        compose.onNodeWithTag("lockNowBtn").performScrollTo().performClick()
        assertEquals(1, locks)

        compose.onNodeWithTag("profileRefreshOffline").performScrollTo().performClick()
        assertEquals(1, refreshes)
    }
}

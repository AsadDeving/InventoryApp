package uz.ttpu.inventar.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.profile.ProfileScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.core.i18n.Language
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.User

class MainShellTest {
    @get:Rule
    val compose = createComposeRule()

    private val user = User("u-42", "Jasur Karimov", null, null, setOf(Role.RESPONSIBLE_PERSON), 30)

    @Test
    fun profileSwitchesLanguageAndLogsOut() {
        var picked: Language? = null
        var logouts = 0
        compose.setContent {
            InventarTheme { ProfileScreen(user = user, onLogout = { logouts++ }, onLanguage = { picked = it }) }
        }
        compose.onNodeWithTag("language_ru").performClick()
        compose.onNodeWithTag("logout").performClick()
        assertEquals(Language.RU, picked)
        assertEquals(1, logouts)
    }
}

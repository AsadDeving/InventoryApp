package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.home.HomeScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.presentation.home.HomeUiState

class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun showsStateFromSharedViewModel() {
        compose.setContent {
            InventarTheme {
                HomeScreen(
                    HomeUiState("Raqamli inventar", "Salom!", "Android 15 (API 35)"),
                    User("u-42", "Jasur Karimov", null, null, emptySet(), 30),
                )
            }
        }
        compose.onNodeWithTag("appName").assertTextEquals("Raqamli inventar")
        compose.onNodeWithTag("platform").assertTextEquals("Android 15 (API 35)")
    }
}

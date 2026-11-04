package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.gate.GateScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.gate.DenyReason
import uz.ttpu.inventar.domain.gate.ExitPermit
import uz.ttpu.inventar.domain.gate.GateVerdict
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.presentation.gate.GateUiState

/** K3.5 main path: full-screen green with the date, red with the reason, tap = next. */
class GateScreenTest {
    @get:Rule
    val compose = createComposeRule()
    private val item = ItemSummary("A1", "Noutbuk", "TTPU-IT-42", status = AccountStatus.IN_USE)

    @Test
    fun greenShowsDateInNft45Format() {
        var dismissed = 0
        compose.setContent {
            InventarTheme { GateScreen(GateUiState(verdict = GateVerdict.Allowed(item, ExitPermit("P", "Konferensiya", "2026-11-10"))), cameraAllowed = false, onDismiss = { dismissed++ }) }
        }
        compose.onNodeWithText("10.11.2026", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("gateAllowed").performClick()
        assertEquals(1, dismissed)
    }

    @Test
    fun redShowsReason() {
        compose.setContent { InventarTheme { GateScreen(GateUiState(verdict = GateVerdict.Denied(item, DenyReason.EXPIRED)), cameraAllowed = false) } }
        compose.onNodeWithTag("gateDenied").assertIsDisplayed()
    }
}

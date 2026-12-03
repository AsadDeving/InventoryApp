package uz.ttpu.inventar.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.item.ItemCardScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.presentation.item.ItemCardUiState

class ItemCardScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun offlineCardShowsCacheNotice() {
        val card = ItemCard("A1", "Monitor", "TTPU-AV-1", "Orgtexnika", status = AccountStatus.IN_USE, condition = TechCondition.GOOD)
        compose.setContent { InventarTheme { ItemCardScreen(ItemCardUiState.Loaded(card, emptyList(), fromCache = true), {}, {}, {}) } }
        compose.onNodeWithTag("itemCard").assertExists()
        compose.onNodeWithTag("fromCache").assertExists()
    }

    @Test
    fun choosingAMatchCallsBack() {
        var chosen: String? = null
        val matches = listOf(ItemSummary("A1", "M1", "X", status = AccountStatus.IN_USE), ItemSummary("A2", "M2", "X", status = AccountStatus.IN_REPAIR))
        compose.setContent { InventarTheme { ItemCardScreen(ItemCardUiState.Choose(matches), {}, { chosen = it.id }, {}) } }
        compose.onNodeWithTag("match_A2").performClick()
        assertEquals("A2", chosen)
    }
}

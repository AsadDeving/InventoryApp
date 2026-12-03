package uz.ttpu.inventar.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.label.LabelActions
import uz.ttpu.inventar.android.ui.label.LabelVerificationScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.label.LabelCheck
import uz.ttpu.inventar.presentation.label.LabelVerificationUiState

class LabelVerificationScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val item = ItemSummary("AV-1", "Monitor", "TTPU-AV-1", status = AccountStatus.IN_WAREHOUSE)

    @Test
    fun pickingFromQueueSelectsItem() {
        var picked: String? = null
        compose.setContent {
            InventarTheme {
                LabelVerificationScreen(LabelVerificationUiState(loadingQueue = false, queue = listOf(item)), LabelActions(onSelect = { picked = it.id }), showCamera = false)
            }
        }
        compose.onNodeWithTag("queue_AV-1").performClick()
        assertEquals("AV-1", picked)
    }

    @Test
    fun networkErrorOffersRetry() {
        var retries = 0
        compose.setContent {
            InventarTheme {
                LabelVerificationScreen(
                    LabelVerificationUiState(loadingQueue = false, current = item, check = LabelCheck.Match, error = AppError.NoConnection),
                    LabelActions(onRetry = { retries++ }),
                    showCamera = false,
                )
            }
        }
        compose.onNodeWithTag("labelRetry").performClick()
        assertEquals(1, retries)
    }
}

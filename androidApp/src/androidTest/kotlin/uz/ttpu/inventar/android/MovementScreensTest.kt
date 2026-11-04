package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.movement.AcceptanceActions
import uz.ttpu.inventar.android.ui.movement.AcceptanceScreen
import uz.ttpu.inventar.android.ui.movement.IssueActions
import uz.ttpu.inventar.android.ui.movement.IssueScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.labeling.RoomInfo
import uz.ttpu.inventar.domain.movement.EmployeeSummary
import uz.ttpu.inventar.domain.movement.PendingAcceptance
import uz.ttpu.inventar.presentation.acceptance.AcceptanceUiState
import uz.ttpu.inventar.presentation.issue.IssueStep
import uz.ttpu.inventar.presentation.issue.IssueUiState

class MovementScreensTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun issueSendNeedsBasis() {
        val base = IssueUiState(
            step = IssueStep.CONFIRM,
            item = ItemCard("A1", "Monitor", "TTPU-AV-1", "x", status = AccountStatus.IN_WAREHOUSE, condition = TechCondition.GOOD),
            roomId = "B-105",
            recipient = EmployeeSummary("E-7", "Jasur Karimov"),
        )
        compose.setContent { InventarTheme { IssueScreen(base, IssueActions(), showCamera = false) } }
        compose.onNodeWithTag("issueSend").assertIsNotEnabled()
    }

    @Test
    fun pendingItemOpensWithConfirmAndReject() {
        var selected: String? = null
        val p = PendingAcceptance("I-1", ItemSummary("A1", "Monitor", "TTPU-AV-1", status = AccountStatus.IN_TRANSIT), RoomInfo("B-105", "105-xona"), "Dilnoza", "2026-11-03T10:00:00+05:00")
        compose.setContent { InventarTheme { AcceptanceScreen(AcceptanceUiState(loading = false, pending = listOf(p)), AcceptanceActions(onSelect = { selected = it.issueId })) } }
        compose.onNodeWithTag("acc_I-1").performClick()
        assertEquals("I-1", selected)
    }

    @Test
    fun detailShowsOneTapButtons() {
        val p = PendingAcceptance("I-1", ItemSummary("A1", "Monitor", "TTPU-AV-1", status = AccountStatus.IN_TRANSIT), RoomInfo("B-105", "105-xona"), "Dilnoza", "2026-11-03T10:00:00+05:00")
        var starts = 0
        compose.setContent { InventarTheme { AcceptanceScreen(AcceptanceUiState(loading = false, pending = listOf(p), selected = p), AcceptanceActions(onStartConfirm = { starts++ })) } }
        compose.onNodeWithTag("accRejectStart").assertIsEnabled()
        compose.onNodeWithTag("accConfirmStart").performClick()
        assertEquals(1, starts)
    }
}

package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.approval.ApprovalActions
import uz.ttpu.inventar.android.ui.approval.approvalsSection
import uz.ttpu.inventar.android.ui.movement.AcceptanceActions
import uz.ttpu.inventar.android.ui.movement.AcceptanceScreen
import uz.ttpu.inventar.android.ui.property.MyPropertyActions
import uz.ttpu.inventar.android.ui.property.MyPropertyScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.approval.Approval
import uz.ttpu.inventar.domain.approval.ApprovalType
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.property.PropertyFilter
import uz.ttpu.inventar.presentation.acceptance.AcceptanceUiState
import uz.ttpu.inventar.presentation.approval.ApprovalsUiState
import uz.ttpu.inventar.presentation.property.MyPropertyUiState

/** K3.4 main paths: My property → item / filter / pending; Tasks → one-tap approve. */
class MyPropertyScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val items = listOf(
        ItemSummary("A1", "Monitor", "TTPU-AV-1", status = AccountStatus.IN_USE),
        ItemSummary("A3", "Printer", "TTPU-AV-3", status = AccountStatus.IN_REPAIR),
    )

    @Test
    fun itemTapFilterAndPendingBanner() {
        var opened: String? = null
        var filter: AccountStatus? = null
        var tasks = 0
        compose.setContent {
            InventarTheme {
                MyPropertyScreen(
                    MyPropertyUiState(loading = false, all = items, visible = items, counts = PropertyFilter.counts(items), pendingAcceptances = 1),
                    MyPropertyActions(onOpen = { opened = it.id }, onFilter = { filter = it }, onOpenTasks = { tasks++ }),
                )
            }
        }
        compose.onNodeWithTag("prop_A3").performClick()
        assertEquals("A3", opened)
        compose.onNodeWithTag("chip_IN_REPAIR").performClick()
        assertEquals(AccountStatus.IN_REPAIR, filter)
        compose.onNodeWithTag("propPending").performClick()
        assertEquals(1, tasks)
    }

    @Test
    fun approvalIsOneTap() {
        val a = Approval("P1", ApprovalType.EXIT_PERMIT, "Noutbukni olib chiqish", items[0], "Jasur", "2026-11-05T09:00:00+05:00", null)
        var approved: String? = null
        compose.setContent {
            InventarTheme {
                AcceptanceScreen(AcceptanceUiState(loading = false), AcceptanceActions(), header = {
                    approvalsSection(ApprovalsUiState(loading = false, items = listOf(a)), ApprovalActions(onApprove = { approved = it.id }))
                })
            }
        }
        compose.onNodeWithTag("appr_P1").assertIsDisplayed()
        compose.onNodeWithTag("apprApprove_P1").performClick()
        assertEquals("P1", approved)
    }
}

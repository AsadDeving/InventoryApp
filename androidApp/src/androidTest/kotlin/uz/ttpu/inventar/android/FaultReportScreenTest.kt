package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.fault.FaultActions
import uz.ttpu.inventar.android.ui.fault.FaultReportScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.fault.FaultReceipt
import uz.ttpu.inventar.domain.fault.Urgency
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.presentation.fault.FaultStep
import uz.ttpu.inventar.presentation.fault.FaultUiState

class FaultReportScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val item = ItemCard(
        id = "A1",
        name = "Noutbuk Lenovo",
        inventoryNumber = "TTPU-IT-000142",
        category = "Kompyuter texnikasi",
        status = AccountStatus.IN_USE,
        condition = TechCondition.GOOD,
        warrantyUntil = "2027-09-12",
    )

    @Test
    fun validDescriptionEnablesSendAndUrgencySwitches() {
        var pickedUrgency: Urgency? = null
        var sends = 0
        compose.setContent {
            InventarTheme {
                FaultReportScreen(
                    state = FaultUiState(
                        step = FaultStep.FORM,
                        item = item,
                        description = "Ekran yonmayapti",
                        urgency = Urgency.NORMAL,
                    ),
                    actions = FaultActions(
                        onUrgency = { pickedUrgency = it },
                        onSend = { sends++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag("urg_HIGH").performClick()
        assertEquals(Urgency.HIGH, pickedUrgency)
        compose.onNodeWithTag("faultSend").assertIsEnabled().performClick()
        assertEquals(1, sends)
    }

    @Test
    fun writtenOffItemDisablesSubmitAndDoneShowsWarrantyReceipt() {
        compose.setContent {
            InventarTheme {
                FaultReportScreen(
                    state = FaultUiState(
                        step = FaultStep.FORM,
                        item = item.copy(status = AccountStatus.WRITTEN_OFF),
                        description = "Ekran singan",
                        writtenOff = true,
                    ),
                    actions = FaultActions(),
                )
            }
        }
        compose.onNodeWithTag("faultWrittenOff").assertExists()
        compose.onNodeWithTag("faultSend").assertIsNotEnabled()
    }

    @Test
    fun doneStateShowsReceiptAndWarrantyInfo() {
        compose.setContent {
            InventarTheme {
                FaultReportScreen(
                    state = FaultUiState(
                        step = FaultStep.DONE,
                        item = item,
                        receipt = FaultReceipt("FT-2026-041", underWarranty = true, supplierContact = "+998 71 200-11-22"),
                    ),
                    actions = FaultActions(),
                )
            }
        }
        compose.onNodeWithTag("faultDone").assertExists()
        compose.onNodeWithTag("faultWarranty").assertExists()
    }
}

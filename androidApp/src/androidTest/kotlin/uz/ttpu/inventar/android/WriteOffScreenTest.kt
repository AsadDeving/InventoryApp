package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.writeoff.WriteOffActions
import uz.ttpu.inventar.android.ui.writeoff.WriteOffScreen
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.writeoff.WriteOffReason
import uz.ttpu.inventar.presentation.writeoff.WriteOffStep
import uz.ttpu.inventar.presentation.writeoff.WriteOffUiState

class WriteOffScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val item = ItemCard(
        id = "A1",
        name = "Printer HP",
        inventoryNumber = "TTPU-OF-000311",
        category = "Orgtexnika",
        status = AccountStatus.IN_USE,
        condition = TechCondition.UNUSABLE,
    )

    @Test
    fun reasonAndValidFormAllowSubmit() {
        var pickedReason: WriteOffReason? = null
        var sends = 0
        compose.setContent {
            InventarTheme {
                WriteOffScreen(
                    state = WriteOffUiState(
                        step = WriteOffStep.FORM,
                        item = item,
                        reason = WriteOffReason.UNUSABLE,
                        description = "Plata kuyib ketgan, ta'mirga yaroqsiz",
                        photoCount = 1,
                    ),
                    actions = WriteOffActions(
                        onReason = { pickedReason = it },
                        onSend = { sends++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag("woReason_OBSOLETE").performScrollTo().performClick()
        assertEquals(WriteOffReason.OBSOLETE, pickedReason)
        compose.onNodeWithTag("woSend").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, sends)
    }

    @Test
    fun missingPhotoForUnusableDisablesSubmit() {
        compose.setContent {
            InventarTheme {
                WriteOffScreen(
                    state = WriteOffUiState(
                        step = WriteOffStep.FORM,
                        item = item,
                        reason = WriteOffReason.UNUSABLE,
                        description = "Plata kuyib ketgan, ta'mirga yaroqsiz",
                        photoCount = 0,
                    ),
                    actions = WriteOffActions(),
                )
            }
        }
        compose.onNodeWithTag("woSend").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun doneStateShowsApplicationId() {
        compose.setContent {
            InventarTheme {
                WriteOffScreen(
                    state = WriteOffUiState(
                        step = WriteOffStep.DONE,
                        item = item,
                        applicationId = "WO-2026-019",
                    ),
                    actions = WriteOffActions(),
                )
            }
        }
        compose.onNodeWithTag("woDone").assertExists()
    }
}

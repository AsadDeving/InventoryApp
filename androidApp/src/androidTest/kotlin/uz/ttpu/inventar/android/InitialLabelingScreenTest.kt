package uz.ttpu.inventar.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.labeling.InitialLabelingActions
import uz.ttpu.inventar.android.ui.labeling.InitialLabelingScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.labeling.RoomInfo
import uz.ttpu.inventar.presentation.labeling.InitialLabelingUiState
import uz.ttpu.inventar.presentation.labeling.LabelingStep

class InitialLabelingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val room = RoomInfo("B-105", "105-xona", "B blok")
    private val monitor = ItemSummary("R1", "Monitor", "TTPU-AV-0001", status = AccountStatus.IN_USE)

    @Test
    fun linkStepLinksCandidateOrMarksExtra() {
        var linked: String? = null
        var extra: String? = null
        compose.setContent {
            InventarTheme {
                InitialLabelingScreen(
                    InitialLabelingUiState(step = LabelingStep.LINK_LABEL, room = room, pendingLabel = "L-1", candidates = listOf(monitor)),
                    InitialLabelingActions(onLink = { linked = it.id }, onExtra = { extra = it }),
                    showCamera = false,
                )
            }
        }
        compose.onNodeWithTag("ilCandidate_R1").performClick()
        compose.onNodeWithTag("ilExtra").performTextInput("Kreslo")
        compose.onNodeWithTag("ilMarkExtra").performClick()
        assertEquals("R1", linked)
        assertEquals("Kreslo", extra)
    }

    @Test
    fun reviewShowsMissingAndSubmits() {
        var submits = 0
        compose.setContent {
            InventarTheme {
                InitialLabelingScreen(
                    InitialLabelingUiState(step = LabelingStep.REVIEW, room = room, missing = listOf(monitor)),
                    InitialLabelingActions(onSubmit = { submits++ }),
                    showCamera = false,
                )
            }
        }
        compose.onNodeWithTag("ilMissing").assertExists()
        compose.onNodeWithTag("ilSubmit").performClick()
        assertEquals(1, submits)
    }
}

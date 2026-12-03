package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.counting.CountingActions
import uz.ttpu.inventar.android.ui.counting.CountingScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.counting.CountEntry
import uz.ttpu.inventar.domain.counting.CountMark
import uz.ttpu.inventar.domain.counting.ExpectedItem
import uz.ttpu.inventar.domain.counting.RoomLine
import uz.ttpu.inventar.domain.counting.RoomProgress
import uz.ttpu.inventar.domain.counting.RoomSheet
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.presentation.counting.CountScanResult
import uz.ttpu.inventar.presentation.counting.CountingStep
import uz.ttpu.inventar.presentation.counting.CountingUiState

/** K4.2 main path on the room screen: green banner, pending badge, edit a counted line, finish the room. */
class CountingScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun roomShowsMarksAndFinishes() {
        val a = ExpectedItem("A1", "R1", "Monitor", "TTPU-1", null, AccountStatus.IN_USE)
        val entry = CountEntry("A1", "R1", CountMark.EXPECTED, TechCondition.GOOD, null, false, "Monitor", "TTPU-1")
        val sheet = RoomSheet(RoomProgress("R1", "105-xona", "B blok", 2, 1, false), listOf(RoomLine(a, entry), RoomLine(a.copy(itemId = "A2", name = "Printer"), null)), emptyList())
        var edited: String? = null
        var finish = 0
        compose.setContent {
            InventarTheme {
                CountingScreen(
                    CountingUiState(step = CountingStep.ROOM, sheet = sheet, pendingUploads = 2, lastScan = CountScanResult.Marked(CountMark.EXPECTED, "Monitor", "TTPU-1")),
                    cameraAllowed = false,
                    actions = CountingActions(onEdit = { edited = it.itemKey }, onAskFinish = { finish++ }),
                )
            }
        }
        compose.onNodeWithTag("pendingBadge").assertIsDisplayed()
        compose.onNodeWithTag("countBanner").assertIsDisplayed()
        compose.onNodeWithTag("line_A1").performClick()
        assertEquals("A1", edited)
        compose.onNodeWithTag("countFinish").performClick()
        assertEquals(1, finish)
    }
}

package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.scan.ScanActions
import uz.ttpu.inventar.android.ui.scan.ScanScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.scan.ScanOutcome
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.presentation.scan.ScanMode
import uz.ttpu.inventar.presentation.scan.ScannerUiState

class ScanScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun switchesModesAndTogglesTorch() {
        var pickedMode: ScanMode? = null
        var torchClicks = 0
        compose.setContent {
            InventarTheme {
                ScanScreen(
                    state = ScannerUiState(
                        mode = ScanMode.CAMERA,
                        acceptedCount = 2,
                        last = ScanOutcome.Accepted(ScanTarget.Item("item-142"), ScanSource.CAMERA),
                    ),
                    actions = ScanActions(
                        onMode = { pickedMode = it },
                        onTorch = { torchClicks++ },
                    ),
                    cameraAvailable = false,
                )
            }
        }
        compose.onNodeWithTag("scanCount").assertExists()
        compose.onNodeWithTag("scanResult").assertExists()
        compose.onNodeWithTag("torch").performClick()
        assertEquals(1, torchClicks)

        compose.onNodeWithTag("mode_MANUAL").performClick()
        assertEquals(ScanMode.MANUAL, pickedMode)
    }

    @Test
    fun manualModeSubmitsTypedNumber() {
        var submits = 0
        compose.setContent {
            InventarTheme {
                ScanScreen(
                    state = ScannerUiState(mode = ScanMode.MANUAL, manualInput = "TTPU-IT-000142"),
                    actions = ScanActions(onManualSubmit = { submits++ }),
                    cameraAvailable = false,
                )
            }
        }
        compose.onNodeWithTag("manualSubmit").assertIsEnabled().performClick()
        assertEquals(1, submits)
    }
}

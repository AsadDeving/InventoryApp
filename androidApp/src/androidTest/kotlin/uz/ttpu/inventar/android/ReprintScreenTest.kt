package uz.ttpu.inventar.android

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.label.ReprintContent
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.label.LabelContent
import uz.ttpu.inventar.platform.PrinterInfo
import uz.ttpu.inventar.presentation.label.ReprintUiState

/** K5.2 main path: pick printer, reason given → Print enabled and tapped. */
class ReprintScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun printNeedsPrinterAndReason() {
        val p = PrinterInfo("00:11", "ZQ220")
        val item = LabelContent("A1", "TTPU-1", "Monitor")
        var prints = 0
        compose.setContent {
            InventarTheme {
                ReprintContent(ReprintUiState(item = item, printers = listOf(p), selected = p, reason = "Yorliq yirtilgan"), {}, {}, { prints++ })
            }
        }
        compose.onNodeWithTag("reprintPrint").assertIsEnabled().performClick()
        assertEquals(1, prints)
    }

    @Test
    fun noPrinterDisablesPrint() {
        compose.setContent { InventarTheme { ReprintContent(ReprintUiState(item = LabelContent("A1", "TTPU-1", "Monitor"), reason = "Yorliq yirtilgan"), {}, {}, {}) } }
        compose.onNodeWithTag("noPrinter").assertExists()
        compose.onNodeWithTag("reprintPrint").assertIsNotEnabled()
    }
}

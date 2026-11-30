package uz.ttpu.inventar.android

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.counting.ConflictsScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.sync.ConflictOption
import uz.ttpu.inventar.domain.sync.SessionConflict
import uz.ttpu.inventar.presentation.counting.ConflictsUiState

class ConflictsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun emptyStateShowsNoConflicts() {
        compose.setContent {
            InventarTheme {
                ConflictsScreen(
                    state = ConflictsUiState(loading = false, conflicts = emptyList()),
                    onBack = {},
                    onRefresh = {},
                    onChoose = { _, _ -> },
                )
            }
        }
        compose.onNodeWithTag("conflictsNone").assertExists()
    }

    @Test
    fun chairPicksConflictOption() {
        var resolved: Pair<String, String>? = null
        val conflict = SessionConflict(
            id = "c-1",
            itemId = "item-142",
            itemName = "Noutbuk Lenovo",
            inventoryNumber = "TTPU-IT-000142",
            options = listOf(
                ConflictOption("opt-a", "Ali", "204-xona", TechCondition.GOOD, "2026-11-29T10:00:00Z"),
                ConflictOption("opt-b", "Vali", "108-xona", TechCondition.NEEDS_REPAIR, "2026-11-29T10:15:00Z"),
            ),
        )
        compose.setContent {
            InventarTheme {
                ConflictsScreen(
                    state = ConflictsUiState(loading = false, conflicts = listOf(conflict)),
                    onBack = {},
                    onRefresh = {},
                    onChoose = { c, optionId -> resolved = c.id to optionId },
                )
            }
        }
        compose.onNodeWithTag("conflict_c-1").assertExists()
        compose.onNodeWithTag("option_opt-b").performClick()
        assertEquals("c-1" to "opt-b", resolved)
    }
}

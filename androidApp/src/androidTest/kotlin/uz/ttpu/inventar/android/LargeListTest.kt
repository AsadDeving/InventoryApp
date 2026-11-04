package uz.ttpu.inventar.android

import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uz.ttpu.inventar.android.ui.property.MyPropertyActions
import uz.ttpu.inventar.android.ui.property.MyPropertyScreen
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.property.PropertyFilter
import uz.ttpu.inventar.presentation.property.MyPropertyUiState

/**
 * K6.3 (NFT-1.5): a 5 000-item list renders lazily and scrolls to the end.
 * On a phone the time is logged (tag K6.3); the field test (K6.2) repeats it on a cheap Android 10 phone.
 */
class LargeListTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun fiveThousandItemsScrollToTheEnd() {
        val items = (0 until 5_000).map { ItemSummary("A$it", "Buyum $it", "TTPU-$it", status = if (it % 7 == 0) AccountStatus.IN_REPAIR else AccountStatus.IN_USE, roomName = "${it / 50}-xona") }
        compose.setContent {
            InventarTheme {
                MyPropertyScreen(MyPropertyUiState(loading = false, all = items, visible = items, counts = PropertyFilter.counts(items)), MyPropertyActions())
            }
        }
        val start = SystemClock.elapsedRealtime()
        // 2 header items (title, search + chips) come before the rows.
        compose.onNodeWithTag("propList").performScrollToIndex(items.size + 1)
        compose.onNodeWithTag("prop_A4999").assertExists()
        val ms = SystemClock.elapsedRealtime() - start
        Log.i("K6.3", "scrolled 5000 items in $ms ms")
        assertTrue("scroll to end took $ms ms", ms < 5_000)
    }
}

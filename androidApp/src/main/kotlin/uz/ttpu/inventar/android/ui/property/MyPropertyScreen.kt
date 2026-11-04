package uz.ttpu.inventar.android.ui.property

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.item.ItemCardScreen
import uz.ttpu.inventar.android.ui.item.StatusChip
import uz.ttpu.inventar.android.ui.item.label
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.property.PropertyFilter
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.presentation.item.ItemCardUiState
import uz.ttpu.inventar.presentation.item.ItemCardViewModel
import uz.ttpu.inventar.presentation.property.MyPropertyUiState
import uz.ttpu.inventar.presentation.property.MyPropertyViewModel

data class MyPropertyActions(
    val onRefresh: () -> Unit = {},
    val onFilter: (AccountStatus?) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onOpen: (ItemSummary) -> Unit = {},
    val onOpenTasks: () -> Unit = {},
)

/** K3.4 / FT-14.1 "Mening mulkim" (Figma 16:1184). Tapping an item opens its card. */
@Composable
fun MyPropertyRoute(
    onOpenTasks: () -> Unit,
    viewModel: MyPropertyViewModel = koinViewModel(),
    cardViewModel: ItemCardViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val card by cardViewModel.state.collectAsStateWithLifecycle()
    if (card != ItemCardUiState.Idle) {
        BackHandler(onBack = cardViewModel::close)
        ItemCardScreen(card, onBack = cardViewModel::close, onChoose = cardViewModel::choose, onRetry = cardViewModel::retry)
        return
    }
    MyPropertyScreen(
        state,
        MyPropertyActions(viewModel::refresh, viewModel::onFilter, viewModel::onQuery, { cardViewModel.open(ScanTarget.Item(it.id)) }, onOpenTasks),
    )
}

@Composable
fun MyPropertyScreen(state: MyPropertyUiState, actions: MyPropertyActions) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.s200).testTag("propList"), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.s200), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.prop_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = actions.onRefresh) { Text(stringResource(R.string.acc_refresh)) }
            }
            Text(
                pluralStringResource(R.plurals.prop_total, state.all.size, state.all.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("propTotal"),
            )
        }
        // FT-14.1: "kutilayotgan tasdiqlar" — one tap to the Tasks tab.
        if (state.pendingAcceptances > 0) item {
            val s = InventarThemeExtras.status
            Surface(
                shape = RoundedCornerShape(Radius.r12),
                color = s.warningContainer,
                modifier = Modifier.fillMaxWidth().clickable(onClick = actions.onOpenTasks).testTag("propPending"),
            ) {
                Text(
                    pluralStringResource(R.plurals.prop_pending, state.pendingAcceptances, state.pendingAcceptances),
                    color = s.onWarningContainer,
                    modifier = Modifier.padding(Spacing.s100),
                )
            }
        }
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = actions.onQuery,
                label = { Text(stringResource(R.string.prop_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("propSearch"),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                state.counts.forEach { c ->
                    FilterChip(
                        selected = state.filter == c.status,
                        onClick = { actions.onFilter(c.status) },
                        label = { Text(stringResource(c.status.label()) + " · " + c.count) },
                        modifier = Modifier.testTag("chip_${c.status.name}"),
                    )
                }
            }
            state.error?.let { Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("propError")) }
        }
        when {
            state.loading -> item { Box(Modifier.fillMaxWidth().padding(Spacing.s300), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            state.visible.isEmpty() -> item {
                Text(stringResource(R.string.prop_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("propEmpty"))
            }
            else -> items(state.visible, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(Radius.r12),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().clickable { actions.onOpen(item) }.testTag("prop_${item.id}"),
                ) {
                    Row(Modifier.padding(Spacing.s200), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            Text(item.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            item.roomName?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        StatusChip(item.status)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun MyPropertyPreview() {
    val items = listOf(
        ItemSummary("A1", "Monitor Dell P2422H", "TTPU-AV-004311", status = AccountStatus.IN_USE, roomName = "B blok, 105-xona"),
        ItemSummary("A3", "Printer HP", "TTPU-AV-000077", status = AccountStatus.IN_REPAIR, roomName = "B blok, 105-xona"),
    )
    InventarTheme {
        MyPropertyScreen(
            MyPropertyUiState(loading = false, all = items, visible = items, counts = PropertyFilter.counts(items), pendingAcceptances = 2),
            MyPropertyActions(),
        )
    }
}

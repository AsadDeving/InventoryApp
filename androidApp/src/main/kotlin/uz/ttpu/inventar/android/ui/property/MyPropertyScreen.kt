package uz.ttpu.inventar.android.ui.property

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarSecondaryButton
import uz.ttpu.inventar.android.ui.components.InventarTopBar
import uz.ttpu.inventar.android.ui.fault.FaultReportRoute
import uz.ttpu.inventar.android.ui.item.ItemCardScreen
import uz.ttpu.inventar.android.ui.item.StatusChip
import uz.ttpu.inventar.android.ui.item.label
import uz.ttpu.inventar.android.ui.movement.IssueRoute
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.android.ui.writeoff.WriteOffRoute
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.movement.MovementKind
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
    var faultItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var writeOffItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var transferItemId by rememberSaveable { mutableStateOf<String?>(null) }

    writeOffItemId?.let { id ->
        WriteOffRoute(itemId = id, onBack = { writeOffItemId = null })
        return
    }
    faultItemId?.let { id ->
        FaultReportRoute(itemId = id, onBack = { faultItemId = null })
        return
    }
    transferItemId?.let { id ->
        IssueRoute(kind = MovementKind.TRANSFER, initialItemId = id, onBack = { transferItemId = null })
        return
    }
    if (card != ItemCardUiState.Idle) {
        BackHandler(onBack = cardViewModel::close)
        ItemCardScreen(
            state = card,
            onBack = cardViewModel::close,
            onChoose = cardViewModel::choose,
            onRetry = cardViewModel::retry,
            onReportFault = { faultItemId = it },
            onWriteOff = { writeOffItemId = it },
            onTransfer = { transferItemId = it },
        )
        return
    }
    MyPropertyScreen(
        state = state,
        actions = MyPropertyActions(
            onRefresh = viewModel::refresh,
            onFilter = viewModel::onFilter,
            onQuery = viewModel::onQuery,
            onOpen = { cardViewModel.open(ScanTarget.Item(it.id)) },
            onOpenTasks = onOpenTasks,
        ),
    )
}

/**
 * Figma `Mobile / Mening mulkim` (`16:1184`):
 * - Top bar `"Mening mulkim"` + Bell icon
 * - Pending-issue blue-bordered card (`"Sizga N ta buyum berildi"`, `"✓ Tasdiqlash"` + `"Rad etish"`)
 * - 3 KPI stat cards (`buyum`, `foydalanishda`, `ta'mirda`)
 * - `"Biriktirilgan buyumlar"` section with search, status chips, and grouped white card item rows
 *
 * Keeps exact 2-header-item LazyColumn structure before `itemsIndexed` so `LargeListTest`
 * (`performScrollToIndex(items.size + 1)`) and `MyPropertyScreenTest` pass.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyPropertyScreen(state: MyPropertyUiState, actions: MyPropertyActions) {
    val inRepairCount = state.counts.firstOrNull { it.status == AccountStatus.IN_REPAIR }?.count ?: 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("propList"),
        contentPadding = PaddingValues(bottom = Spacing.s300),
    ) {
        // Header index 0: Top bar + Pending Acceptance Banner + 3 KPI cards
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s200)) {
                InventarTopBar(
                    title = stringResource(R.string.prop_title),
                    subtitle = pluralStringResource(R.plurals.prop_total, state.all.size, state.all.size),
                    subtitleTestTag = "propTotal",
                    onNotificationClick = actions.onOpenTasks,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.s250),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s200),
                ) {
                    if (state.pendingAcceptances > 0) {
                        InventarCard(
                            onClick = actions.onOpenTasks,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("propPending"),
                            radius = Radius.r16,
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = InventarThemeExtras.status.infoBorder,
                            contentPadding = PaddingValues(Spacing.s200),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(Radius.r8)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_truck),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pluralStringResource(
                                                R.plurals.prop_pending,
                                                state.pendingAcceptances,
                                                state.pendingAcceptances,
                                            ),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.prop_pending_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
                                ) {
                                    InventarPrimaryButton(
                                        text = stringResource(R.string.acc_confirm),
                                        onClick = actions.onOpenTasks,
                                        leadingIcon = R.drawable.ic_check,
                                        height = 40.dp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    InventarSecondaryButton(
                                        text = stringResource(R.string.acc_reject),
                                        onClick = actions.onOpenTasks,
                                        height = 40.dp,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // 3 KPI Cards (Figma 16:1184)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
                    ) {
                        KpiStatCard(
                            value = state.all.size.toString(),
                            label = stringResource(R.string.prop_kpi_items),
                            modifier = Modifier.weight(1f),
                        )
                        KpiStatCard(
                            value = "${state.all.count { it.status == AccountStatus.IN_USE }}",
                            label = stringResource(AccountStatus.IN_USE.label()).lowercase(),
                            modifier = Modifier.weight(1f),
                        )
                        KpiStatCard(
                            value = inRepairCount.toString(),
                            label = stringResource(R.string.prop_kpi_repair),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Header index 1: Section header + Search + Status Filter Chips
        item(key = "filters") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s250, vertical = Spacing.s200),
                verticalArrangement = Arrangement.spacedBy(Spacing.s100),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.prop_assigned_items),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.prop_show_all),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { actions.onFilter(null) },
                    )
                }

                OutlinedTextField(
                    value = state.query,
                    onValueChange = actions.onQuery,
                    label = { Text(stringResource(R.string.prop_search)) },
                    singleLine = true,
                    shape = RoundedCornerShape(Radius.r8),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("propSearch"),
                )

                if (state.counts.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                        state.counts.forEach { c ->
                            FilterChip(
                                selected = state.filter == c.status,
                                onClick = { actions.onFilter(c.status) },
                                label = { Text("${stringResource(c.status.label())} (${c.count})") },
                                modifier = Modifier.testTag("chip_${c.status.name}"),
                            )
                        }
                    }
                }

                state.error?.let {
                    Text(
                        text = it.text(),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("propError"),
                    )
                }
                if (state.loading) {
                    CircularProgressIndicator()
                } else if (state.visible.isEmpty()) {
                    Text(
                        text = stringResource(R.string.prop_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("propEmpty"),
                    )
                }
            }
        }

        // Index 2 .. (items.size + 1): Grouped white card rows
        val totalVisible = state.visible.size
        itemsIndexed(state.visible, key = { _, item -> item.id }) { index, item ->
            val shape = when {
                totalVisible == 1 -> RoundedCornerShape(Radius.r16)
                index == 0 -> RoundedCornerShape(topStart = Radius.r16, topEnd = Radius.r16)
                index == totalVisible - 1 -> RoundedCornerShape(bottomStart = Radius.r16, bottomEnd = Radius.r16)
                else -> RectangleShape
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s250),
            ) {
                Surface(
                    onClick = { actions.onOpen(item) },
                    shape = shape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prop_${item.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.s200, vertical = Spacing.s100),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(Radius.r8)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tab_box),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s25),
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(item.inventoryNumber, item.roomName).joinToString(" · "),
                                style = InventoryNumberStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        StatusChip(item.status)
                    }
                }
                if (index < totalVisible - 1) {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun KpiStatCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    InventarCard(
        modifier = modifier,
        radius = Radius.r12,
        contentPadding = PaddingValues(Spacing.s100),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s25)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

package uz.ttpu.inventar.android.ui.item

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarDetailTopBar
import uz.ttpu.inventar.android.ui.components.InventarPillBadge
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarSecondaryButton
import uz.ttpu.inventar.android.ui.components.QuickActionCard
import uz.ttpu.inventar.android.ui.label.ReprintSheet
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.HistoryEntry
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.label.LabelContent
import uz.ttpu.inventar.domain.writeoff.WriteOffRules
import uz.ttpu.inventar.presentation.item.ItemCardUiState

@StringRes
fun AccountStatus.label(): Int = when (this) {
    AccountStatus.IN_WAREHOUSE -> R.string.status_in_warehouse
    AccountStatus.IN_TRANSIT -> R.string.status_in_transit
    AccountStatus.IN_USE -> R.string.status_in_use
    AccountStatus.TEMPORARILY_OUTSIDE -> R.string.status_temporarily_outside
    AccountStatus.IN_REPAIR -> R.string.status_in_repair
    AccountStatus.SEARCHING -> R.string.status_searching
    AccountStatus.WRITE_OFF_RECOMMENDED -> R.string.status_write_off_recommended
    AccountStatus.WRITTEN_OFF -> R.string.status_written_off
}

@StringRes
fun TechCondition.label(): Int = when (this) {
    TechCondition.GOOD -> R.string.condition_good
    TechCondition.NEEDS_REPAIR -> R.string.condition_needs_repair
    TechCondition.UNUSABLE -> R.string.condition_unusable
}

/**
 * Figma pill badge for the 8 account statuses (`radius=999.dp`).
 */
@Composable
fun StatusChip(status: AccountStatus, modifier: Modifier = Modifier) {
    val s = InventarThemeExtras.status
    val (bg, fg) = when (status) {
        AccountStatus.IN_USE -> s.successContainer to s.onSuccessContainer
        AccountStatus.IN_TRANSIT, AccountStatus.TEMPORARILY_OUTSIDE, AccountStatus.IN_REPAIR ->
            s.warningContainer to s.onWarningContainer
        AccountStatus.IN_WAREHOUSE -> s.infoContainer to s.onInfoContainer
        AccountStatus.SEARCHING, AccountStatus.WRITE_OFF_RECOMMENDED ->
            s.errorContainer to s.onErrorContainer
        AccountStatus.WRITTEN_OFF -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(Radius.full),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(status.label()),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .padding(horizontal = Spacing.s80, vertical = Spacing.s25)
                .testTag("statusChip"),
        )
    }
}

/** K2.2 item card (`Mobile / Buyum kartochkasi` Figma 66:5339). */
@Composable
fun ItemCardScreen(
    state: ItemCardUiState,
    onBack: () -> Unit,
    onChoose: (ItemSummary) -> Unit,
    onRetry: () -> Unit,
    onReportFault: ((String) -> Unit)? = null,
    onWriteOff: ((String) -> Unit)? = null,
    onTransfer: ((String) -> Unit)? = null,
) {
    var reprinting by remember { mutableStateOf<ItemCard?>(null) }
    reprinting?.let { c ->
        ReprintSheet(LabelContent(c.id, c.inventoryNumber, c.name), onClose = { reprinting = null })
    }

    val loaded = state as? ItemCardUiState.Loaded
    val topTitle = loaded?.card?.inventoryNumber ?: stringResource(R.string.card_identification)
    val topSub = if (loaded != null) stringResource(R.string.card_opened_via_qr) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        InventarDetailTopBar(
            title = topTitle,
            subtitle = topSub,
            titleStyle = if (loaded != null) {
                InventoryNumberStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize)
            } else {
                MaterialTheme.typography.titleLarge
            },
            onBack = onBack,
            backTestTag = "cardBack",
            onMoreClick = loaded?.let { l -> { reprinting = l.card } },
        )

        when (state) {
            ItemCardUiState.Idle, ItemCardUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(Modifier.testTag("cardLoading"))
            }
            is ItemCardUiState.Loaded -> LoadedCard(
                state = state,
                onReportFault = onReportFault?.let { cb -> { cb(state.card.id) } },
                onWriteOff = onWriteOff?.let { cb -> { cb(state.card.id) } },
                onTransfer = onTransfer?.let { cb -> { cb(state.card.id) } },
                onReprint = { reprinting = state.card },
            )
            is ItemCardUiState.Choose -> ChooseItemList(state.matches, onChoose)
            is ItemCardUiState.NotFound -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.s250),
            ) {
                Text(
                    text = stringResource(R.string.card_not_found, state.query),
                    modifier = Modifier.testTag("cardMessage"),
                )
            }
            is ItemCardUiState.Error -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Spacing.s250),
                verticalArrangement = Arrangement.spacedBy(Spacing.s100),
            ) {
                Text(
                    text = state.error.text(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("cardError"),
                )
                InventarPrimaryButton(
                    text = stringResource(R.string.card_retry),
                    onClick = onRetry,
                    modifier = Modifier.testTag("cardRetry"),
                )
            }
        }
    }
}

@Composable
private fun ChooseItemList(matches: List<ItemSummary>, onChoose: (ItemSummary) -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.s250, vertical = Spacing.s200)
            .testTag("chooseList"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s100),
    ) {
        item {
            Text(stringResource(R.string.card_choose), style = MaterialTheme.typography.titleMedium)
        }
        items(matches, key = { it.id }) { m ->
            InventarCard(
                onClick = { onChoose(m) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("match_${m.id}"),
                contentPadding = PaddingValues(Spacing.s200),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(m.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        StatusChip(m.status)
                    }
                    Text(m.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    m.roomName?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

/**
 * Figma `Mobile / Buyum kartochkasi` (`66:5339`):
 * - Hero card with item name (20sp), status/condition/warranty badges, and icon fact rows with dividers
 * - Side-by-side quick action tiles (`Ko'chirish`, `Nosozlik`) + Reprint / Write-off actions
 * - `"Oxirgi harakatlar"` timeline card with green check circles and vertical connectors
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoadedCard(
    state: ItemCardUiState.Loaded,
    onReportFault: (() -> Unit)?,
    onWriteOff: (() -> Unit)?,
    onTransfer: (() -> Unit)?,
    onReprint: () -> Unit,
) {
    val c = state.card
    val locationText = listOfNotNull(c.building, c.roomName, c.department).joinToString(" · ").ifBlank { null }
    // Device-test fix: scanning a new item resets scroll to the top of the card.
    val listState = rememberLazyListState()
    LaunchedEffect(c.id) { listState.scrollToItem(0) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.s250, vertical = Spacing.s200)
            .testTag("itemCard"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s200),
    ) {
        if (state.fromCache) {
            item(key = "cache_notice") {
                InventarCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fromCache"),
                    radius = Radius.r12,
                    containerColor = InventarThemeExtras.status.warningContainer,
                    borderColor = InventarThemeExtras.status.warningBorder,
                    contentPadding = PaddingValues(Spacing.s100),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_wifi_slash),
                            contentDescription = null,
                            tint = InventarThemeExtras.status.onWarningContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.card_from_cache),
                            color = InventarThemeExtras.status.onWarningContainer,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        // Hero Card (Figma 66:5339)
        item(key = "hero") {
            InventarCard(
                modifier = Modifier.fillMaxWidth(),
                radius = Radius.r16,
                contentPadding = PaddingValues(Spacing.s200),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    Text(
                        text = c.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = c.inventoryNumber,
                        style = InventoryNumberStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
                        verticalArrangement = Arrangement.spacedBy(Spacing.s50),
                    ) {
                        StatusChip(c.status)
                        c.condition?.let { condition ->
                            InventarPillBadge(
                                text = stringResource(condition.label()),
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = InventarThemeExtras.status.textSecondary,
                            )
                        }
                        Formatters.date(c.warrantyUntil)?.let { wDate ->
                            InventarPillBadge(
                                text = stringResource(R.string.card_warranty_active, wDate),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    val facts = buildList<Triple<Int, String, String>> {
                        locationText?.let { add(Triple(R.drawable.ic_map_pin, stringResource(R.string.card_location), it)) }
                        c.responsiblePerson?.let { add(Triple(R.drawable.ic_tab_profile, stringResource(R.string.card_responsible), it)) }
                        Formatters.money(c.residualValue)?.let { add(Triple(R.drawable.ic_chart_bar, stringResource(R.string.card_residual_value), it)) }
                        Formatters.money(c.initialValue)?.let { add(Triple(R.drawable.ic_chart_bar, stringResource(R.string.card_initial_value), it)) }
                        c.category?.let { add(Triple(R.drawable.ic_tab_box, stringResource(R.string.card_category), it)) }
                        listOfNotNull(c.manufacturer, c.model).joinToString(" ").takeIf { it.isNotBlank() }?.let {
                            add(Triple(R.drawable.ic_note, stringResource(R.string.card_model), it))
                        }
                        c.serialNumber?.let { add(Triple(R.drawable.ic_tab_scan, stringResource(R.string.card_serial), it)) }
                        Formatters.date(c.purchaseDate)?.let { add(Triple(R.drawable.ic_note, stringResource(R.string.card_purchase_date), it)) }
                    }

                    facts.forEachIndexed { idx, (iconRes, label, value) ->
                        if (idx > 0) {
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        FactRow(iconRes = iconRes, label = label, value = value)
                    }
                }
            }
        }

        // Quick Action Tiles Row: Ko'chirish + Nosozlik (Figma 66:5339)
        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                ) {
                    if (onTransfer != null) {
                        QuickActionCard(
                            title = stringResource(R.string.card_action_transfer),
                            iconRes = R.drawable.ic_arrows_left_right,
                            onClick = onTransfer,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("transferItem"),
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                    if (onReportFault != null && c.status != AccountStatus.WRITTEN_OFF) {
                        QuickActionCard(
                            title = stringResource(R.string.card_action_fault),
                            iconRes = R.drawable.ic_wrench,
                            onClick = onReportFault,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reportFault"),
                            iconTint = MaterialTheme.colorScheme.onSurface,
                            iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                ) {
                    InventarSecondaryButton(
                        text = stringResource(R.string.reprint_title),
                        onClick = onReprint,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reprint"),
                    )
                    if (onWriteOff != null && WriteOffRules.canApply(c.status)) {
                        InventarSecondaryButton(
                            text = stringResource(R.string.wo_open),
                            onClick = onWriteOff,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("writeOff"),
                        )
                    }
                }
            }
        }

        // "Oxirgi harakatlar" timeline card (Figma 66:5339)
        item(key = "history") {
            InventarCard(
                modifier = Modifier.fillMaxWidth(),
                radius = Radius.r16,
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(
                    text = stringResource(R.string.card_recent_history),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = Spacing.s200, vertical = Spacing.s100),
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                if (state.history.isEmpty()) {
                    Text(
                        text = stringResource(R.string.card_no_history),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.s200),
                    )
                } else {
                    Column(modifier = Modifier.padding(Spacing.s200)) {
                        state.history.forEachIndexed { idx, entry ->
                            HistoryTimelineRow(
                                entry = entry,
                                isLast = idx == state.history.lastIndex,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FactRow(
    @DrawableRes iconRes: Int,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.s60),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s25)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun HistoryTimelineRow(
    entry: HistoryEntry,
    isLast: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxHeight(),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(InventarThemeExtras.status.successContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = InventarThemeExtras.status.onSuccessContainer,
                    modifier = Modifier.size(14.dp),
                )
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s25),
        ) {
            Text(
                text = entry.resultingStatus?.let { stringResource(it.label()) } ?: entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val sub = listOfNotNull(Formatters.date(entry.date), entry.actor).joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

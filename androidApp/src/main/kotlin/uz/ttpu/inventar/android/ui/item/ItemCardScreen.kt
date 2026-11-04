package uz.ttpu.inventar.android.ui.item

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.HistoryEntry
import uz.ttpu.inventar.domain.item.HistoryType
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.item.TechCondition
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

/** Status chip colours as in Figma 16:1184 ("Foydalanishda" green, "Ta'mirda" amber). */
@Composable
fun StatusChip(status: AccountStatus) {
    val s = InventarThemeExtras.status
    val (bg, fg) = when (status) {
        AccountStatus.IN_USE, AccountStatus.IN_WAREHOUSE -> s.successContainer to s.onSuccessContainer
        AccountStatus.IN_TRANSIT, AccountStatus.TEMPORARILY_OUTSIDE -> s.infoContainer to s.onInfoContainer
        AccountStatus.IN_REPAIR, AccountStatus.WRITE_OFF_RECOMMENDED -> s.warningContainer to s.onWarningContainer
        AccountStatus.SEARCHING, AccountStatus.WRITTEN_OFF -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(shape = RoundedCornerShape(Radius.r8), color = bg) {
        Text(
            stringResource(status.label()),
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = Spacing.s75, vertical = Spacing.s25).testTag("statusChip"),
        )
    }
}

/** K2.2 item card (FT-8.1, TZ §6.2). Value rows are hidden when the server withholds them (FT-8.7). */
@Composable
fun ItemCardScreen(
    state: ItemCardUiState,
    onBack: () -> Unit,
    onChoose: (ItemSummary) -> Unit,
    onRetry: () -> Unit,
    onReportFault: ((String) -> Unit)? = null,
    onWriteOff: ((String) -> Unit)? = null,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            TextButton(onClick = onBack, modifier = Modifier.padding(Spacing.s75).testTag("cardBack")) {
                Text("← " + stringResource(R.string.action_back))
            }
            when (state) {
                ItemCardUiState.Idle, ItemCardUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is ItemCardUiState.Loaded -> CardContent(state.card, state.history, state.fromCache, onReportFault, onWriteOff)
                is ItemCardUiState.Choose -> ChooseList(state.matches, onChoose)
                is ItemCardUiState.NotFound -> Message(stringResource(R.string.card_not_found, state.query))
                is ItemCardUiState.Error -> Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s200)) {
                    Text(state.error.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("cardError"))
                    Button(onClick = onRetry) { Text(stringResource(R.string.card_retry)) }
                }
            }
        }
    }
}

@Composable
private fun CardContent(card: ItemCard, history: List<HistoryEntry>, fromCache: Boolean, onReportFault: ((String) -> Unit)?, onWriteOff: ((String) -> Unit)?) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("itemCard"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.s200),
        verticalArrangement = Arrangement.spacedBy(Spacing.s200),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                if (fromCache) {
                    Text(stringResource(R.string.card_from_cache), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("fromCache"))
                }
                Text(card.name, style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s75), verticalAlignment = Alignment.CenterVertically) {
                    Text(card.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    StatusChip(card.status)
                }
                // FT-7.1 / NFT-4.3: scan → card → report = 3 taps.
                if (onReportFault != null && card.status != AccountStatus.WRITTEN_OFF) {
                    androidx.compose.material3.OutlinedButton(onClick = { onReportFault(card.id) }, modifier = Modifier.fillMaxWidth().testTag("reportFault")) {
                        Text(stringResource(R.string.fault_open))
                    }
                }
                // K5.3 / FT-11.2: the MJSh's write-off application; the server checks who may file it (NFT-3.1).
                if (onWriteOff != null && uz.ttpu.inventar.domain.writeoff.WriteOffRules.canApply(card.status)) {
                    androidx.compose.material3.TextButton(onClick = { onWriteOff(card.id) }, modifier = Modifier.fillMaxWidth().testTag("writeOff")) {
                        Text(stringResource(R.string.wo_open))
                    }
                }
            }
        }
        item {
            Section(R.string.card_identification) {
                Field(R.string.card_category, card.category)
                Field(R.string.card_model, listOfNotNull(card.manufacturer, card.model).joinToString(" ").ifBlank { null })
                Field(R.string.card_serial, card.serialNumber, mono = true)
                Field(R.string.card_condition, stringResource(card.condition.label()))
            }
        }
        item {
            Section(R.string.card_location) {
                Field(R.string.card_room, listOfNotNull(card.building, card.roomName).joinToString(", ").ifBlank { null })
                Field(R.string.card_department, card.department)
                Field(R.string.card_responsible, card.responsiblePerson)
            }
        }
        if (card.initialValue != null || card.residualValue != null || card.purchaseDate != null) {
            item {
                Section(R.string.card_value) {
                    Field(R.string.card_purchase_date, Formatters.date(card.purchaseDate))
                    Field(R.string.card_warranty, Formatters.date(card.warrantyUntil))
                    Field(R.string.card_initial_value, Formatters.money(card.initialValue))
                    Field(R.string.card_residual_value, Formatters.money(card.residualValue))
                }
            }
        }
        item { Text(stringResource(R.string.card_history), style = MaterialTheme.typography.titleMedium) }
        if (history.isEmpty()) {
            item { Text(stringResource(R.string.card_no_history), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(history) { entry -> HistoryRow(entry) }
    }
}

@Composable
private fun Section(@StringRes title: Int, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(Radius.r12), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun Field(@StringRes label: Int, value: String?, mono: Boolean = false) {
    if (value.isNullOrBlank()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = if (mono) InventoryNumberStyle else MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry) {
    Column(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s100)) {
            Text(Formatters.date(entry.date).orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(entry.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
        entry.actor?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        HorizontalDivider(Modifier.padding(top = Spacing.s75), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ChooseList(matches: List<ItemSummary>, onChoose: (ItemSummary) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
        item { Text(stringResource(R.string.card_choose), style = MaterialTheme.typography.titleMedium) }
        items(matches, key = { it.id }) { match ->
            Surface(
                shape = RoundedCornerShape(Radius.r12),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().clickable { onChoose(match) }.testTag("match_${match.id}"),
            ) {
                Row(Modifier.padding(Spacing.s200), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(match.name, style = MaterialTheme.typography.titleSmall)
                        Text(match.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusChip(match.status)
                }
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Text(text, modifier = Modifier.padding(Spacing.s200).testTag("cardMessage"))
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ItemCardPreview() {
    InventarTheme {
        ItemCardScreen(
            state = ItemCardUiState.Loaded(
                ItemCard(
                    id = "AV-004311", name = "Monitor Dell P2422H", inventoryNumber = "TTPU-AV-004311", category = "Kompyuter va orgtexnika",
                    model = "P2422H", manufacturer = "Dell", serialNumber = "CN-0ABC123", status = AccountStatus.IN_USE,
                    condition = TechCondition.GOOD, building = "B blok", roomName = "105-xona", department = "Kompyuter muhandisligi kafedrasi",
                    responsiblePerson = "Jasur Karimov", purchaseDate = "2024-09-12", warrantyUntil = "2027-09-12",
                    initialValue = 3_450_000, residualValue = 2_160_000,
                ),
                listOf(HistoryEntry("2026-11-03T10:15:00+05:00", HistoryType.ISSUE, "Ombordan berildi: B blok, 105-xona", "Dilnoza Yusupova")),
                fromCache = false,
            ),
            onBack = {}, onChoose = {}, onRetry = {},
        )
    }
}


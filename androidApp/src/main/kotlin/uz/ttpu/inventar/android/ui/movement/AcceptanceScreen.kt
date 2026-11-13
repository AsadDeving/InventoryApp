package uz.ttpu.inventar.android.ui.movement

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarDetailTopBar
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarSecondaryButton
import uz.ttpu.inventar.android.ui.item.StatusChip
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.movement.PendingAcceptance
import uz.ttpu.inventar.domain.signing.SignOutcome
import uz.ttpu.inventar.presentation.acceptance.AcceptanceMode
import uz.ttpu.inventar.presentation.acceptance.AcceptanceUiState
import uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel

data class AcceptanceActions(
    val onSelect: (PendingAcceptance) -> Unit = {},
    val onClose: () -> Unit = {},
    val onStartConfirm: () -> Unit = {},
    val onSignWithEimzo: () -> Unit = {},
    val onCode: (String) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onStartReject: () -> Unit = {},
    val onReason: (String) -> Unit = {},
    val onReject: () -> Unit = {},
    val onRefresh: () -> Unit = {},
)

@Composable
fun AcceptanceRoute(viewModel: AcceptanceViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AcceptanceScreen(
        state = state,
        actions = AcceptanceActions(
            onSelect = viewModel::select,
            onClose = viewModel::close,
            onStartConfirm = viewModel::startConfirm,
            onSignWithEimzo = viewModel::confirmWithEimzo,
            onCode = viewModel::onCodeChanged,
            onConfirm = viewModel::confirm,
            onStartReject = viewModel::startReject,
            onReason = viewModel::onReasonChanged,
            onReject = viewModel::reject,
            onRefresh = viewModel::refresh,
        ),
    )
}

@Composable
fun AcceptanceScreen(
    state: AcceptanceUiState,
    actions: AcceptanceActions,
    header: LazyListScope.() -> Unit = {},
) {
    val selected = state.selected
    if (selected != null) {
        AcceptanceDetail(selected, state, actions)
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = Spacing.s250, vertical = Spacing.s200),
        verticalArrangement = Arrangement.spacedBy(Spacing.s100),
    ) {
        header()
        item(key = "acc_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.acc_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(onClick = actions.onRefresh) {
                    Text(stringResource(R.string.acc_refresh))
                }
            }
        }
        state.lastDone?.let {
            item(key = "acc_done") {
                InventarCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = InventarThemeExtras.status.successContainer,
                    borderColor = InventarThemeExtras.status.successBorder,
                    contentPadding = PaddingValues(Spacing.s100),
                ) {
                    Text(
                        text = stringResource(if (it.second) R.string.acc_done_accepted else R.string.acc_done_rejected, it.first.item.name),
                        color = InventarThemeExtras.status.onSuccessContainer,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        state.error?.let {
            item(key = "acc_error") {
                Text(it.text(), color = MaterialTheme.colorScheme.error)
            }
        }
        if (state.loading) {
            item(key = "acc_loading") { CircularProgressIndicator() }
        } else if (state.pending.isEmpty()) {
            item(key = "acc_empty") {
                Text(
                    text = stringResource(R.string.acc_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        items(state.pending, key = { "acc_${it.issueId}" }) { p ->
            InventarCard(
                onClick = { actions.onSelect(p) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("acc_${p.issueId}"),
                radius = Radius.r16,
                contentPadding = PaddingValues(Spacing.s200),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(Radius.r8)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_truck),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Spacing.s25),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = p.item.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            StatusChip(p.item.status)
                        }
                        Text(
                            text = p.item.inventoryNumber,
                            style = InventoryNumberStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = listOfNotNull(p.room.name, p.fromName, Formatters.date(p.issuedAt)).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AcceptanceDetail(p: PendingAcceptance, state: AcceptanceUiState, actions: AcceptanceActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        InventarDetailTopBar(
            title = p.item.name,
            subtitle = p.item.inventoryNumber,
            onBack = actions.onClose,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.s250, vertical = Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
        ) {
            InventarCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                    Text(p.item.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${stringResource(R.string.card_room)}: ${p.room.name}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = stringResource(R.string.acc_from, p.fromName, Formatters.date(p.issuedAt).orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.acc_responsibility_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when (state.mode) {
                AcceptanceMode.VIEW, AcceptanceMode.SIGNING -> {
                    if (state.eimzoAvailable) {
                        InventarPrimaryButton(
                            text = stringResource(R.string.acc_sign_eimzo),
                            onClick = actions.onSignWithEimzo,
                            enabled = !state.busy,
                            leadingIcon = R.drawable.ic_pen_nib,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("accConfirmEimzo"),
                        )
                    }
                    if (state.mode == AcceptanceMode.SIGNING) {
                        Text(
                            text = stringResource(R.string.acc_signing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.signOutcome != null && state.signOutcome !is SignOutcome.Signed) {
                        Text(
                            text = stringResource(R.string.acc_sign_not_done),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                    ) {
                        InventarSecondaryButton(
                            text = stringResource(R.string.acc_reject),
                            onClick = actions.onStartReject,
                            enabled = !state.busy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("accRejectStart"),
                        )
                        InventarPrimaryButton(
                            text = stringResource(R.string.acc_confirm),
                            onClick = actions.onStartConfirm,
                            enabled = !state.busy,
                            leadingIcon = R.drawable.ic_check,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("accConfirmStart"),
                        )
                    }
                }
                AcceptanceMode.CONFIRM -> {
                    state.otp?.let { otp ->
                        Text(
                            text = stringResource(R.string.acc_code_sent, otp.sentTo),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedTextField(
                        value = state.code,
                        onValueChange = actions.onCode,
                        label = { Text(stringResource(R.string.login_2fa_code)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accOtpInput"),
                    )
                    InventarPrimaryButton(
                        text = stringResource(R.string.acc_confirm),
                        onClick = actions.onConfirm,
                        enabled = state.canConfirm,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("accConfirmSubmit"),
                    )
                }
                AcceptanceMode.REJECT -> {
                    OutlinedTextField(
                        value = state.reason,
                        onValueChange = actions.onReason,
                        label = { Text(stringResource(R.string.acc_reason)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accRejectReason"),
                    )
                    InventarPrimaryButton(
                        text = stringResource(R.string.acc_reject),
                        onClick = actions.onReject,
                        enabled = state.canReject,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("accRejectSubmit"),
                    )
                }
            }
            state.error?.let {
                Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("accError"))
            }
        }
    }
}

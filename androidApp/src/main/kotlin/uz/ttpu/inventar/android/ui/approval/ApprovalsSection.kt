package uz.ttpu.inventar.android.ui.approval

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarSecondaryButton
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.approval.Approval
import uz.ttpu.inventar.domain.approval.ApprovalType
import uz.ttpu.inventar.presentation.approval.ApprovalsUiState

data class ApprovalActions(
    val onApprove: (Approval) -> Unit = {},
    val onStartReject: (Approval) -> Unit = {},
    val onReason: (String) -> Unit = {},
    val onCancelReject: () -> Unit = {},
    val onReject: () -> Unit = {},
    val onRefresh: () -> Unit = {},
)

/**
 * Figma `Mobile / Vazifalar` (`65:5226`) approval cards inside the Tasks list.
 * Preserves all existing `testTag`s (`appr_${a.id}`, `apprApprove_${a.id}`, `apprRejectStart_${a.id}`).
 */
fun LazyListScope.approvalsSection(state: ApprovalsUiState, actions: ApprovalActions) {
    item(key = "appr_header") {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
            Text(
                text = stringResource(R.string.appr_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            state.error?.let {
                Text(
                    text = it.text(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("apprError"),
                )
            }
            state.lastDone?.let { (a, ok) ->
                Text(
                    text = stringResource(if (ok) R.string.appr_done_approved else R.string.appr_done_rejected, a.title),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    if (!state.loading && state.items.isEmpty()) {
        item(key = "appr_empty") {
            Text(
                text = stringResource(R.string.home_pending_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    items(state.items, key = { "appr_${it.id}" }) { a ->
        ApprovalCard(
            approval = a,
            busy = state.busyId == a.id,
            onApprove = { actions.onApprove(a) },
            onStartReject = { actions.onStartReject(a) },
        )
    }
}

@Composable
fun ApprovalCard(
    approval: Approval,
    busy: Boolean,
    onApprove: () -> Unit,
    onStartReject: () -> Unit,
) {
    val iconRes = when (approval.type) {
        ApprovalType.TRANSFER_DEPARTMENT -> R.drawable.ic_arrows_left_right
        ApprovalType.REPAIR_RETURN -> R.drawable.ic_wrench
        else -> R.drawable.ic_truck
    }
    InventarCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("appr_${approval.id}"),
        radius = Radius.r16,
        contentPadding = PaddingValues(Spacing.s200),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
            Row(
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
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s25),
                ) {
                    Text(
                        text = approval.type.label(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = approval.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    approval.item?.let { item ->
                        Text(
                            text = "${item.name} · ${item.inventoryNumber}",
                            style = InventoryNumberStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = listOfNotNull(approval.requestedBy, Formatters.date(approval.requestedAt)).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    approval.note?.takeIf { it.isNotBlank() }?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
            ) {
                InventarPrimaryButton(
                    text = stringResource(R.string.acc_confirm),
                    onClick = onApprove,
                    enabled = !busy,
                    leadingIcon = R.drawable.ic_check,
                    height = 44.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apprApprove_${approval.id}"),
                )
                InventarSecondaryButton(
                    text = stringResource(R.string.acc_reject),
                    onClick = onStartReject,
                    enabled = !busy,
                    height = 44.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("apprRejectStart_${approval.id}"),
                )
            }
        }
    }
}

@Composable
fun ApprovalRejectDialog(state: ApprovalsUiState, actions: ApprovalActions) {
    val target = state.rejecting ?: return
    AlertDialog(
        onDismissRequest = actions.onCancelReject,
        title = { Text(target.title, style = MaterialTheme.typography.titleMedium) },
        text = {
            OutlinedTextField(
                value = state.reason,
                onValueChange = actions.onReason,
                label = { Text(stringResource(R.string.acc_reason)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apprRejectReason"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = actions.onReject,
                enabled = state.canReject,
                modifier = Modifier.testTag("apprRejectSubmit"),
            ) {
                Text(stringResource(R.string.acc_reject))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onCancelReject) {
                Text(stringResource(R.string.action_back))
            }
        },
    )
}

@Composable
private fun ApprovalType.label(): String = stringResource(
    when (this) {
        ApprovalType.TRANSFER_DEPARTMENT -> R.string.appr_type_transfer
        ApprovalType.RETURN_TO_WAREHOUSE -> R.string.appr_type_return
        ApprovalType.EXIT_PERMIT -> R.string.appr_type_exit
        ApprovalType.WRITE_OFF -> R.string.appr_type_write_off
        ApprovalType.SERVICE_LETTER -> R.string.appr_type_letter
        ApprovalType.REPAIR_RETURN -> R.string.appr_type_repair_return
        ApprovalType.OTHER -> R.string.appr_type_other
    },
)

package uz.ttpu.inventar.android.ui.approval

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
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
    val onCancelReject: () -> Unit = {},
    val onReason: (String) -> Unit = {},
    val onReject: () -> Unit = {},
)

@StringRes
fun ApprovalType.label(): Int = when (this) {
    ApprovalType.TRANSFER_DEPARTMENT -> R.string.appr_type_transfer
    ApprovalType.RETURN_TO_WAREHOUSE -> R.string.appr_type_return
    ApprovalType.EXIT_PERMIT -> R.string.appr_type_exit
    ApprovalType.WRITE_OFF -> R.string.appr_type_write_off
    ApprovalType.SERVICE_LETTER -> R.string.appr_type_letter
    ApprovalType.REPAIR_RETURN -> R.string.appr_type_repair_return
    ApprovalType.OTHER -> R.string.appr_type_other
}

/**
 * K3.4 / FT-14.2: approval requests at the top of the Tasks tab, each with one-tap
 * "Tasdiqlash" and "Rad etish" (reason required). Rendered inside the acceptance list so
 * the whole tab scrolls as one list.
 */
fun LazyListScope.approvalsSection(state: ApprovalsUiState, actions: ApprovalActions) {
    if (state.items.isEmpty() && state.lastDone == null && state.error == null) return
    item {
        Text(stringResource(R.string.appr_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.s200))
        state.lastDone?.let { (a, approved) ->
            Text(
                stringResource(if (approved) R.string.appr_done_approved else R.string.appr_done_rejected, a.title),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("apprDone"),
            )
        }
        state.error?.let { Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("apprError")) }
    }
    items(state.items, key = { "appr_" + it.id }) { a ->
        val busy = state.busyId == a.id
        Surface(shape = RoundedCornerShape(Radius.r12), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().testTag("appr_${a.id}")) {
            Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                Text(stringResource(a.type.label()), style = MaterialTheme.typography.labelMedium, color = InventarThemeExtras.status.onWarningContainer)
                Text(a.title, style = MaterialTheme.typography.titleSmall)
                a.item?.let { Text(it.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text(
                    stringResource(R.string.acc_from, a.requestedBy, Formatters.date(a.requestedAt).orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                a.note?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (state.rejecting?.id == a.id) {
                    OutlinedTextField(
                        value = state.reason,
                        onValueChange = actions.onReason,
                        label = { Text(stringResource(R.string.acc_reason)) },
                        modifier = Modifier.fillMaxWidth().testTag("apprReason"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                        TextButton(onClick = actions.onCancelReject) { Text(stringResource(R.string.action_back)) }
                        Button(onClick = actions.onReject, enabled = state.canReject, modifier = Modifier.weight(1f).testTag("apprReject")) {
                            Text(stringResource(R.string.acc_reject))
                        }
                    }
                } else {
                    // FT-14.2: one tap each; buttons are ≥ 48 dp (WCAG target size, NFT-4.4).
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                        Button(onClick = { actions.onApprove(a) }, enabled = !busy, modifier = Modifier.weight(1f).height(48.dp).testTag("apprApprove_${a.id}")) {
                            Text(stringResource(R.string.acc_confirm))
                        }
                        OutlinedButton(onClick = { actions.onStartReject(a) }, enabled = !busy, modifier = Modifier.weight(1f).height(48.dp).testTag("apprRejectStart_${a.id}")) {
                            Text(stringResource(R.string.acc_reject))
                        }
                    }
                }
            }
        }
    }
}

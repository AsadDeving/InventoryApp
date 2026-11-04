package uz.ttpu.inventar.android.ui.movement

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.movement.PendingAcceptance
import uz.ttpu.inventar.presentation.acceptance.AcceptanceMode
import uz.ttpu.inventar.presentation.acceptance.AcceptanceUiState
import uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel

data class AcceptanceActions(
    val onRefresh: () -> Unit = {},
    val onSelect: (PendingAcceptance) -> Unit = {},
    val onClose: () -> Unit = {},
    val onStartConfirm: () -> Unit = {},
    val onCode: (String) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onStartReject: () -> Unit = {},
    val onReason: (String) -> Unit = {},
    val onReject: () -> Unit = {},
    val onSignWithEimzo: () -> Unit = {},
)

/** Vazifalar tab, first part (FT-14.2): items issued to me waiting for my confirmation (FT-5.3, FT-5.4). */
@Composable
fun AcceptanceRoute(viewModel: AcceptanceViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AcceptanceScreen(
        state,
        AcceptanceActions(
            viewModel::refresh, viewModel::select, viewModel::close, viewModel::startConfirm, viewModel::onCodeChanged,
            viewModel::confirm, viewModel::startReject, viewModel::onReasonChanged, viewModel::reject,
            viewModel::confirmWithEimzo,
        ),
    )
}

@Composable
fun AcceptanceScreen(state: AcceptanceUiState, actions: AcceptanceActions, header: LazyListScope.() -> Unit = {}) {
    val selected = state.selected
    if (selected != null) return Detail(state, selected, actions)

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.s200), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.acc_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = actions.onRefresh) { Text(stringResource(R.string.acc_refresh)) }
            }
            state.lastDone?.let { (p, accepted) ->
                val s = InventarThemeExtras.status
                Surface(shape = RoundedCornerShape(Radius.r12), color = if (accepted) s.successContainer else s.warningContainer, modifier = Modifier.fillMaxWidth().testTag("accDone")) {
                    Text(
                        stringResource(if (accepted) R.string.acc_done_accepted else R.string.acc_done_rejected, p.item.name),
                        color = if (accepted) s.onSuccessContainer else s.onWarningContainer,
                        modifier = Modifier.padding(Spacing.s100),
                    )
                }
            }
            state.error?.let { Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("accError")) }
        }
        // K3.4: other approval types (FT-14.2) sit above the acceptances in the same list.
        header()
        if (state.loading) item { Box(Modifier.fillMaxWidth().padding(Spacing.s300), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (state.pending.isEmpty()) item { Text(stringResource(R.string.acc_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("accEmpty")) }
        items(state.pending, key = { it.issueId }) { p ->
            Surface(
                shape = RoundedCornerShape(Radius.r12),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().clickable { actions.onSelect(p) }.testTag("acc_${p.issueId}"),
            ) {
                Column(Modifier.padding(Spacing.s200)) {
                    Text(p.item.name, style = MaterialTheme.typography.titleSmall)
                    Text(p.item.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.acc_from, p.fromName, Formatters.date(p.issuedAt).orEmpty()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun Detail(state: AcceptanceUiState, p: PendingAcceptance, actions: AcceptanceActions) {
    Column(Modifier.fillMaxSize().padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
        TextButton(onClick = actions.onClose) { Text("← " + stringResource(R.string.action_back)) }
        Text(p.item.name, style = MaterialTheme.typography.headlineSmall)
        Text(p.item.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(listOfNotNull(p.room.building, p.room.name).joinToString(", "), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.acc_from, p.fromName, Formatters.date(p.issuedAt).orEmpty()), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.acc_responsibility_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        when (state.mode) {
            AcceptanceMode.VIEW -> {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    // Two buttons, one tap each (FT-14.2, NFT-4.3).
                    Button(onClick = actions.onStartConfirm, modifier = Modifier.weight(1f).height(48.dp).testTag("accConfirmStart")) { Text(stringResource(R.string.acc_confirm)) }
                    OutlinedButton(onClick = actions.onStartReject, modifier = Modifier.weight(1f).height(48.dp).testTag("accRejectStart")) { Text(stringResource(R.string.acc_reject)) }
                }
                // K5.1 / FT-5.3: "code or ERI" — E-IMZO only when the app is installed.
                if (state.eimzoAvailable) {
                    OutlinedButton(onClick = actions.onSignWithEimzo, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("accEimzo")) {
                        Text(stringResource(R.string.acc_sign_eimzo))
                    }
                }
                state.signOutcome?.let { Text(stringResource(R.string.acc_sign_not_done), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("accSignOutcome")) }
            }
            AcceptanceMode.SIGNING -> Text(stringResource(R.string.acc_signing), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("accSigning"))
            AcceptanceMode.CONFIRM -> {
                state.otp?.let { Text(stringResource(R.string.acc_code_sent, it.sentTo), style = MaterialTheme.typography.bodyMedium) }
                OutlinedTextField(
                    value = state.code,
                    onValueChange = actions.onCode,
                    label = { Text(stringResource(R.string.login_2fa_code)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("accCode"),
                )
                Button(onClick = actions.onConfirm, enabled = state.canConfirm, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("accConfirm")) { Text(stringResource(R.string.acc_confirm)) }
            }
            AcceptanceMode.REJECT -> {
                OutlinedTextField(
                    value = state.reason,
                    onValueChange = actions.onReason,
                    label = { Text(stringResource(R.string.acc_reason)) },
                    modifier = Modifier.fillMaxWidth().testTag("accReason"),
                )
                Button(onClick = actions.onReject, enabled = state.canReject, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("accReject")) { Text(stringResource(R.string.acc_reject)) }
            }
        }
        if (state.busy) CircularProgressIndicator()
        state.error?.let { Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("accError")) }
    }
}

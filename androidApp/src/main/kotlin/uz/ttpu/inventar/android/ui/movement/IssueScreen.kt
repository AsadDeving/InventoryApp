package uz.ttpu.inventar.android.ui.movement

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.scan.AndroidScanner
import uz.ttpu.inventar.android.scan.CameraScanner
import uz.ttpu.inventar.android.scan.HardwareScansEffect
import uz.ttpu.inventar.android.scan.TerminalScanEffect
import uz.ttpu.inventar.android.ui.item.label
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import org.koin.core.parameter.parametersOf
import uz.ttpu.inventar.domain.movement.EmployeeSummary
import uz.ttpu.inventar.domain.movement.MovementKind
import uz.ttpu.inventar.presentation.issue.IssueNotice
import uz.ttpu.inventar.presentation.issue.IssueStep
import uz.ttpu.inventar.presentation.issue.IssueUiState
import uz.ttpu.inventar.presentation.issue.IssueViewModel

data class IssueActions(
    val onBack: () -> Unit = {},
    val onStepBack: () -> Unit = {},
    val onCameraCode: (String) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onPick: (EmployeeSummary) -> Unit = {},
    val onLetter: (String) -> Unit = {},
    val onException: (Boolean) -> Unit = {},
    val onExceptionNote: (String) -> Unit = {},
    val onSend: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onReason: (String) -> Unit = {},
)

/** K3.1 warehouse: issue an item to a department (FT-5.1, FT-5.2). */
@Composable
fun IssueRoute(
    onBack: () -> Unit,
    kind: MovementKind = MovementKind.ISSUE,
    // One ViewModel per kind (key), created with the kind as a Koin parameter.
    viewModel: IssueViewModel = koinViewModel(key = kind.name) { parametersOf(kind) },
    scanner: AndroidScanner = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TerminalScanEffect(scanner)
    HardwareScansEffect(scanner, viewModel::onScan)
    BackHandler(onBack = onBack)
    val camera = ContextCompat.checkSelfPermission(LocalContext.current, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    IssueScreen(
        state = state,
        showCamera = camera,
        actions = IssueActions(
            onBack, viewModel::back, viewModel::onCameraCode, viewModel::onQueryChanged, viewModel::pickRecipient,
            viewModel::onServiceLetterChanged, viewModel::onExceptionChanged, viewModel::onExceptionNoteChanged, viewModel::send, viewModel::next, viewModel::onReasonChanged,
        ),
    )
}

@Composable
fun IssueScreen(state: IssueUiState, actions: IssueActions, showCamera: Boolean = true) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.s75), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = actions.onBack) { Text("← " + stringResource(R.string.action_back)) }
            Text(stringResource(if (state.kind == MovementKind.TRANSFER) R.string.transfer_title else R.string.issue_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
        IssueNoticeBanner(state)

        // What has been chosen so far.
        state.item?.let { Chosen(stringResource(R.string.issue_item), "${it.name} · ${it.inventoryNumber}") }
        state.roomId?.let { Chosen(stringResource(R.string.issue_room), it) }
        state.recipient?.let { Chosen(stringResource(R.string.issue_recipient), listOfNotNull(it.fullName, it.department).joinToString(" · ")) }

        when (state.step) {
            IssueStep.SCAN_ITEM, IssueStep.SCAN_ROOM -> {
                if (showCamera) {
                    CameraScanner(
                        torchOn = false,
                        onCode = actions.onCameraCode,
                        modifier = Modifier.fillMaxWidth().height(220.dp).padding(horizontal = Spacing.s200).clip(RoundedCornerShape(Radius.r12)),
                    )
                }
                Text(
                    stringResource(if (state.step == IssueStep.SCAN_ITEM) R.string.issue_scan_item else R.string.issue_scan_room),
                    modifier = Modifier.padding(horizontal = Spacing.s200).testTag("issueHint"),
                )
                if (state.loading) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                if (state.step == IssueStep.SCAN_ROOM) StepBack(actions.onStepBack)
            }
            IssueStep.PICK_RECIPIENT -> Column(Modifier.padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = actions.onQuery,
                    label = { Text(stringResource(R.string.issue_search_recipient)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("issueQuery"),
                )
                state.employees.forEach { e ->
                    Surface(
                        shape = RoundedCornerShape(Radius.r12),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth().clickable { actions.onPick(e) }.testTag("employee_${e.id}"),
                    ) {
                        Column(Modifier.padding(Spacing.s200)) {
                            Text(e.fullName, style = MaterialTheme.typography.titleSmall)
                            Text(listOfNotNull(e.position, e.department).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                StepBack(actions.onStepBack)
            }
            IssueStep.CONFIRM, IssueStep.SENDING -> Column(Modifier.padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                if (state.kind == MovementKind.TRANSFER) {
                    OutlinedTextField(
                        value = state.reason,
                        onValueChange = actions.onReason,
                        label = { Text(stringResource(R.string.transfer_reason)) },
                        modifier = Modifier.fillMaxWidth().testTag("transferReason"),
                    )
                }
                if (state.kind == MovementKind.ISSUE && !state.isException) {
                    OutlinedTextField(
                        value = state.serviceLetterNumber,
                        onValueChange = actions.onLetter,
                        label = { Text(stringResource(R.string.issue_service_letter)) },
                        singleLine = true,
                        textStyle = InventoryNumberStyle,
                        modifier = Modifier.fillMaxWidth().testTag("issueLetter"),
                    )
                }
                if (state.kind == MovementKind.ISSUE) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.issue_exception), modifier = Modifier.weight(1f))
                    Switch(checked = state.isException, onCheckedChange = actions.onException, modifier = Modifier.testTag("issueException"))
                }
                if (state.kind == MovementKind.ISSUE && state.isException) {
                    OutlinedTextField(
                        value = state.exceptionNote,
                        onValueChange = actions.onExceptionNote,
                        label = { Text(stringResource(R.string.issue_exception_note)) },
                        modifier = Modifier.fillMaxWidth().testTag("issueExceptionNote"),
                    )
                }
                state.error?.let { Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("issueError")) }
                Button(onClick = actions.onSend, enabled = state.canSend, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("issueSend")) {
                    if (state.step == IssueStep.SENDING) CircularProgressIndicator(Modifier.height(20.dp)) else Text(stringResource(if (state.kind == MovementKind.TRANSFER) R.string.transfer_send else R.string.issue_send))
                }
                Text(stringResource(if (state.kind == MovementKind.TRANSFER) R.string.transfer_note else R.string.issue_in_transit_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                StepBack(actions.onStepBack)
            }
            IssueStep.DONE -> Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s200)) {
                Text(stringResource(if (state.kind == MovementKind.TRANSFER) R.string.transfer_done else R.string.issue_done), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("issueDone"))
                Button(onClick = actions.onNext, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.issue_next)) }
            }
        }
    }
}

@Composable
private fun Chosen(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.s200)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.35f))
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(0.65f))
    }
}

@Composable
private fun StepBack(onStepBack: () -> Unit) {
    TextButton(onClick = onStepBack, modifier = Modifier.padding(horizontal = Spacing.s100)) { Text(stringResource(R.string.issue_step_back)) }
}

@Composable
private fun IssueNoticeBanner(state: IssueUiState) {
    val n = state.notice ?: return
    val text = when (n) {
        is IssueNotice.NotInWarehouse -> stringResource(
            if (state.kind == MovementKind.TRANSFER) R.string.transfer_not_in_use else R.string.issue_not_in_warehouse,
            stringResource(n.status.label()),
        )
        IssueNotice.ExpectedItem -> stringResource(R.string.issue_expected_item)
        IssueNotice.ExpectedRoom -> stringResource(R.string.issue_expected_room)
        IssueNotice.Foreign -> stringResource(R.string.label_foreign)
    }
    Surface(
        shape = RoundedCornerShape(Radius.r12),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s200).testTag("issueNotice").semantics { liveRegion = LiveRegionMode.Assertive },
    ) { Text(text, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(Spacing.s100)) }
}

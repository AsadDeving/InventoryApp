package uz.ttpu.inventar.android.ui.movement

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.scan.AndroidScanner
import uz.ttpu.inventar.android.scan.CameraScanner
import uz.ttpu.inventar.android.scan.HardwareScansEffect
import uz.ttpu.inventar.android.scan.TerminalScanEffect
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarDetailTopBar
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.item.label
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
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

/** K3.1/K3.2 warehouse issue & transfer application (`Mobile / Ko'chirish arizasi` Figma 66:5450). */
@Composable
fun IssueRoute(
    onBack: () -> Unit,
    kind: MovementKind = MovementKind.ISSUE,
    initialItemId: String? = null,
    viewModel: IssueViewModel = koinViewModel(key = "${kind.name}-${initialItemId.orEmpty()}") { parametersOf(kind) },
    scanner: AndroidScanner = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(initialItemId) {
        if (initialItemId != null) viewModel.preloadItem(initialItemId)
    }
    TerminalScanEffect(scanner)
    HardwareScansEffect(scanner, viewModel::onScan)
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var camera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { camera = it }
    LaunchedEffect(Unit) {
        if (!camera) cameraPermission.launch(Manifest.permission.CAMERA)
    }
    IssueScreen(
        state = state,
        showCamera = camera,
        actions = IssueActions(
            onBack = onBack,
            onStepBack = viewModel::back,
            onCameraCode = viewModel::onCameraCode,
            onQuery = viewModel::onQueryChanged,
            onPick = viewModel::pickRecipient,
            onLetter = viewModel::onServiceLetterChanged,
            onException = viewModel::onExceptionChanged,
            onExceptionNote = viewModel::onExceptionNoteChanged,
            onSend = viewModel::send,
            onNext = viewModel::next,
            onReason = viewModel::onReasonChanged,
        ),
    )
}

@Composable
fun IssueScreen(state: IssueUiState, actions: IssueActions, showCamera: Boolean = true) {
    val s = InventarThemeExtras.status
    val titleRes = if (state.kind == MovementKind.TRANSFER) R.string.transfer_title_figma else R.string.issue_title

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val stepNumber = when (state.step) {
            IssueStep.SCAN_ITEM -> 1
            IssueStep.SCAN_ROOM -> 2
            IssueStep.PICK_RECIPIENT -> 3
            IssueStep.CONFIRM, IssueStep.SENDING -> 4
            IssueStep.DONE -> null
        }
        InventarDetailTopBar(
            title = stringResource(titleRes),
            subtitle = stepNumber?.let { stringResource(R.string.transfer_step_progress, it, 4) },
            onBack = actions.onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.s250, vertical = Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
        ) {
            IssueNoticeBanner(state)

            // Selected Asset Summary Card (Figma 66:5450)
            state.item?.let { item ->
                InventarCard(
                    modifier = Modifier.fillMaxWidth(),
                    radius = Radius.r16,
                    contentPadding = PaddingValues(Spacing.s200),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(s.successContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = s.onSuccessContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s25),
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = listOfNotNull(item.inventoryNumber, item.roomName).joinToString(" · "),
                                style = InventoryNumberStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (state.roomId != null || state.recipient != null) {
                InventarCard(
                    modifier = Modifier.fillMaxWidth(),
                    radius = Radius.r12,
                    contentPadding = PaddingValues(Spacing.s200),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                        state.roomId?.let { room ->
                            Chosen(stringResource(R.string.transfer_new_room), room)
                        }
                        state.recipient?.let { rec ->
                            Chosen(stringResource(R.string.transfer_new_mjsh), listOfNotNull(rec.fullName, rec.department).joinToString(" · "))
                            Text(
                                text = stringResource(R.string.transfer_mjsh_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            when (state.step) {
                IssueStep.SCAN_ITEM, IssueStep.SCAN_ROOM -> {
                    if (showCamera) {
                        CameraScanner(
                            torchOn = false,
                            onCode = actions.onCameraCode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(Radius.r12)),
                        )
                    }
                    InventarCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(if (state.step == IssueStep.SCAN_ITEM) R.string.issue_scan_item else R.string.issue_scan_room),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("issueHint"),
                        )
                    }
                    if (state.loading) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    if (state.step == IssueStep.SCAN_ROOM) {
                        StepBack(actions.onStepBack)
                    }
                }
                IssueStep.PICK_RECIPIENT -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    Text(
                        text = stringResource(R.string.transfer_new_mjsh),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = actions.onQuery,
                        label = { Text(stringResource(R.string.issue_search_recipient)) },
                        singleLine = true,
                        shape = RoundedCornerShape(Radius.r8),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("issueQuery"),
                    )
                    Text(
                        text = stringResource(R.string.transfer_mjsh_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.employees.forEach { e ->
                        InventarCard(
                            onClick = { actions.onPick(e) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("employee_${e.id}"),
                            radius = Radius.r12,
                            contentPadding = PaddingValues(Spacing.s200),
                        ) {
                            Text(e.fullName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                text = listOfNotNull(e.position, e.department).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    StepBack(actions.onStepBack)
                }
                IssueStep.CONFIRM, IssueStep.SENDING -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    if (state.kind == MovementKind.TRANSFER) {
                        OutlinedTextField(
                            value = state.reason,
                            onValueChange = actions.onReason,
                            label = { Text(stringResource(R.string.transfer_reason)) },
                            shape = RoundedCornerShape(Radius.r8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transferReason"),
                        )
                    }
                    if (state.kind == MovementKind.ISSUE && !state.isException) {
                        OutlinedTextField(
                            value = state.serviceLetterNumber,
                            onValueChange = actions.onLetter,
                            label = { Text(stringResource(R.string.issue_service_letter)) },
                            singleLine = true,
                            textStyle = InventoryNumberStyle,
                            shape = RoundedCornerShape(Radius.r8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("issueLetter"),
                        )
                    }
                    if (state.kind == MovementKind.ISSUE) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.issue_exception), modifier = Modifier.weight(1f))
                            Switch(
                                checked = state.isException,
                                onCheckedChange = actions.onException,
                                modifier = Modifier.testTag("issueException"),
                            )
                        }
                    }
                    if (state.kind == MovementKind.ISSUE && state.isException) {
                        OutlinedTextField(
                            value = state.exceptionNote,
                            onValueChange = actions.onExceptionNote,
                            label = { Text(stringResource(R.string.issue_exception_note)) },
                            shape = RoundedCornerShape(Radius.r8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("issueExceptionNote"),
                        )
                    }

                    // Amber inter-department notice card (Figma 66:5450)
                    Surface(
                        color = s.warningContainer,
                        contentColor = s.onWarningContainer,
                        border = BorderStroke(1.dp, s.warningBorder),
                        shape = RoundedCornerShape(Radius.r12),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(Spacing.s100),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_warning),
                                contentDescription = null,
                                tint = s.onWarningContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(if (state.kind == MovementKind.TRANSFER) R.string.transfer_dept_notice else R.string.issue_in_transit_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = s.onWarningContainer,
                            )
                        }
                    }

                    state.error?.let {
                        Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("issueError"))
                    }
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    InventarPrimaryButton(
                        text = stringResource(if (state.kind == MovementKind.TRANSFER) R.string.transfer_submit else R.string.issue_send),
                        onClick = actions.onSend,
                        enabled = state.canSend,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("issueSend"),
                    )
                    StepBack(actions.onStepBack)
                }
                IssueStep.DONE -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.s200)) {
                    InventarCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("issueDone"),
                        containerColor = s.successContainer,
                        borderColor = s.successBorder,
                    ) {
                        Text(
                            text = stringResource(if (state.kind == MovementKind.TRANSFER) R.string.transfer_done else R.string.issue_done),
                            style = MaterialTheme.typography.titleMedium,
                            color = s.onSuccessContainer,
                        )
                    }
                    InventarPrimaryButton(
                        text = stringResource(R.string.issue_next),
                        onClick = actions.onNext,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Chosen(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.35f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.65f),
        )
    }
}

@Composable
private fun StepBack(onStepBack: () -> Unit) {
    TextButton(onClick = onStepBack) {
        Text(stringResource(R.string.issue_step_back))
    }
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
        modifier = Modifier
            .fillMaxWidth()
            .testTag("issueNotice")
            .semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Text(text, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(Spacing.s100))
    }
}

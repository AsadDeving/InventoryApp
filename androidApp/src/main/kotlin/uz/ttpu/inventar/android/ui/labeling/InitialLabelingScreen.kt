package uz.ttpu.inventar.android.ui.labeling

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.presentation.labeling.InitialLabelingUiState
import uz.ttpu.inventar.presentation.labeling.InitialLabelingViewModel
import uz.ttpu.inventar.presentation.labeling.LabelingNotice
import uz.ttpu.inventar.presentation.labeling.LabelingStep

data class InitialLabelingActions(
    val onBack: () -> Unit = {},
    val onCameraCode: (String) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onSearchEverywhere: () -> Unit = {},
    val onLink: (ItemSummary) -> Unit = {},
    val onExtra: (String) -> Unit = {},
    val onCancelLabel: () -> Unit = {},
    val onUndo: (String) -> Unit = {},
    val onReview: () -> Unit = {},
    val onBackToScan: () -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onNextRoom: () -> Unit = {},
    val onDiscardRoom: () -> Unit = {},
)

/** K2.4 initial labeling (FT-1.5, TZ §12.2): room → labels → review → send. */
@Composable
fun InitialLabelingRoute(
    onBack: () -> Unit,
    viewModel: InitialLabelingViewModel = koinViewModel(),
    scanner: AndroidScanner = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TerminalScanEffect(scanner)
    HardwareScansEffect(scanner, viewModel::onScan)
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val cameraAllowed = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    InitialLabelingScreen(
        state = state,
        showCamera = cameraAllowed,
        actions = InitialLabelingActions(
            onBack = onBack,
            onCameraCode = viewModel::onCameraCode,
            onQuery = viewModel::onQueryChanged,
            onSearchEverywhere = viewModel::searchEverywhere,
            onLink = viewModel::link,
            onExtra = viewModel::markExtra,
            onCancelLabel = viewModel::cancelPendingLabel,
            onUndo = viewModel::undo,
            onReview = viewModel::review,
            onBackToScan = viewModel::backToScanning,
            onSubmit = viewModel::submit,
            onNextRoom = viewModel::startNextRoom,
            onDiscardRoom = viewModel::discardRoom,
        ),
    )
}

@Composable
fun InitialLabelingScreen(state: InitialLabelingUiState, actions: InitialLabelingActions, showCamera: Boolean = true) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.s75), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = actions.onBack) { Text("← " + stringResource(R.string.action_back)) }
            Column(Modifier.weight(1f)) {
                Text(state.room?.let { listOfNotNull(it.building, it.name).joinToString(", ") } ?: stringResource(R.string.il_title), style = MaterialTheme.typography.titleMedium)
                if (state.room != null) {
                    Text(stringResource(R.string.il_progress, state.linkedCount, state.expectedCount), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("ilProgress"))
                }
            }
        }
        Notice(state)
        state.error?.let { Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = Spacing.s200).testTag("ilError")) }

        when (state.step) {
            LabelingStep.SCAN_ROOM -> ScanStep(stringResource(R.string.il_scan_room), showCamera, actions.onCameraCode)
            LabelingStep.LOADING_ROOM, LabelingStep.SUBMITTING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            LabelingStep.SCAN_LABEL -> {
                ScanStep(stringResource(R.string.il_scan_label), showCamera, actions.onCameraCode)
                Button(onClick = actions.onReview, modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s200).testTag("ilFinishRoom")) {
                    Text(stringResource(R.string.il_finish_room))
                }
                TextButton(onClick = actions.onDiscardRoom, modifier = Modifier.padding(horizontal = Spacing.s200).testTag("ilDiscard")) {
                    Text(stringResource(R.string.il_discard_room), color = MaterialTheme.colorScheme.error)
                }
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.s200)) { linkedRows(state, actions.onUndo) }
            }
            LabelingStep.LINK_LABEL -> LinkStep(state, actions)
            LabelingStep.REVIEW -> ReviewStep(state, actions)
            LabelingStep.DONE -> Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s200)) {
                val a = state.accepted
                Text(stringResource(R.string.il_done, a?.linked ?: 0, a?.extras ?: 0, a?.missing ?: 0), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("ilDone"))
                Button(onClick = actions.onNextRoom, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.il_next_room)) }
            }
        }
    }
}

@Composable
private fun ScanStep(hint: String, showCamera: Boolean, onCameraCode: (String) -> Unit) {
    if (showCamera) {
        CameraScanner(
            torchOn = false,
            onCode = onCameraCode,
            modifier = Modifier.fillMaxWidth().height(220.dp).padding(horizontal = Spacing.s200).clip(RoundedCornerShape(Radius.r12)),
        )
    }
    Text(hint, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Spacing.s200).testTag("ilHint"))
}

@Composable
private fun LinkStep(state: InitialLabelingUiState, actions: InitialLabelingActions) {
    var extra by rememberSaveable(state.pendingLabel) { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
        item {
            Text(stringResource(R.string.il_label, state.pendingLabel.orEmpty()), style = InventoryNumberStyle, modifier = Modifier.testTag("ilPendingLabel"))
            OutlinedTextField(
                value = state.query,
                onValueChange = actions.onQuery,
                label = { Text(stringResource(R.string.il_search)) },
                singleLine = true,
                textStyle = InventoryNumberStyle,
                modifier = Modifier.fillMaxWidth().testTag("ilSearch"),
            )
            if (state.query.isNotBlank()) {
                TextButton(onClick = actions.onSearchEverywhere, enabled = !state.searchingServer) { Text(stringResource(R.string.il_search_everywhere)) }
            }
        }
        if (state.candidates.isEmpty()) item { Text(stringResource(R.string.il_no_candidates), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(state.candidates, key = { it.id }) { item ->
            Surface(
                shape = RoundedCornerShape(Radius.r12),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().clickable { actions.onLink(item) }.testTag("ilCandidate_${item.id}"),
            ) {
                Column(Modifier.padding(Spacing.s200)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Text(listOfNotNull(item.inventoryNumber, item.serialNumber, item.roomName).joinToString(" · "), style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            OutlinedTextField(
                value = extra,
                onValueChange = { extra = it },
                label = { Text(stringResource(R.string.il_extra_label)) },
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.s200).testTag("ilExtra"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s100), modifier = Modifier.padding(top = Spacing.s75)) {
                OutlinedButton(onClick = { actions.onExtra(extra) }, enabled = extra.isNotBlank(), modifier = Modifier.testTag("ilMarkExtra")) {
                    Text(stringResource(R.string.il_mark_extra))
                }
                TextButton(onClick = actions.onCancelLabel) { Text(stringResource(R.string.il_cancel)) }
            }
        }
    }
}

@Composable
private fun ReviewStep(state: InitialLabelingUiState, actions: InitialLabelingActions) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
        item { Text(stringResource(R.string.il_review_linked, state.links.size), style = MaterialTheme.typography.titleSmall) }
        linkedRows(state, actions.onUndo)
        item { Text(stringResource(R.string.il_review_extras, state.extras.size), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.s200)) }
        items(state.extras, key = { "x" + it.labelId }) { x -> Text("${x.labelId} · ${x.description}", style = MaterialTheme.typography.bodyMedium) }
        item { Text(stringResource(R.string.il_review_missing, state.missing.size), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = Spacing.s200).testTag("ilMissing")) }
        items(state.missing, key = { "m" + it.id }) { m -> Text("${m.inventoryNumber} · ${m.name}", style = MaterialTheme.typography.bodyMedium) }
        item {
            Column(Modifier.padding(vertical = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                Button(onClick = actions.onSubmit, modifier = Modifier.fillMaxWidth().testTag("ilSubmit")) { Text(stringResource(R.string.il_submit)) }
                OutlinedButton(onClick = actions.onBackToScan, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.il_back_to_scan)) }
            }
        }
    }
}

private fun LazyListScope.linkedRows(state: InitialLabelingUiState, onUndo: (String) -> Unit) {
    items(state.links.asReversed(), key = { "l" + it.first }) { (label, item) ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyMedium)
                Text("$label → ${item.inventoryNumber}", style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { onUndo(label) }) { Text(stringResource(R.string.il_undo)) }
        }
    }
}

@Composable
private fun Notice(state: InitialLabelingUiState) {
    val n = state.notice ?: return
    val status = InventarThemeExtras.status
    val good = n is LabelingNotice.Linked || n is LabelingNotice.DraftRestored
    val text = when (n) {
        is LabelingNotice.Linked -> stringResource(R.string.il_notice_linked, n.item.inventoryNumber)
        is LabelingNotice.ItemAlreadyLinked -> stringResource(R.string.il_notice_item_linked, n.toLabel)
        is LabelingNotice.LabelAlreadyUsed -> stringResource(R.string.il_notice_label_used, n.labelId)
        LabelingNotice.NotARoom -> stringResource(R.string.il_notice_not_room)
        LabelingNotice.NotALabel -> stringResource(R.string.il_notice_not_label)
        LabelingNotice.Foreign -> stringResource(R.string.il_notice_foreign)
        LabelingNotice.DraftRestored -> stringResource(R.string.il_notice_restored)
    }
    Surface(
        shape = RoundedCornerShape(Radius.r12),
        color = if (good) status.successContainer else MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s200).testTag("ilNotice").semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Text(
            text,
            color = if (good) status.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(Spacing.s100),
        )
    }
}

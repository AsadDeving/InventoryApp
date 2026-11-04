package uz.ttpu.inventar.android.ui.counting

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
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
import uz.ttpu.inventar.android.scan.hidKeyCapture
import uz.ttpu.inventar.android.ui.item.label
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.counting.CountEntry
import uz.ttpu.inventar.domain.counting.CountMark
import uz.ttpu.inventar.domain.counting.CountingSession
import uz.ttpu.inventar.domain.counting.ExpectedItem
import uz.ttpu.inventar.domain.counting.RoomLine
import uz.ttpu.inventar.domain.counting.RoomProgress
import uz.ttpu.inventar.domain.counting.RoomSheet
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.presentation.counting.CountScanResult
import uz.ttpu.inventar.presentation.counting.CountingStep
import uz.ttpu.inventar.presentation.counting.CountingUiState
import uz.ttpu.inventar.presentation.counting.CountingViewModel
import uz.ttpu.inventar.domain.sync.RejectedWrite
import uz.ttpu.inventar.domain.label.LabelContent
import uz.ttpu.inventar.android.ui.label.ReprintSheet
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream

data class CountingActions(
    val onRefresh: () -> Unit = {},
    val onOpenSession: (CountingSession) -> Unit = {},
    val onBack: () -> Unit = {},
    val onOpenRoom: (String) -> Unit = {},
    val onCameraCode: (String) -> Unit = {},
    val onNumberQuery: (String) -> Unit = {},
    val onChooseNumber: (ExpectedItem) -> Unit = {},
    val onEdit: (CountEntry) -> Unit = {},
    val onCondition: (TechCondition) -> Unit = {},
    val onComment: (String) -> Unit = {},
    val onTakePhoto: () -> Unit = {},
    val onSaveEditor: () -> Unit = {},
    val onCloseEditor: () -> Unit = {},
    val onAskFinish: () -> Unit = {},
    val onCancelFinish: () -> Unit = {},
    val onFinish: () -> Unit = {},
    val onDownloadAgain: () -> Unit = {},
    val onSyncNow: () -> Unit = {},
    val onRetryRejected: (RejectedWrite) -> Unit = {},
    val onDiscardRejected: (RejectedWrite) -> Unit = {},
    val onOpenConflicts: () -> Unit = {},
    val onReprint: (LabelContent) -> Unit = {},
)

/** K4.2 counting tab (Figma 15:1114 "Xona sanog'i"). Works offline after the package download. */
@Composable
fun CountingRoute(
    openSessionId: String? = null,
    onSessionOpened: () -> Unit = {},
    viewModel: CountingViewModel = koinViewModel(),
    scanner: AndroidScanner = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TerminalScanEffect(scanner)
    HardwareScansEffect(scanner, viewModel::onHardwareScan)
    // K4.4: "session opened" notification (FT-13.9) opens that session.
    LaunchedEffect(openSessionId) {
        if (openSessionId != null) {
            viewModel.openSessionById(openSessionId)
            onSessionOpened()
        }
    }
    BackHandler(enabled = state.step != CountingStep.SESSIONS, onBack = viewModel::back)
    val context = LocalContext.current
    val cameraAllowed = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        viewModel.onPhoto(bmp?.let { ByteArrayOutputStream().apply { it.compress(Bitmap.CompressFormat.JPEG, 85, this) }.toByteArray() })
    }
    var conflictsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var reprint by androidx.compose.runtime.remember { mutableStateOf<LabelContent?>(null) }
    reprint?.let { ReprintSheet(it, onClose = { reprint = null }) }
    conflictsFor?.let { id ->
        BackHandler { conflictsFor = null }
        ConflictsRoute(sessionId = id, onBack = { conflictsFor = null })
        return
    }
    Box(Modifier.fillMaxSize().hidKeyCapture { scanner.submit(it, ScanSource.HID) }) {
        CountingScreen(
            state,
            cameraAllowed,
            CountingActions(
                viewModel::refreshSessions, viewModel::openSession, viewModel::back, viewModel::openRoom, viewModel::onCameraCode,
                viewModel::onNumberQuery, viewModel::chooseByNumber, viewModel::edit, viewModel::onCondition, viewModel::onComment,
                { photo.launch(null) }, viewModel::saveEditor, viewModel::closeEditor, viewModel::askFinishRoom,
                viewModel::cancelFinishRoom, viewModel::finishRoom, viewModel::downloadAgain,
                viewModel::syncNow, viewModel::retryRejected, viewModel::discardRejected,
                { conflictsFor = state.session?.id },
                { reprint = it },
            ),
        )
    }
}

@Composable
fun CountingScreen(state: CountingUiState, cameraAllowed: Boolean, actions: CountingActions) {
    Column(Modifier.fillMaxSize()) {
        PendingBadge(state, actions)
        when (state.step) {
            CountingStep.SESSIONS -> Sessions(state, actions)
            CountingStep.ROOMS -> Rooms(state, cameraAllowed, actions)
            CountingStep.ROOM -> state.sheet?.let { Room(state, it, cameraAllowed, actions) }
                ?: Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
    state.editor?.let { Editor(state, actions) }
    if (state.confirmFinish) {
        AlertDialog(
            onDismissRequest = actions.onCancelFinish,
            title = { Text(stringResource(R.string.count_finish_title)) },
            text = { Text(pluralStringResource(R.plurals.count_finish_missing, state.missingInRoom, state.missingInRoom)) },
            confirmButton = { Button(onClick = actions.onFinish, modifier = Modifier.testTag("countFinishConfirm")) { Text(stringResource(R.string.count_finish)) } },
            dismissButton = { TextButton(onClick = actions.onCancelFinish) { Text(stringResource(R.string.action_back)) } },
        )
    }
}

/** K4.3 / FT-14.5: "N ta yuborilishi kutilmoqda" + send now; refused writes with retry / discard. */
@Composable
private fun PendingBadge(state: CountingUiState, actions: CountingActions) {
    val s = InventarThemeExtras.status
    if (state.pendingUploads > 0) {
        Surface(color = s.infoContainer, modifier = Modifier.fillMaxWidth().testTag("pendingBadge")) {
            Row(Modifier.padding(horizontal = Spacing.s200), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    pluralStringResource(R.plurals.sync_pending, state.pendingUploads.toInt(), state.pendingUploads.toInt()),
                    color = s.onInfoContainer,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                )
                if (state.syncing) CircularProgressIndicator(Modifier.height(16.dp))
                else TextButton(onClick = actions.onSyncNow, modifier = Modifier.testTag("syncNow")) { Text(stringResource(R.string.sync_now)) }
            }
        }
    }
    if (state.conflictsSent > 0) {
        Text(
            pluralStringResource(R.plurals.sync_conflicts_sent, state.conflictsSent, state.conflictsSent),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s200, vertical = Spacing.s50),
        )
    }
    state.rejected.forEach { w ->
        Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().testTag("rejected_${w.clientId}")) {
            Row(Modifier.padding(horizontal = Spacing.s200), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.sync_rejected, w.message.orEmpty()),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { actions.onRetryRejected(w) }) { Text(stringResource(R.string.card_retry)) }
                TextButton(onClick = { actions.onDiscardRejected(w) }) { Text(stringResource(R.string.sync_discard)) }
            }
        }
    }
}

@Composable
private fun Sessions(state: CountingUiState, actions: CountingActions) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = Spacing.s200), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.count_sessions), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = actions.onRefresh) { Text(stringResource(R.string.acc_refresh)) }
            }
            Text(stringResource(R.string.count_download_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            state.error?.let { Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("countError")) }
        }
        if (state.loading) item { Box(Modifier.fillMaxWidth().padding(Spacing.s300), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (state.sessions.isEmpty()) item { Text(stringResource(R.string.count_no_sessions), modifier = Modifier.testTag("countEmpty")) }
        items(state.sessions, key = { it.id }) { s ->
            Surface(
                shape = RoundedCornerShape(Radius.r12),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().clickable(enabled = state.downloadingId == null) { actions.onOpenSession(s) }.testTag("session_${s.id}"),
            ) {
                Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Text(s.name, style = MaterialTheme.typography.titleSmall)
                    Text("${Formatters.date(s.startsOn)} – ${Formatters.date(s.endsOn)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        stringResource(if (s.downloaded) R.string.count_downloaded else R.string.count_tap_to_download),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (state.downloadingId == s.id) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("downloading"))
                }
            }
        }
    }
}

@Composable
private fun Rooms(state: CountingUiState, cameraAllowed: Boolean, actions: CountingActions) {
    Column(Modifier.fillMaxSize().padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = actions.onBack) { Text("← " + stringResource(R.string.action_back)) }
            Text(state.session?.name.orEmpty(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = actions.onDownloadAgain) { Text(stringResource(R.string.count_update_list)) }
        }
        // FT-9.7: only the chair resolves conflicts.
        if (state.session?.isChair == true) {
            OutlinedButton(onClick = actions.onOpenConflicts, modifier = Modifier.fillMaxWidth().testTag("openConflicts")) {
                Text(stringResource(R.string.conflicts_title))
            }
        }
        Text(stringResource(R.string.count_scan_room), style = MaterialTheme.typography.bodyMedium)
        if (cameraAllowed) {
            CameraScanner(torchOn = false, onCode = actions.onCameraCode, modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(Radius.r12)))
        }
        ScanBanner(state.lastScan)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
            items(state.rooms, key = { it.id }) { r -> RoomRow(r) { actions.onOpenRoom(r.id) } }
        }
    }
}

@Composable
private fun RoomRow(r: RoomProgress, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(Radius.r12), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("room_${r.id}")) {
        Row(Modifier.padding(Spacing.s200), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(listOfNotNull(r.building, r.name).joinToString(", "), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.count_progress, r.found, r.expected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (r.finished) Text("✓ " + stringResource(R.string.count_room_done), color = InventarThemeExtras.status.onSuccessContainer, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Room(state: CountingUiState, sheet: RoomSheet, cameraAllowed: Boolean, actions: CountingActions) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = actions.onBack) { Text("← " + stringResource(R.string.action_back)) }
                Column(Modifier.weight(1f)) {
                    Text(listOfNotNull(sheet.room.building, sheet.room.name).joinToString(", "), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.count_progress, sheet.room.found, sheet.room.expected),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("roomProgress"),
                    )
                }
            }
            if (cameraAllowed) {
                CameraScanner(torchOn = false, onCode = actions.onCameraCode, modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(Radius.r12)))
            }
            ScanBanner(state.lastScan)
            // FT-9.6: no readable label → find by inventory or serial number.
            OutlinedTextField(
                value = state.numberQuery,
                onValueChange = actions.onNumberQuery,
                label = { Text(stringResource(R.string.scan_manual_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("countNumber"),
            )
            state.numberMatches.forEach { m ->
                TextButton(onClick = { actions.onChooseNumber(m) }, modifier = Modifier.testTag("match_${m.itemId}")) {
                    Text("${m.name} · ${m.inventoryNumber}")
                }
            }
        }
        items(sheet.lines, key = { "l_" + it.item.itemId }) { line -> ExpectedRow(line, actions) }
        if (sheet.extras.isNotEmpty()) {
            item { Text(stringResource(R.string.count_extras), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.s100)) }
            items(sheet.extras, key = { "x_" + it.itemKey }) { e -> ExtraRow(e) { actions.onEdit(e) } }
        }
        item {
            Button(
                onClick = actions.onAskFinish,
                enabled = !sheet.room.finished,
                modifier = Modifier.fillMaxWidth().height(48.dp).padding(bottom = Spacing.s50).testTag("countFinish"),
            ) { Text(stringResource(if (sheet.room.finished) R.string.count_room_done else R.string.count_finish)) }
        }
    }
}

@Composable
private fun ScanBanner(result: CountScanResult?) {
    result ?: return
    val s = InventarThemeExtras.status
    val (bg, fg, text) = when (result) {
        is CountScanResult.Marked -> when (result.mark) {
            CountMark.EXPECTED -> Triple(s.successContainer, s.onSuccessContainer, "✓ " + result.title)
            CountMark.OTHER_ROOM -> Triple(s.warningContainer, s.onWarningContainer, stringResource(R.string.count_other_room, result.title))
            CountMark.UNKNOWN -> Triple(s.warningContainer, s.onWarningContainer, stringResource(R.string.count_unknown, result.title))
        }
        is CountScanResult.Duplicate -> Triple(s.warningContainer, s.onWarningContainer, stringResource(R.string.count_duplicate, result.title))
        CountScanResult.Foreign -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, stringResource(R.string.scan_rejected))
        CountScanResult.ScanRoomFirst -> Triple(s.warningContainer, s.onWarningContainer, stringResource(R.string.count_scan_room_first))
    }
    Surface(
        shape = RoundedCornerShape(Radius.r12),
        color = bg,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("countBanner"),
    ) { Text(text, color = fg, modifier = Modifier.padding(Spacing.s100)) }
}

@Composable
private fun ExpectedRow(line: RoomLine, actions: CountingActions) {
    val entry = line.entry
    Surface(
        shape = RoundedCornerShape(Radius.r12),
        color = if (entry != null) InventarThemeExtras.status.successContainer else MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().clickable(enabled = entry != null) { entry?.let(actions.onEdit) }.testTag("line_${line.item.itemId}"),
    ) {
        Row(Modifier.padding(Spacing.s100), verticalAlignment = Alignment.CenterVertically) {
            Text(if (entry != null) "✓" else "○", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = Spacing.s100))
            Column(Modifier.weight(1f)) {
                Text(line.item.name, style = MaterialTheme.typography.bodyMedium)
                Text(line.item.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            entry?.let { Text(stringResource(it.condition.label()), style = MaterialTheme.typography.labelSmall) }
        }
    }
}

@Composable
private fun ExtraRow(e: CountEntry, onClick: () -> Unit) {
    val s = InventarThemeExtras.status
    Surface(shape = RoundedCornerShape(Radius.r12), color = s.warningContainer, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("extra_${e.itemKey}")) {
        Column(Modifier.padding(Spacing.s100)) {
            Text(e.title, color = s.onWarningContainer, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(if (e.mark == CountMark.OTHER_ROOM) R.string.count_mark_other_room else R.string.count_mark_unknown) +
                    (e.inventoryNumber?.let { " · $it" } ?: ""),
                color = s.onWarningContainer,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Editor(state: CountingUiState, actions: CountingActions) {
    val e = state.editor ?: return
    ModalBottomSheet(onDismissRequest = actions.onCloseEditor) {
        Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
            Text(e.title, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.count_condition), style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                TechCondition.entries.forEach { c ->
                    FilterChip(selected = e.condition == c, onClick = { actions.onCondition(c) }, label = { Text(stringResource(c.label())) }, modifier = Modifier.testTag("cond_${c.name}"))
                }
            }
            OutlinedTextField(value = e.comment, onValueChange = actions.onComment, label = { Text(stringResource(R.string.count_comment)) }, modifier = Modifier.fillMaxWidth().testTag("countComment"))
            OutlinedButton(onClick = actions.onTakePhoto) { Text(stringResource(if (e.photo != null) R.string.fault_photo_added else R.string.fault_add_photo)) }
            // K5.2 / FT-9.6: damaged label → reprint with the same ID (only for items on the list).
            if (e.mark != CountMark.UNKNOWN) {
                val line = state.sheet?.lines?.firstOrNull { it.item.itemId == e.itemKey }?.item
                val inv = line?.inventoryNumber ?: state.sheet?.extras?.firstOrNull { it.itemKey == e.itemKey }?.inventoryNumber.orEmpty()
                OutlinedButton(onClick = { actions.onReprint(LabelContent(e.itemKey, inv, e.title)) }, modifier = Modifier.testTag("countReprint")) {
                    Text(stringResource(R.string.reprint_title))
                }
            }
            Button(onClick = actions.onSaveEditor, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("countSave")) { Text(stringResource(R.string.count_save)) }
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun RoomPreview() {
    val item = ExpectedItem("A1", "R1", "Monitor Dell", "TTPU-AV-1", null, AccountStatus.IN_USE)
    val sheet = RoomSheet(
        RoomProgress("R1", "105-xona", "B blok", 2, 1, false),
        listOf(RoomLine(item, CountEntry("A1", "R1", CountMark.EXPECTED, TechCondition.GOOD, null, false, item.name, item.inventoryNumber)), RoomLine(item.copy(itemId = "A2", name = "Printer"), null)),
        listOf(CountEntry("code:X", "R1", CountMark.UNKNOWN, TechCondition.GOOD, null, false, "X", null)),
    )
    InventarTheme {
        CountingScreen(CountingUiState(step = CountingStep.ROOM, sheet = sheet, pendingUploads = 3, lastScan = CountScanResult.Marked(CountMark.EXPECTED, "Monitor Dell", null)), false, CountingActions())
    }
}

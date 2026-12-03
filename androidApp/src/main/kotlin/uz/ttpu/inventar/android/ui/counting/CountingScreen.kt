package uz.ttpu.inventar.android.ui.counting

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarDetailTopBar
import uz.ttpu.inventar.android.ui.components.InventarPillBadge
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarSecondaryButton
import uz.ttpu.inventar.android.ui.components.InventarSegmentTabs
import uz.ttpu.inventar.android.ui.components.InventarTopBar
import uz.ttpu.inventar.android.ui.components.SegmentTabItem
import uz.ttpu.inventar.android.ui.item.label
import uz.ttpu.inventar.android.ui.label.ReprintSheet
import uz.ttpu.inventar.android.ui.text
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
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.label.LabelContent
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.domain.sync.RejectedWrite
import uz.ttpu.inventar.presentation.counting.CountScanResult
import uz.ttpu.inventar.presentation.counting.CountingStep
import uz.ttpu.inventar.presentation.counting.CountingUiState
import uz.ttpu.inventar.presentation.counting.CountingViewModel
import java.io.ByteArrayOutputStream

private enum class RoomFilterTab { ALL, MISSING, FOUND, OTHER }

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

/** K4.2 counting tab (Figma 15:1114 "Xona sanog'i" & Figma 66:5502 "Sanoq yakuni"). Works offline after the package download. */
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
    LaunchedEffect(openSessionId) {
        if (openSessionId != null) {
            viewModel.openSessionById(openSessionId)
            onSessionOpened()
        }
    }
    BackHandler(enabled = state.step != CountingStep.SESSIONS, onBack = viewModel::back)
    val context = LocalContext.current
    var cameraAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraAllowed = it }
    LaunchedEffect(state.step) {
        if (state.step != CountingStep.SESSIONS && !cameraAllowed) {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        viewModel.onPhoto(bmp?.let { ByteArrayOutputStream().apply { it.compress(Bitmap.CompressFormat.JPEG, 85, this) }.toByteArray() })
    }
    var conflictsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var reprint by remember { mutableStateOf<LabelContent?>(null) }
    reprint?.let { ReprintSheet(it, onClose = { reprint = null }) }
    conflictsFor?.let { id ->
        BackHandler { conflictsFor = null }
        ConflictsRoute(sessionId = id, onBack = { conflictsFor = null })
        return
    }
    Box(Modifier.fillMaxSize().hidKeyCapture { scanner.submit(it, ScanSource.HID) }) {
        CountingScreen(
            state = state,
            cameraAllowed = cameraAllowed,
            actions = CountingActions(
                onRefresh = viewModel::refreshSessions,
                onOpenSession = viewModel::openSession,
                onBack = viewModel::back,
                onOpenRoom = viewModel::openRoom,
                onCameraCode = viewModel::onCameraCode,
                onNumberQuery = viewModel::onNumberQuery,
                onChooseNumber = viewModel::chooseByNumber,
                onEdit = viewModel::edit,
                onCondition = viewModel::onCondition,
                onComment = viewModel::onComment,
                onTakePhoto = { photo.launch(null) },
                onSaveEditor = viewModel::saveEditor,
                onCloseEditor = viewModel::closeEditor,
                onAskFinish = viewModel::askFinishRoom,
                onCancelFinish = viewModel::cancelFinishRoom,
                onFinish = viewModel::finishRoom,
                onDownloadAgain = viewModel::downloadAgain,
                onSyncNow = viewModel::syncNow,
                onRetryRejected = viewModel::retryRejected,
                onDiscardRejected = viewModel::discardRejected,
                onOpenConflicts = { conflictsFor = state.session?.id },
                onReprint = { reprint = it },
            ),
        )
    }
}

@Composable
fun CountingScreen(state: CountingUiState, cameraAllowed: Boolean, actions: CountingActions) {
    state.editor?.let { Editor(state, actions) }

    // Figma `Mobile / Sanoq yakuni` (`66:5502`) full summary screen when finishing a room
    if (state.confirmFinish) {
        FinishSummaryScreen(state = state, actions = actions)
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when (state.step) {
            CountingStep.SESSIONS -> {
                InventarTopBar(
                    title = stringResource(R.string.count_sessions),
                    subtitle = stringResource(R.string.count_download_hint),
                    trailing = {
                        TextButton(onClick = actions.onRefresh) {
                            Text(stringResource(R.string.acc_refresh))
                        }
                    },
                )
            }
            CountingStep.ROOMS -> {
                InventarDetailTopBar(
                    title = state.session?.name.orEmpty(),
                    subtitle = stringResource(R.string.count_scan_room),
                    onBack = actions.onBack,
                    trailing = {
                        TextButton(onClick = actions.onDownloadAgain) {
                            Text(stringResource(R.string.count_update_list))
                        }
                    },
                )
            }
            CountingStep.ROOM -> {
                val room = state.sheet?.room
                InventarDetailTopBar(
                    title = room?.name ?: stringResource(R.string.tab_counting),
                    subtitle = listOfNotNull(room?.building, state.session?.name).joinToString(" · "),
                    onBack = actions.onBack,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.s250, vertical = Spacing.s100),
            verticalArrangement = Arrangement.spacedBy(Spacing.s100),
        ) {
            PendingBadge(state, actions)
            state.error?.let {
                Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("countError"))
            }
            when (state.step) {
                CountingStep.SESSIONS -> SessionsStep(state, actions)
                CountingStep.ROOMS -> RoomsStep(state, cameraAllowed, actions)
                CountingStep.ROOM -> if (state.sheet != null) {
                    RoomStep(state, cameraAllowed, actions)
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}

/**
 * Figma `Mobile / Xona sanog'i` (`15:1114`) Amber Offline / Outbox Banner:
 * `#FDF8ED` fill, `1.dp` `#B98602` stroke, `ic_wifi_slash` icon, `"Internetsiz rejim · N ta natija navbatda"`.
 */
@Composable
private fun PendingBadge(state: CountingUiState, actions: CountingActions) {
    val s = InventarThemeExtras.status
    if (state.pendingUploads > 0) {
        val n = state.pendingUploads.toInt()
        Surface(
            color = s.warningContainer,
            contentColor = s.onWarningContainer,
            border = BorderStroke(1.dp, s.warningBorder),
            shape = RoundedCornerShape(Radius.r12),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pendingBadge"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s100, vertical = Spacing.s50),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_wifi_slash),
                        contentDescription = null,
                        tint = s.onWarningContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = pluralStringResource(R.plurals.count_offline_banner, n, n),
                        style = MaterialTheme.typography.labelMedium,
                        color = s.onWarningContainer,
                    )
                }
                if (state.syncing) {
                    CircularProgressIndicator(Modifier.height(16.dp))
                } else {
                    TextButton(onClick = actions.onSyncNow, modifier = Modifier.testTag("syncNow")) {
                        Text(stringResource(R.string.sync_now), color = s.onWarningContainer)
                    }
                }
            }
        }
    }
    if (state.conflictsSent > 0) {
        Text(
            text = pluralStringResource(R.plurals.sync_conflicts_sent, state.conflictsSent, state.conflictsSent),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.s25),
        )
    }
    state.rejected.forEach { w ->
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(Radius.r12),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rejected_${w.clientId}"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = Spacing.s100),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.sync_rejected, w.message.orEmpty()),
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
private fun SessionsStep(state: CountingUiState, actions: CountingActions) {
    if (state.loading) {
        Box(Modifier.fillMaxWidth().padding(Spacing.s300), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    if (state.sessions.isEmpty()) {
        Text(
            text = stringResource(R.string.count_no_sessions),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("countEmpty"),
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
        items(state.sessions, key = { it.id }) { s ->
            InventarCard(
                onClick = if (state.downloadingId == null) ({ actions.onOpenSession(s) }) else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("session_${s.id}"),
                radius = Radius.r16,
                contentPadding = PaddingValues(Spacing.s200),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = s.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        InventarPillBadge(
                            text = stringResource(if (s.downloaded) R.string.count_downloaded else R.string.count_tap_to_download),
                            containerColor = if (s.downloaded) InventarThemeExtras.status.successContainer else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (s.downloaded) InventarThemeExtras.status.onSuccessContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Text(
                        text = "${Formatters.date(s.startsOn)} – ${Formatters.date(s.endsOn)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.downloadingId == s.id) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().testTag("downloading"))
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomsStep(state: CountingUiState, cameraAllowed: Boolean, actions: CountingActions) {
    if (state.session?.isChair == true) {
        InventarSecondaryButton(
            text = stringResource(R.string.conflicts_title),
            onClick = actions.onOpenConflicts,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("openConflicts"),
        )
    }
    if (cameraAllowed) {
        CameraScanner(
            torchOn = false,
            onCode = actions.onCameraCode,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(Radius.r12)),
        )
    }
    ScanBanner(state.lastScan)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
        items(state.rooms, key = { it.id }) { r ->
            val ratio = if (r.expected > 0) r.found.toFloat() / r.expected.toFloat() else 0f
            InventarCard(
                onClick = { actions.onOpenRoom(r.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("room_${r.id}"),
                radius = Radius.r16,
                contentPadding = PaddingValues(Spacing.s200),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = listOfNotNull(r.building, r.name).joinToString(", "),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        InventarPillBadge(
                            text = if (r.finished) stringResource(R.string.count_room_done) else stringResource(R.string.count_progress, r.found, r.expected),
                            containerColor = if (r.finished) InventarThemeExtras.status.successContainer else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (r.finished) InventarThemeExtras.status.onSuccessContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(Radius.full)),
                    )
                }
            }
        }
    }
}

/**
 * Figma `Mobile / Xona sanog'i` (`15:1114`):
 * - Progress card (`41 / 44 kutilgan buyum topildi` + blue progress bar)
 * - Segmented filter tabs (`Barchasi` / `Topilmagan` / `Topilgan` / `Boshqa`)
 * - Grouped white card list of items with `40x40.dp` icon box, name, GeistMono inventory number, and pill status badge
 * - Bottom primary button `"Xonani yakunlash"` (`testTag("countFinish")`)
 */
@Composable
private fun RoomStep(state: CountingUiState, cameraAllowed: Boolean, actions: CountingActions) {
    val sheet = state.sheet ?: return
    var selectedFilter by remember { mutableStateOf(RoomFilterTab.ALL) }

    val missingLines = remember(sheet.lines) { sheet.lines.filter { it.entry == null } }
    val foundLines = remember(sheet.lines) { sheet.lines.filter { it.entry != null } }
    val progressRatio = if (sheet.room.expected > 0) sheet.room.found.toFloat() / sheet.room.expected.toFloat() else 0f

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Spacing.s100),
    ) {
        // Progress Card (Figma 15:1114)
        InventarCard(
            modifier = Modifier.fillMaxWidth(),
            radius = Radius.r16,
            contentPadding = PaddingValues(Spacing.s200),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.count_expected_found, sheet.room.found, sheet.room.expected),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("roomProgress"),
                    )
                    Text(
                        text = "${(progressRatio * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                LinearProgressIndicator(
                    progress = { progressRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(Radius.full)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }

        if (cameraAllowed) {
            CameraScanner(
                torchOn = false,
                onCode = actions.onCameraCode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(Radius.r12)),
            )
        }

        ScanBanner(state.lastScan)

        OutlinedTextField(
            value = state.numberQuery,
            onValueChange = actions.onNumberQuery,
            label = { Text(stringResource(R.string.scan_manual_label)) },
            singleLine = true,
            shape = RoundedCornerShape(Radius.r8),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("countNumber"),
        )
        state.numberMatches.forEach { m ->
            TextButton(
                onClick = { actions.onChooseNumber(m) },
                modifier = Modifier.testTag("match_${m.itemId}"),
            ) {
                Text("${m.name} · ${m.inventoryNumber}")
            }
        }

        // Segmented Filter Tabs (Figma 15:1114)
        InventarSegmentTabs(
            items = listOf(
                SegmentTabItem(RoomFilterTab.ALL, stringResource(R.string.count_tab_all), sheet.lines.size + sheet.extras.size),
                SegmentTabItem(RoomFilterTab.MISSING, stringResource(R.string.count_tab_missing), missingLines.size),
                SegmentTabItem(RoomFilterTab.FOUND, stringResource(R.string.count_tab_found), foundLines.size),
                SegmentTabItem(RoomFilterTab.OTHER, stringResource(R.string.count_tab_other), sheet.extras.size),
            ),
            selected = selectedFilter,
            onSelect = { selectedFilter = it },
        )

        val visibleLines = when (selectedFilter) {
            RoomFilterTab.ALL -> sheet.lines
            RoomFilterTab.MISSING -> missingLines
            RoomFilterTab.FOUND -> foundLines
            RoomFilterTab.OTHER -> emptyList()
        }
        val showExtras = selectedFilter == RoomFilterTab.ALL || selectedFilter == RoomFilterTab.OTHER

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.s75),
        ) {
            items(visibleLines, key = { "l_" + it.item.itemId }) { line ->
                RoomLineRow(line = line, onEdit = actions.onEdit)
            }
            if (showExtras && sheet.extras.isNotEmpty()) {
                item(key = "extras_header") {
                    Text(
                        text = stringResource(R.string.count_extras),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.s50),
                    )
                }
                items(sheet.extras, key = { "x_" + it.itemKey }) { e ->
                    ExtraRow(e, actions.onEdit)
                }
            }
        }

        InventarPrimaryButton(
            text = stringResource(if (sheet.room.finished) R.string.count_room_done else R.string.count_finish),
            onClick = actions.onAskFinish,
            enabled = !sheet.room.finished,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("countFinish"),
        )
    }
}

@Composable
private fun RoomLineRow(
    line: RoomLine,
    onEdit: (CountEntry) -> Unit,
) {
    val s = InventarThemeExtras.status
    val entry = line.entry
    val counted = entry != null

    InventarCard(
        onClick = if (entry != null) ({ onEdit(entry) }) else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("line_${line.item.itemId}"),
        radius = Radius.r12,
        contentPadding = PaddingValues(Spacing.s100),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (counted) s.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(Radius.r8),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (counted) R.drawable.ic_check else R.drawable.ic_tab_box),
                    contentDescription = null,
                    tint = if (counted) s.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.s25),
            ) {
                Text(
                    text = line.item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = line.item.inventoryNumber,
                    style = InventoryNumberStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                entry?.let { e ->
                    Text(
                        text = listOfNotNull(stringResource(e.condition.label()), e.comment).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = s.onSuccessContainer,
                    )
                }
            }
            InventarPillBadge(
                text = stringResource(if (counted) R.string.count_status_in_place else R.string.count_status_waiting),
                containerColor = if (counted) s.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (counted) s.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExtraRow(entry: CountEntry, onEdit: (CountEntry) -> Unit) {
    val s = InventarThemeExtras.status
    val isOtherRoom = entry.mark == CountMark.OTHER_ROOM
    InventarCard(
        onClick = { onEdit(entry) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("extra_${entry.itemKey}"),
        radius = Radius.r12,
        containerColor = if (isOtherRoom) s.warningContainer else MaterialTheme.colorScheme.primaryContainer,
        borderColor = if (isOtherRoom) s.warningBorder else s.infoBorder,
        contentPadding = PaddingValues(Spacing.s100),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s25)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = stringResource(if (isOtherRoom) R.string.count_mark_other_room else R.string.count_mark_unknown) +
                        (entry.inventoryNumber?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOtherRoom) s.onWarningContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            InventarPillBadge(
                text = stringResource(if (isOtherRoom) R.string.count_status_other_room else R.string.count_status_surplus),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = if (isOtherRoom) s.onWarningContainer else MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun ScanBanner(result: CountScanResult?) {
    result ?: return
    val s = InventarThemeExtras.status
    val (bg, fg, text) = when (result) {
        is CountScanResult.Marked -> when (result.mark) {
            CountMark.EXPECTED -> Triple(s.successContainer, s.onSuccessContainer, "✓ ${result.title}")
            CountMark.OTHER_ROOM -> Triple(s.warningContainer, s.onWarningContainer, stringResource(R.string.count_other_room, result.title))
            CountMark.UNKNOWN -> Triple(s.warningContainer, s.onWarningContainer, stringResource(R.string.count_unknown, result.title))
        }
        is CountScanResult.Duplicate -> Triple(s.warningContainer, s.onWarningContainer, stringResource(R.string.count_duplicate, result.title))
        CountScanResult.ScanRoomFirst -> Triple(s.warningContainer, s.onWarningContainer, stringResource(R.string.count_scan_room_first))
        CountScanResult.Foreign -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, stringResource(R.string.scan_rejected))
    }
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(Radius.r12),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("countBanner"),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(Spacing.s100),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Editor(state: CountingUiState, actions: CountingActions) {
    val e = state.editor ?: return
    ModalBottomSheet(onDismissRequest = actions.onCloseEditor) {
        Column(
            modifier = Modifier.padding(Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s100),
        ) {
            Text(e.title, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.count_condition), style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                TechCondition.entries.forEach { c ->
                    FilterChip(
                        selected = e.condition == c,
                        onClick = { actions.onCondition(c) },
                        label = { Text(stringResource(c.label())) },
                        modifier = Modifier.testTag("cond_${c.name}"),
                    )
                }
            }
            OutlinedTextField(
                value = e.comment,
                onValueChange = actions.onComment,
                label = { Text(stringResource(R.string.count_comment)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("countComment"),
            )
            OutlinedButton(
                onClick = actions.onTakePhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("countPhoto"),
            ) {
                Text(stringResource(if (e.photo != null) R.string.fault_photo_added else R.string.fault_add_photo))
            }
            if (e.mark != CountMark.UNKNOWN) {
                val line = state.sheet?.lines?.firstOrNull { it.item.itemId == e.itemKey }?.item
                val inv = line?.inventoryNumber ?: state.sheet?.extras?.firstOrNull { it.itemKey == e.itemKey }?.inventoryNumber.orEmpty()
                OutlinedButton(
                    onClick = { actions.onReprint(LabelContent(e.itemKey, inv, e.title)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("countReprint"),
                ) {
                    Text(stringResource(R.string.reprint_title))
                }
            }
            Button(
                onClick = actions.onSaveEditor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("countSave"),
            ) {
                Text(stringResource(R.string.count_save))
            }
        }
    }
}

/**
 * Figma `Mobile / Sanoq yakuni` (`66:5502`):
 * - Detail top bar (`"Sanoq yakuni"` + room name subtitle)
 * - 2×2 Summary Grid (`Joyida`, `Boshqa xonadan`, `Topilmadi`, `Ortiqcha`)
 * - `"Topilmaganlar"` card with red count badge, missing item rows, and 10-day explanation note
 * - Bottom Primary Button `"ERI bilan imzolash"` (`Modifier.testTag("countFinishConfirm")`)
 */
@Composable
private fun FinishSummaryScreen(state: CountingUiState, actions: CountingActions) {
    val sheet = state.sheet
    val s = InventarThemeExtras.status
    val foundCount = sheet?.room?.found ?: 0
    val otherRoomCount = sheet?.extras?.count { it.mark == CountMark.OTHER_ROOM } ?: 0
    val surplusCount = sheet?.extras?.count { it.mark == CountMark.UNKNOWN } ?: 0
    val missingItems = remember(sheet?.lines) {
        sheet?.lines?.filter { it.entry == null }.orEmpty()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        InventarDetailTopBar(
            title = stringResource(R.string.count_summary_title),
            subtitle = listOfNotNull(sheet?.room?.building, sheet?.room?.name, state.session?.name).joinToString(" · "),
            onBack = actions.onCancelFinish,
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = Spacing.s250, vertical = Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
        ) {
            // 2×2 Summary Stat Grid (Figma 66:5502)
            item(key = "summary_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                    ) {
                        SummaryStatCard(
                            count = foundCount,
                            label = stringResource(R.string.count_status_in_place),
                            valueColor = s.onSuccessContainer,
                            modifier = Modifier.weight(1f),
                        )
                        SummaryStatCard(
                            count = otherRoomCount,
                            label = stringResource(R.string.count_status_other_room),
                            valueColor = s.onWarningContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                    ) {
                        SummaryStatCard(
                            count = state.missingInRoom,
                            label = stringResource(R.string.count_tab_missing),
                            valueColor = s.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        SummaryStatCard(
                            count = surplusCount,
                            label = stringResource(R.string.count_status_surplus),
                            valueColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // "Topilmaganlar" card (Figma 66:5502)
            item(key = "missing_card") {
                InventarCard(
                    modifier = Modifier.fillMaxWidth(),
                    radius = Radius.r16,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.s200, vertical = Spacing.s100),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.count_summary_missing_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        InventarPillBadge(
                            text = state.missingInRoom.toString(),
                            containerColor = s.errorContainer,
                            contentColor = s.onErrorContainer,
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    missingItems.forEachIndexed { idx, line ->
                        if (idx > 0) {
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.s200, vertical = Spacing.s100),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(Radius.r8)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_tab_box),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = line.item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = line.item.inventoryNumber,
                                    style = InventoryNumberStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.count_summary_missing_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.s200),
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = Spacing.s250, vertical = Spacing.s100),
        ) {
            InventarPrimaryButton(
                text = stringResource(R.string.count_sign_eri),
                onClick = actions.onFinish,
                leadingIcon = R.drawable.ic_pen_nib,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("countFinishConfirm"),
            )
        }
    }
}

@Composable
private fun SummaryStatCard(
    count: Int,
    label: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    InventarCard(
        modifier = modifier,
        radius = Radius.r16,
        contentPadding = PaddingValues(Spacing.s200),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s25)) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = valueColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

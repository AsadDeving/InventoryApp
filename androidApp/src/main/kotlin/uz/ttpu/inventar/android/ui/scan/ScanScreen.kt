package uz.ttpu.inventar.android.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import uz.ttpu.inventar.android.ui.components.InventarPillBadge
import uz.ttpu.inventar.android.ui.components.InventarSecondaryButton
import uz.ttpu.inventar.android.ui.components.InventarSegmentTabs
import uz.ttpu.inventar.android.ui.components.SegmentTabItem
import uz.ttpu.inventar.android.ui.fault.FaultReportRoute
import uz.ttpu.inventar.android.ui.item.ItemCardScreen
import uz.ttpu.inventar.android.ui.item.label
import uz.ttpu.inventar.android.ui.movement.IssueRoute
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.android.ui.writeoff.WriteOffRoute
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.movement.MovementKind
import uz.ttpu.inventar.domain.scan.ScanOutcome
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.presentation.item.ItemCardUiState
import uz.ttpu.inventar.presentation.item.ItemCardViewModel
import uz.ttpu.inventar.presentation.scan.ScanMode
import uz.ttpu.inventar.presentation.scan.ScannerUiState
import uz.ttpu.inventar.presentation.scan.ScannerViewModel

private val ScannerBg = Color(0xFF121212)
private val ScannerControlBg = Color(0xFF222226)
private val ScannerMuted = Color(0xFFA9A9B1)

data class ScanActions(
    val onMode: (ScanMode) -> Unit = {},
    val onTorch: () -> Unit = {},
    val onCameraCode: (String) -> Unit = {},
    val onManualChange: (String) -> Unit = {},
    val onManualSubmit: () -> Unit = {},
    val onHardwareText: (String) -> Unit = {},
)

/** K2.1 scan tab (Figma 15:1050, generic variant without a counting session). */
@Composable
fun ScanRoute(
    viewModel: ScannerViewModel = koinViewModel(),
    cardViewModel: ItemCardViewModel = koinViewModel(),
    scanner: AndroidScanner = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val card by cardViewModel.state.collectAsStateWithLifecycle()
    TerminalScanEffect(scanner)
    HardwareScansEffect(scanner, viewModel::onScan)

    LaunchedEffect(state.seq) {
        val target = when (val last = state.last) {
            is ScanOutcome.Accepted -> last.target
            is ScanOutcome.Duplicate -> last.target
            else -> null
        }
        if (target is ScanTarget.Item || target is ScanTarget.InventoryNumber) cardViewModel.open(target)
    }
    var faultItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var writeOffItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var transferItemId by rememberSaveable { mutableStateOf<String?>(null) }

    writeOffItemId?.let { id ->
        WriteOffRoute(itemId = id, onBack = { writeOffItemId = null })
        return
    }
    faultItemId?.let { id ->
        FaultReportRoute(itemId = id, onBack = { faultItemId = null })
        return
    }
    transferItemId?.let {
        IssueRoute(kind = MovementKind.TRANSFER, onBack = { transferItemId = null })
        return
    }
    if (card != ItemCardUiState.Idle) {
        BackHandler(onBack = cardViewModel::close)
        Box(Modifier.fillMaxSize().hidKeyCapture { scanner.submit(it, ScanSource.HID) }) {
            ItemCardScreen(
                state = card,
                onBack = cardViewModel::close,
                onChoose = cardViewModel::choose,
                onRetry = cardViewModel::retry,
                onReportFault = { faultItemId = it },
                onWriteOff = { writeOffItemId = it },
                onTransfer = { transferItemId = it },
            )
        }
        return
    }

    ScanScreen(
        state = state,
        actions = ScanActions(
            onMode = viewModel::setMode,
            onTorch = viewModel::toggleTorch,
            onCameraCode = viewModel::onCameraCode,
            onManualChange = viewModel::onManualInputChanged,
            onManualSubmit = viewModel::submitManual,
            onHardwareText = { scanner.submit(it, ScanSource.HID) },
        ),
    )
}

/**
 * Figma `Mobile / Skanerlash` (`15:1050`):
 * - Dark scanner canvas (`#121212`)
 * - Top bar with circular close/reset button, centered title + scan count (`testTag("scanCount")`), and circular torch button (`testTag("torch")`)
 * - `240×240.dp` viewfinder with white corner brackets + inner `216×216.dp` frame + hint text
 * - Bottom white result card (`radius=16.dp`, `testTag("scanResult")`) with green check circle, item title/code, `"Joyida"` badge, 3-way `"Texnik holat"` segment tabs, and `"Rasm"` + `"Izoh"` buttons
 * - Dark 3-way input mode switcher (`Kamera` / `Qo'l skaneri` / `Raqam bo'yicha`)
 */
@Composable
fun ScanScreen(state: ScannerUiState, actions: ScanActions, cameraAvailable: Boolean = true) {
    val context = LocalContext.current
    var cameraGranted by remember {
        mutableStateOf(
            !cameraAvailable || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraGranted = it }
    LaunchedEffect(state.mode) {
        if (cameraAvailable && state.mode == ScanMode.CAMERA && !cameraGranted) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScannerBg)
            .then(
                if (state.mode == ScanMode.HARDWARE) {
                    Modifier.hidKeyCapture(actions.onHardwareText)
                } else {
                    Modifier
                },
            ),
    ) {
        if (state.mode == ScanMode.CAMERA && cameraAvailable && cameraGranted) {
            CameraScanner(
                torchOn = state.torchOn,
                onCode = actions.onCameraCode,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.s250, vertical = Spacing.s200),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar (Figma 15:1050)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { actions.onMode(ScanMode.CAMERA) },
                    modifier = Modifier
                        .size(44.dp)
                        .background(ScannerControlBg, CircleShape),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.action_back),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.tab_scan),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.scan_count, state.acceptedCount, state.acceptedCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = ScannerMuted,
                        modifier = Modifier.testTag("scanCount"),
                    )
                }

                IconButton(
                    onClick = actions.onTorch,
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            if (state.torchOn) MaterialTheme.colorScheme.primary else ScannerControlBg,
                            CircleShape,
                        )
                        .testTag("torch"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_torch),
                        contentDescription = stringResource(if (state.torchOn) R.string.scan_torch_off else R.string.scan_torch_on),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Center Viewfinder / Input Mode Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                when (state.mode) {
                    ScanMode.CAMERA -> if (!cameraAvailable || cameraGranted) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
                        ) {
                            ViewfinderFrame()
                            Text(
                                text = stringResource(R.string.scan_hint),
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Spacing.s100),
                        ) {
                            Text(
                                text = stringResource(R.string.scan_camera_permission),
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) {
                                Text(stringResource(R.string.scan_camera_grant))
                            }
                        }
                    }
                    ScanMode.HARDWARE -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.s200),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_tab_scan),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(64.dp),
                        )
                        Text(
                            text = stringResource(R.string.scan_hardware_hint),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    ScanMode.MANUAL -> ManualNumberBox(
                        value = state.manualInput,
                        onChange = actions.onManualChange,
                        onSubmit = actions.onManualSubmit,
                    )
                }
            }

            // Bottom Result Sheet + Mode Switcher
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                ResultCard(state)
                ModeBar(selected = state.mode, onSelect = actions.onMode)
            }
        }
    }
}

@Composable
private fun ViewfinderFrame() {
    val bracketColor = Color.White
    Box(
        modifier = Modifier.size(240.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(216.dp)
                .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(Radius.r16)),
        )
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val arm = 28.dp.toPx()
            val w = size.width
            val h = size.height
            val corners = listOf(
                Offset(0f, 0f) to Pair(Offset(arm, 0f), Offset(0f, arm)),
                Offset(w, 0f) to Pair(Offset(w - arm, 0f), Offset(w, arm)),
                Offset(0f, h) to Pair(Offset(arm, h), Offset(0f, h - arm)),
                Offset(w, h) to Pair(Offset(w - arm, h), Offset(w, h - arm)),
            )
            for ((origin, ends) in corners) {
                drawLine(bracketColor, origin, ends.first, stroke, StrokeCap.Round)
                drawLine(bracketColor, origin, ends.second, stroke, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun ManualNumberBox(value: String, onChange: (String) -> Unit, onSubmit: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.s100),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(stringResource(R.string.scan_manual_label)) },
            textStyle = InventoryNumberStyle.copy(color = Color.White),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color.White,
                unfocusedBorderColor = ScannerMuted,
                focusedLabelColor = Color.White,
                unfocusedLabelColor = ScannerMuted,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("manualInput"),
        )
        Button(
            onClick = onSubmit,
            enabled = value.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("manualSubmit"),
        ) {
            Text(stringResource(R.string.scan_manual_submit))
        }
    }
}

@Composable
private fun ResultCard(state: ScannerUiState) {
    val outcome = state.last ?: return
    val s = InventarThemeExtras.status
    var selectedCondition by remember { mutableStateOf(TechCondition.GOOD) }

    when (outcome) {
        is ScanOutcome.Accepted -> {
            val codeText = when (val t = outcome.target) {
                is ScanTarget.Item -> t.id
                is ScanTarget.Room -> t.id
                is ScanTarget.InventoryNumber -> t.value
            }
            val titleText = outcome.target.label()

            InventarCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("scanResult"),
                radius = Radius.r16,
                contentPadding = PaddingValues(Spacing.s200),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                                text = titleText,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = codeText,
                                style = InventoryNumberStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        InventarPillBadge(
                            text = stringResource(R.string.scan_place_badge),
                            containerColor = s.successContainer,
                            contentColor = s.onSuccessContainer,
                        )
                    }

                    Text(
                        text = stringResource(R.string.count_condition),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    InventarSegmentTabs(
                        items = TechCondition.entries.map { cond ->
                            SegmentTabItem(cond, stringResource(cond.label()))
                        },
                        selected = selectedCondition,
                        onSelect = { selectedCondition = it },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
                    ) {
                        InventarSecondaryButton(
                            text = stringResource(R.string.scan_photo_btn),
                            onClick = {},
                            leadingIcon = R.drawable.ic_camera,
                            height = 40.dp,
                            modifier = Modifier.weight(1f),
                        )
                        InventarSecondaryButton(
                            text = stringResource(R.string.scan_comment_btn),
                            onClick = {},
                            leadingIcon = R.drawable.ic_note,
                            height = 40.dp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        is ScanOutcome.Duplicate -> {
            Surface(
                color = s.warningContainer,
                contentColor = s.onWarningContainer,
                shape = RoundedCornerShape(Radius.r16),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("scanResult"),
            ) {
                Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Text(stringResource(R.string.scan_duplicate), style = MaterialTheme.typography.titleSmall)
                    Text(outcome.target.label(), style = InventoryNumberStyle)
                }
            }
        }
        is ScanOutcome.Rejected -> {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.error,
                shape = RoundedCornerShape(Radius.r16),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("scanResult"),
            ) {
                Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Text(stringResource(R.string.scan_rejected), style = MaterialTheme.typography.titleSmall)
                    Text(outcome.raw.take(80), style = InventoryNumberStyle)
                }
            }
        }
        ScanOutcome.Ignored -> Unit
    }
}

@Composable
private fun ScanTarget.label(): String = when (this) {
    is ScanTarget.Item -> stringResource(R.string.scan_result_item, id)
    is ScanTarget.Room -> stringResource(R.string.scan_result_room, id)
    is ScanTarget.InventoryNumber -> stringResource(R.string.scan_result_number, value)
}

@Composable
private fun ModeBar(selected: ScanMode, onSelect: (ScanMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ScannerControlBg, RoundedCornerShape(Radius.r12))
            .padding(Spacing.s50),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s50),
    ) {
        ModeChip(ScanMode.CAMERA, R.string.scan_mode_camera, selected, onSelect, Modifier.weight(1f))
        ModeChip(ScanMode.HARDWARE, R.string.scan_mode_hardware, selected, onSelect, Modifier.weight(1f))
        ModeChip(ScanMode.MANUAL, R.string.scan_mode_manual, selected, onSelect, Modifier.weight(1f))
    }
}

@Composable
private fun ModeChip(
    value: ScanMode,
    labelRes: Int,
    selected: ScanMode,
    onSelect: (ScanMode) -> Unit,
    modifier: Modifier,
) {
    val active = value == selected
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(Radius.r8))
            .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(role = Role.Tab) { onSelect(value) }
            .testTag("mode_${value.name}"),
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.onPrimary else ScannerMuted,
        )
    }
}

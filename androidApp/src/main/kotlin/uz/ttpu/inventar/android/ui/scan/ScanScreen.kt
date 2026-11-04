package uz.ttpu.inventar.android.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.scan.AndroidScanner
import uz.ttpu.inventar.android.scan.CameraScanner
import uz.ttpu.inventar.android.scan.hidKeyCapture
import uz.ttpu.inventar.android.scan.HardwareScansEffect
import uz.ttpu.inventar.android.scan.TerminalScanEffect
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.domain.scan.ScanOutcome
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.android.ui.item.ItemCardScreen
import uz.ttpu.inventar.android.ui.fault.FaultReportRoute
import uz.ttpu.inventar.presentation.item.ItemCardUiState
import uz.ttpu.inventar.presentation.item.ItemCardViewModel
import uz.ttpu.inventar.presentation.scan.ScanMode
import uz.ttpu.inventar.presentation.scan.ScannerUiState
import uz.ttpu.inventar.presentation.scan.ScannerViewModel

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
    TerminalScanEffect(scanner) // terminals work in every mode
    HardwareScansEffect(scanner, viewModel::onScan)

    // K2.2 / FT-8.1: an item scan (or a re-scan) opens its card straight away — NFT-4.3, one tap from the tab.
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
    writeOffItemId?.let { id ->
        uz.ttpu.inventar.android.ui.writeoff.WriteOffRoute(itemId = id, onBack = { writeOffItemId = null })
        return
    }
    faultItemId?.let { id ->
        FaultReportRoute(itemId = id, onBack = { faultItemId = null })
        return
    }
    if (card != ItemCardUiState.Idle) {
        BackHandler(onBack = cardViewModel::close)
        // Keep a focused HID sink under the card: the next trigger pull opens the next card,
        // and the scanner's Enter key can't "click" a bottom tab.
        Box(Modifier.fillMaxSize().hidKeyCapture { scanner.submit(it, ScanSource.HID) }) {
            ItemCardScreen(card, onBack = cardViewModel::close, onChoose = cardViewModel::choose, onRetry = cardViewModel::retry, onReportFault = { faultItemId = it }, onWriteOff = { writeOffItemId = it })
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

@Composable
fun ScanScreen(state: ScannerUiState, actions: ScanActions, cameraAvailable: Boolean = true) {
    Column(Modifier.fillMaxSize().background(Color(0xFF121212))) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state.mode) {
                ScanMode.CAMERA -> CameraPane(state, actions, cameraAvailable)
                ScanMode.HARDWARE -> HardwarePane(actions.onHardwareText)
                ScanMode.MANUAL -> ManualPane(state, actions)
            }
        }
        ResultCard(state)
        ModeSelector(state.mode, actions.onMode)
    }
}

@Composable
private fun CameraPane(state: ScannerUiState, actions: ScanActions, cameraAvailable: Boolean) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    Box(Modifier.fillMaxSize()) {
        if (granted && cameraAvailable) {
            CameraScanner(torchOn = state.torchOn, onCode = actions.onCameraCode, modifier = Modifier.fillMaxSize())
        } else {
            Column(
                Modifier.align(Alignment.Center).padding(Spacing.s300),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.s200),
            ) {
                Text(stringResource(R.string.scan_camera_permission), color = Color.White)
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text(stringResource(R.string.scan_camera_grant)) }
            }
        }
        ViewfinderFrame(Modifier.align(Alignment.Center).size(240.dp))
        Text(
            stringResource(R.string.scan_hint),
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.s300),
        )
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(Spacing.s200),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                pluralStringResource(R.plurals.scan_count, state.acceptedCount, state.acceptedCount),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.testTag("scanCount"),
            )
            FilledTonalIconToggleButton(checked = state.torchOn, onCheckedChange = { actions.onTorch() }, modifier = Modifier.testTag("torch")) {
                Icon(
                    painterResource(R.drawable.ic_torch),
                    contentDescription = stringResource(if (state.torchOn) R.string.scan_torch_off else R.string.scan_torch_on),
                )
            }
        }
    }
}

/** Corner brackets like the Figma viewfinder. */
@Composable
private fun ViewfinderFrame(modifier: Modifier) {
    Canvas(modifier) {
        val len = size.minDimension * 0.18f
        val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
        val w = size.width
        val h = size.height
        listOf(
            Offset(0f, len) to Offset(0f, 0f), Offset(0f, 0f) to Offset(len, 0f),
            Offset(w - len, 0f) to Offset(w, 0f), Offset(w, 0f) to Offset(w, len),
            Offset(w, h - len) to Offset(w, h), Offset(w, h) to Offset(w - len, h),
            Offset(len, h) to Offset(0f, h), Offset(0f, h) to Offset(0f, h - len),
        ).forEach { (a, b) -> drawLine(Color.White, a, b, strokeWidth = stroke.width, cap = stroke.cap) }
    }
}

/**
 * Bluetooth HID scanners type like a keyboard and end with Enter (plan K2.1). A focused,
 * non-text element reads the raw key events, so the soft keyboard never opens (see [HidKeyBuffer]).
 */
@Composable
private fun HardwarePane(onText: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().hidKeyCapture(onText).padding(Spacing.s300).testTag("hidSink"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(R.drawable.ic_tab_scan), contentDescription = null, tint = Color.White, modifier = Modifier.size(64.dp))
        Text(stringResource(R.string.scan_hardware_hint), color = Color.White, modifier = Modifier.padding(top = Spacing.s200))
    }
}

@Composable
private fun ManualPane(state: ScannerUiState, actions: ScanActions) {
    Column(Modifier.fillMaxSize().padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s200)) {
        Surface(shape = RoundedCornerShape(Radius.r12), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                OutlinedTextField(
                    value = state.manualInput,
                    onValueChange = actions.onManualChange,
                    label = { Text(stringResource(R.string.scan_manual_label)) },
                    singleLine = true,
                    textStyle = InventoryNumberStyle,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { actions.onManualSubmit() }),
                    modifier = Modifier.fillMaxWidth().testTag("manualInput"),
                )
                Button(
                    onClick = actions.onManualSubmit,
                    enabled = state.manualInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("manualSubmit"),
                ) { Text(stringResource(R.string.scan_manual_submit)) }
            }
        }
    }
}

@Composable
private fun ResultCard(state: ScannerUiState) {
    val last = state.last ?: return
    val status = InventarThemeExtras.status
    val (container, content, title) = when (last) {
        is ScanOutcome.Accepted -> Triple(status.successContainer, status.onSuccessContainer, last.target.label())
        is ScanOutcome.Duplicate -> Triple(status.warningContainer, status.onWarningContainer, stringResource(R.string.scan_duplicate))
        is ScanOutcome.Rejected -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, stringResource(R.string.scan_rejected))
        ScanOutcome.Ignored -> return
    }
    Surface(
        shape = RoundedCornerShape(Radius.r16),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().padding(Spacing.s200).testTag("scanResult").semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
            Surface(shape = RoundedCornerShape(Radius.r8), color = container) {
                Text(title, color = content, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = Spacing.s100, vertical = Spacing.s50))
            }
            when (last) {
                is ScanOutcome.Duplicate -> Text(last.target.label(), style = InventoryNumberStyle)
                is ScanOutcome.Rejected -> Text(last.raw.take(80), style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Item scans open the card on top (K2.2); only room plates have no card yet.
                is ScanOutcome.Accepted -> if (last.target is ScanTarget.Room) {
                    Text(stringResource(R.string.scan_result_next), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ScanOutcome.Ignored -> Unit
            }
        }
    }
}

@Composable
private fun ScanTarget.label(): String = when (this) {
    is ScanTarget.Item -> stringResource(R.string.scan_result_item, id)
    is ScanTarget.Room -> stringResource(R.string.scan_result_room, id)
    is ScanTarget.InventoryNumber -> stringResource(R.string.scan_result_number, value)
}

@Composable
private fun ModeSelector(mode: ScanMode, onMode: (ScanMode) -> Unit) {
    val modes = listOf(
        ScanMode.CAMERA to R.string.scan_mode_camera,
        ScanMode.HARDWARE to R.string.scan_mode_hardware,
        ScanMode.MANUAL to R.string.scan_mode_manual,
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = Spacing.s200, vertical = Spacing.s100)) {
        modes.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == mode,
                onClick = { onMode(value) },
                shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                modifier = Modifier.testTag("mode_${value.name}"),
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
}

@Preview(heightDp = 760)
@Composable
private fun ScanPreview() {
    InventarTheme {
        ScanScreen(
            state = ScannerUiState(mode = ScanMode.MANUAL, last = ScanOutcome.Accepted(ScanTarget.Item("AV-004311"), ScanSource.CAMERA), acceptedCount = 3),
            actions = ScanActions(),
            cameraAvailable = false,
        )
    }
}

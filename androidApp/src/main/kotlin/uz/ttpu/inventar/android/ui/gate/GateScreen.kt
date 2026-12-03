package uz.ttpu.inventar.android.ui.gate

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.scan.AndroidScanner
import uz.ttpu.inventar.android.scan.CameraScanner
import uz.ttpu.inventar.android.scan.HardwareScansEffect
import uz.ttpu.inventar.android.scan.TerminalScanEffect
import uz.ttpu.inventar.android.scan.hidKeyCapture
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarTopBar
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.gate.DenyReason
import uz.ttpu.inventar.domain.gate.ExitPermit
import uz.ttpu.inventar.domain.gate.GateVerdict
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.scan.ScanSource
import uz.ttpu.inventar.presentation.gate.GateUiState
import uz.ttpu.inventar.presentation.gate.GateViewModel

/** The answer stays on screen this long unless the guard taps it or scans the next item. */
private const val VERDICT_SHOWN_MS = 10_000L

/** K3.5 / FT-6.5 security gate tab. Camera, Bluetooth scanner and terminals all work. */
@Composable
fun GateRoute(viewModel: GateViewModel = koinViewModel(), scanner: AndroidScanner = koinInject()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TerminalScanEffect(scanner)
    HardwareScansEffect(scanner, viewModel::onHardwareScan)
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }
    LaunchedEffect(state.seq) {
        if (state.verdict != null || state.foreignCode || state.error != null) {
            delay(VERDICT_SHOWN_MS)
            viewModel.dismiss()
        }
    }
    Box(Modifier.fillMaxSize().hidKeyCapture { scanner.submit(it, ScanSource.HID) }) {
        GateScreen(state, cameraAllowed = granted, onCameraCode = viewModel::onCameraCode, onDismiss = viewModel::dismiss)
    }
}

@Composable
fun GateScreen(state: GateUiState, cameraAllowed: Boolean, onCameraCode: (String) -> Unit = {}, onDismiss: () -> Unit = {}) {
    val verdict = state.verdict
    when {
        verdict is GateVerdict.Allowed -> FullScreen(
            background = InventarThemeExtras.status.successContainer,
            content = InventarThemeExtras.status.onSuccessContainer,
            title = stringResource(R.string.gate_allowed),
            line = stringResource(R.string.gate_valid_until, Formatters.date(verdict.permit.validUntil).orEmpty()),
            item = verdict.item,
            extra = verdict.permit.purpose,
            tag = "gateAllowed",
            onDismiss = onDismiss,
        )
        verdict is GateVerdict.Denied -> FullScreen(
            background = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            title = stringResource(R.string.gate_denied),
            line = stringResource(verdict.reason.label()),
            item = verdict.item,
            extra = null,
            tag = "gateDenied",
            onDismiss = onDismiss,
        )
        state.foreignCode -> FullScreen(
            background = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            title = stringResource(R.string.gate_denied),
            line = stringResource(R.string.scan_rejected),
            item = null,
            extra = null,
            tag = "gateForeign",
            onDismiss = onDismiss,
        )
        else -> Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            verticalArrangement = Arrangement.spacedBy(Spacing.s150),
        ) {
            InventarTopBar(
                title = stringResource(R.string.gate_title),
                subtitle = stringResource(R.string.gate_hint),
                showBell = false,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s200),
                verticalArrangement = Arrangement.spacedBy(Spacing.s200),
            ) {
                if (cameraAllowed) {
                    CameraScanner(
                        torchOn = false,
                        onCode = onCameraCode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(Radius.r16)),
                    )
                }
                if (state.checking) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.testTag("gateChecking"))
                    }
                }
                state.error?.let {
                    InventarCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentPadding = PaddingValues(Spacing.s200),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                            Text(
                                text = it.text(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("gateError"),
                            )
                            Text(
                                text = stringResource(R.string.gate_offline_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            InventarPrimaryButton(
                                text = stringResource(R.string.gate_next),
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DenyReason.label(): Int = when (this) {
    DenyReason.NO_PERMIT -> R.string.gate_no_permit
    DenyReason.EXPIRED -> R.string.gate_expired
    DenyReason.WRITTEN_OFF -> R.string.gate_written_off
    DenyReason.UNKNOWN_ITEM -> R.string.gate_unknown
}

@Composable
private fun FullScreen(
    background: Color,
    content: Color,
    title: String,
    line: String,
    item: ItemSummary?,
    extra: String?,
    tag: String,
    onDismiss: () -> Unit,
) {
    // Big text, high contrast, whole screen tappable: readable at arm's length (plan K3.5, NFT-4.4).
    Surface(color = background, modifier = Modifier.fillMaxSize().clickable(onClick = onDismiss).testTag(tag)) {
        Column(
            Modifier.fillMaxSize().padding(Spacing.s300).semantics { liveRegion = LiveRegionMode.Assertive },
            verticalArrangement = Arrangement.spacedBy(Spacing.s200, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = content, textAlign = TextAlign.Center)
            Text(line, style = MaterialTheme.typography.headlineSmall, color = content, textAlign = TextAlign.Center)
            item?.let {
                Text(it.name, style = MaterialTheme.typography.titleMedium, color = content, textAlign = TextAlign.Center)
                Text(it.inventoryNumber, style = InventoryNumberStyle, color = content)
            }
            extra?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = content, textAlign = TextAlign.Center) }
            Text(stringResource(R.string.gate_tap_next), style = MaterialTheme.typography.bodySmall, color = content)
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun GateAllowedPreview() {
    InventarTheme {
        GateScreen(
            GateUiState(verdict = GateVerdict.Allowed(ItemSummary("A1", "Noutbuk Lenovo", "TTPU-IT-0042", status = AccountStatus.IN_USE), ExitPermit("P1", "Konferensiya", "2026-11-10"))),
            cameraAllowed = false,
        )
    }
}

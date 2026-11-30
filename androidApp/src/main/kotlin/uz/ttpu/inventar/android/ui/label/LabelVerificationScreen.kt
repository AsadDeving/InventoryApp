package uz.ttpu.inventar.android.ui.label

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarDetailTopBar
import uz.ttpu.inventar.android.ui.components.InventarPillBadge
import uz.ttpu.inventar.android.ui.item.StatusChip
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemSummary
import uz.ttpu.inventar.domain.label.LabelCheck
import uz.ttpu.inventar.presentation.label.LabelVerificationUiState
import uz.ttpu.inventar.presentation.label.LabelVerificationViewModel

data class LabelActions(
    val onBack: () -> Unit = {},
    val onSelect: (ItemSummary) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onCameraCode: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
)

/** K2.3 / FT-4.5: warehouse manager checks each freshly stuck label by scanning it. */
@Composable
fun LabelVerificationRoute(
    onBack: () -> Unit,
    viewModel: LabelVerificationViewModel = koinViewModel(),
    scanner: AndroidScanner = koinInject(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TerminalScanEffect(scanner)
    HardwareScansEffect(scanner, viewModel::onScan)
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var cameraAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraAllowed = it }
    LaunchedEffect(Unit) {
        if (!cameraAllowed) cameraPermission.launch(Manifest.permission.CAMERA)
    }
    LabelVerificationScreen(
        state = state,
        actions = LabelActions(onBack, viewModel::select, viewModel::clearSelection, viewModel::onCameraCode, viewModel::retry),
        showCamera = cameraAllowed,
    )
}

@Composable
fun LabelVerificationScreen(state: LabelVerificationUiState, actions: LabelActions, showCamera: Boolean = true) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.spacedBy(Spacing.s100),
    ) {
        InventarDetailTopBar(
            title = stringResource(R.string.label_title),
            onBack = actions.onBack,
            trailing = {
                InventarPillBadge(
                    text = stringResource(R.string.label_verified_count, state.verifiedCount),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("verifiedCount"),
                )
            },
        )

        // Camera is always on: scanning first selects the item (fewer taps, NFT-4.3). Permission is asked on the Scan tab.
        if (showCamera) {
            CameraScanner(
                torchOn = false,
                onCode = actions.onCameraCode,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(horizontal = Spacing.s200)
                    .clip(RoundedCornerShape(Radius.r16)),
            )
        }

        CheckBanner(state, actions.onRetry)

        state.current?.let { item ->
            InventarCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.s200),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                borderColor = InventarThemeExtras.status.borderAccent,
                contentPadding = PaddingValues(Spacing.s200),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Text(
                        text = stringResource(R.string.label_scan_now),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("currentItem"),
                    )
                    Text(
                        text = item.inventoryNumber,
                        style = InventoryNumberStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = actions.onClearSelection) {
                        Text(stringResource(R.string.label_change_item))
                    }
                }
            }
        }

        when {
            state.loadingQueue -> Box(
                modifier = Modifier.fillMaxWidth().padding(Spacing.s300),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            state.queue.isEmpty() -> Text(
                text = stringResource(R.string.label_queue_empty),
                modifier = Modifier.padding(Spacing.s200).testTag("queueEmpty"),
            )
            else -> {
                Text(
                    text = stringResource(R.string.label_queue_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.s200),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.s200),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s100),
                ) {
                    items(state.queue, key = { it.id }) { item ->
                        val isSelected = item.id == state.current?.id
                        InventarCard(
                            onClick = { actions.onSelect(item) },
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            borderColor = if (isSelected) InventarThemeExtras.status.borderAccent else MaterialTheme.colorScheme.outlineVariant,
                            contentPadding = PaddingValues(Spacing.s150),
                            modifier = Modifier.fillMaxWidth().testTag("queue_${item.id}"),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = item.inventoryNumber,
                                        style = InventoryNumberStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusChip(item.status)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckBanner(state: LabelVerificationUiState, onRetry: () -> Unit) {
    val status = InventarThemeExtras.status
    val error = state.error
    val (bg, fg, text) = when {
        error != null -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, error.text())
        state.submitting -> return
        else -> when (val c = state.check) {
            null -> return
            LabelCheck.Match -> Triple(status.successContainer, status.onSuccessContainer, stringResource(R.string.label_match))
            is LabelCheck.WrongItem -> Triple(
                MaterialTheme.colorScheme.errorContainer,
                MaterialTheme.colorScheme.onErrorContainer,
                if (state.current == null) stringResource(R.string.label_not_in_queue, c.scannedId) else stringResource(R.string.label_wrong_item, c.scannedId),
            )
            LabelCheck.RoomCode -> Triple(status.warningContainer, status.onWarningContainer, stringResource(R.string.label_room_code))
            LabelCheck.Foreign -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, stringResource(R.string.label_foreign))
        }
    }
    Surface(
        shape = RoundedCornerShape(Radius.r12),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.s200)
            .testTag("labelBanner")
            .semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Column(Modifier.padding(Spacing.s200)) {
            Text(text, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (error != null) {
                Button(onClick = onRetry, modifier = Modifier.padding(top = Spacing.s75).testTag("labelRetry")) {
                    Text(stringResource(R.string.card_retry))
                }
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 700)
@Composable
private fun LabelPreview() {
    InventarTheme {
        LabelVerificationScreen(
            state = LabelVerificationUiState(
                loadingQueue = false,
                queue = listOf(ItemSummary("AV-1", "Monitor Dell P2422H", "TTPU-AV-004311", status = AccountStatus.IN_WAREHOUSE)),
                current = ItemSummary("AV-1", "Monitor Dell P2422H", "TTPU-AV-004311", status = AccountStatus.IN_WAREHOUSE),
                check = LabelCheck.WrongItem("AV-2"),
            ),
            actions = LabelActions(),
            showCamera = false,
        )
    }
}

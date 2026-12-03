package uz.ttpu.inventar.android.ui.fault

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarDetailTopBar
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarSegmentTabs
import uz.ttpu.inventar.android.ui.components.SegmentTabItem
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.fault.Urgency
import uz.ttpu.inventar.presentation.fault.FaultReportViewModel
import uz.ttpu.inventar.presentation.fault.FaultStep
import uz.ttpu.inventar.presentation.fault.FaultUiState
import java.io.ByteArrayOutputStream

data class FaultActions(
    val onBack: () -> Unit = {},
    val onDescription: (String) -> Unit = {},
    val onUrgency: (Urgency) -> Unit = {},
    val onTakePhoto: () -> Unit = {},
    val onSend: () -> Unit = {},
)

/** K3.3 / FT-7.1 fault report for one item, opened from its card (`Mobile / Nosozlik xabari` Figma 16:1298). */
@Composable
fun FaultReportRoute(itemId: String, onBack: () -> Unit, viewModel: FaultReportViewModel = koinViewModel(key = "fault-$itemId")) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(itemId) { viewModel.start(itemId) }
    BackHandler(onBack = onBack)
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        viewModel.onPhoto(bmp?.let { ByteArrayOutputStream().apply { it.compress(Bitmap.CompressFormat.JPEG, 85, this) }.toByteArray() })
    }
    FaultReportScreen(
        state = state,
        actions = FaultActions(
            onBack = onBack,
            onDescription = viewModel::onDescriptionChanged,
            onUrgency = viewModel::onUrgencyChanged,
            onTakePhoto = { camera.launch(null) },
            onSend = viewModel::send,
        ),
    )
}

/**
 * Figma `Mobile / Nosozlik xabari` (`16:1298`):
 * - Detail top bar (`"Nosozlik xabari"` + `"QR orqali ochildi"`)
 * - Asset summary card with `40x40.dp` icon box + item name + GeistMono inventory number
 * - Green warranty banner card (`#EFF7F2`, `1.dp` `#1E874C` border)
 * - 3-way `"Shoshilinchlik"` segment tabs (`Past` / `O'rta` / `Yuqori`)
 * - `"Tavsif"` input (`testTag("faultDescription")`) + helper text
 * - `"Rasmlar"` `80x80.dp` photo tiles + `+ Qo'shish` tile (`testTag("faultPhoto")`)
 * - Bottom Primary Button `"Texnik xizmatga yuborish"` (`testTag("faultSend")`)
 */
@Composable
fun FaultReportScreen(state: FaultUiState, actions: FaultActions) {
    val s = InventarThemeExtras.status

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        InventarDetailTopBar(
            title = stringResource(R.string.fault_title),
            subtitle = stringResource(R.string.card_opened_via_qr),
            onBack = actions.onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.s250, vertical = Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
        ) {
            state.item?.let { c ->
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
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(Radius.r8)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tab_box),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s25),
                        ) {
                            Text(
                                text = c.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = listOfNotNull(c.inventoryNumber, c.roomName).joinToString(" · "),
                                style = InventoryNumberStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Green Warranty Banner Card (Figma 16:1298)
                Formatters.date(c.warrantyUntil)?.let { wDate ->
                    Surface(
                        color = s.successContainer,
                        contentColor = s.onSuccessContainer,
                        border = BorderStroke(1.dp, s.successBorder),
                        shape = RoundedCornerShape(Radius.r16),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(Spacing.s200),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_shield_check),
                                contentDescription = null,
                                tint = s.onSuccessContainer,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s25)) {
                                Text(
                                    text = stringResource(R.string.fault_warranty_banner, wDate),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = s.onSuccessContainer,
                                )
                                Text(
                                    text = stringResource(R.string.fault_warranty_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = s.onSuccessContainer,
                                )
                            }
                        }
                    }
                }
            }

            if (state.step == FaultStep.LOADING) {
                CircularProgressIndicator()
            }
            if (state.writtenOff) {
                Text(
                    text = stringResource(R.string.fault_written_off),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("faultWrittenOff"),
                )
            }

            when (state.step) {
                FaultStep.DONE -> state.receipt?.let { r ->
                    InventarCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("faultDone"),
                        containerColor = s.successContainer,
                        borderColor = s.successBorder,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                            Text(
                                text = stringResource(R.string.fault_done, r.ticketId),
                                style = MaterialTheme.typography.titleMedium,
                                color = s.onSuccessContainer,
                            )
                            if (r.underWarranty) {
                                Text(
                                    text = stringResource(R.string.fault_warranty, r.supplierContact.orEmpty()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = s.onSuccessContainer,
                                    modifier = Modifier.testTag("faultWarranty"),
                                )
                            }
                        }
                    }
                    InventarPrimaryButton(
                        text = stringResource(R.string.action_back),
                        onClick = actions.onBack,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> {
                    // Shoshilinchlik 3-way Segment Tabs (Figma 16:1298)
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                        Text(
                            text = stringResource(R.string.fault_urgency),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        InventarSegmentTabs(
                            items = listOf(
                                SegmentTabItem(Urgency.LOW, stringResource(R.string.fault_urgency_low), testTag = "urg_LOW"),
                                SegmentTabItem(Urgency.NORMAL, stringResource(R.string.fault_urgency_normal), testTag = "urg_NORMAL"),
                                SegmentTabItem(Urgency.HIGH, stringResource(R.string.fault_urgency_high), testTag = "urg_HIGH"),
                            ),
                            selected = state.urgency,
                            onSelect = actions.onUrgency,
                        )
                    }

                    // Tavsif Field + Helper Hint (Figma 16:1298)
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                        Text(
                            text = stringResource(R.string.fault_description_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = state.description,
                            onValueChange = actions.onDescription,
                            label = { Text(stringResource(R.string.fault_description)) },
                            minLines = 3,
                            shape = RoundedCornerShape(Radius.r8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("faultDescription"),
                        )
                        Text(
                            text = stringResource(R.string.fault_description_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Rasmlar Tile Row (Figma 16:1298)
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                        Text(
                            text = stringResource(R.string.fault_photos_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                            if (state.photo != null) {
                                Surface(
                                    shape = RoundedCornerShape(Radius.r12),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.size(80.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_camera),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(Radius.r12),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, s.secondaryBorder),
                                modifier = Modifier
                                    .size(80.dp)
                                    .clickable(onClick = actions.onTakePhoto)
                                    .testTag("faultPhoto"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(Spacing.s25),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_plus),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = stringResource(if (state.photo == null) R.string.fault_photo_add else R.string.fault_photo_added),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    state.error?.let {
                        Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("faultError"))
                    }
                }
            }
        }

        if (state.step != FaultStep.DONE) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = Spacing.s250, vertical = Spacing.s100),
            ) {
                InventarPrimaryButton(
                    text = stringResource(R.string.fault_submit_service),
                    onClick = actions.onSend,
                    enabled = state.canSend,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("faultSend"),
                )
            }
        }
    }
}

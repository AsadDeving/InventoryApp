package uz.ttpu.inventar.android.ui.writeoff

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarDetailTopBar
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.domain.item.AccountStatus
import uz.ttpu.inventar.domain.item.ItemCard
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.domain.writeoff.WriteOffReason
import uz.ttpu.inventar.domain.writeoff.WriteOffRules
import uz.ttpu.inventar.presentation.writeoff.WriteOffStep
import uz.ttpu.inventar.presentation.writeoff.WriteOffUiState
import uz.ttpu.inventar.presentation.writeoff.WriteOffViewModel
import java.io.ByteArrayOutputStream

data class WriteOffActions(
    val onBack: () -> Unit = {},
    val onReason: (WriteOffReason) -> Unit = {},
    val onDescription: (String) -> Unit = {},
    val onTakePhoto: () -> Unit = {},
    val onRemovePhotos: () -> Unit = {},
    val onSend: () -> Unit = {},
)

@StringRes
fun WriteOffReason.label(): Int = when (this) {
    WriteOffReason.UNUSABLE -> R.string.wo_reason_unusable
    WriteOffReason.OBSOLETE -> R.string.wo_reason_obsolete
    WriteOffReason.LOST -> R.string.wo_reason_lost
    WriteOffReason.STOLEN -> R.string.wo_reason_stolen
    WriteOffReason.EMERGENCY -> R.string.wo_reason_emergency
}

/** K5.3 / FT-11.1–11.2: write-off application opened from the item card. */
@Composable
fun WriteOffRoute(itemId: String, onBack: () -> Unit, viewModel: WriteOffViewModel = koinViewModel(key = "writeoff-$itemId")) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(itemId) { viewModel.start(itemId) }
    BackHandler(onBack = onBack)
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        bmp?.let { viewModel.addPhoto(ByteArrayOutputStream().apply { it.compress(Bitmap.CompressFormat.JPEG, 85, this) }.toByteArray()) }
    }
    WriteOffScreen(state, WriteOffActions(onBack, viewModel::onReason, viewModel::onDescription, { camera.launch(null) }, viewModel::removePhotos, viewModel::send))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriteOffScreen(state: WriteOffUiState, actions: WriteOffActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        InventarDetailTopBar(
            title = stringResource(R.string.wo_title),
            onBack = actions.onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s150),
        ) {
            state.item?.let {
                InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                        Text(it.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.primary)
                        Text(it.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (state.step == WriteOffStep.LOADING) CircularProgressIndicator()
            if (state.notAllowed) {
                Text(
                    text = stringResource(R.string.wo_not_allowed),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("woNotAllowed"),
                )
            }
            if (state.step == WriteOffStep.DONE) {
                InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                        Text(
                            text = stringResource(R.string.wo_done, state.applicationId.orEmpty()),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("woDone"),
                        )
                        Text(stringResource(R.string.wo_next_steps), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Button(onClick = actions.onBack, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_back))
                }
                return@Column
            }

            InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    Text(
                        text = stringResource(R.string.wo_reason),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                        WriteOffReason.entries.forEach { r ->
                            FilterChip(
                                selected = state.reason == r,
                                onClick = { actions.onReason(r) },
                                label = { Text(stringResource(r.label())) },
                                modifier = Modifier.testTag("woReason_${r.name}"),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = state.description,
                        onValueChange = actions.onDescription,
                        label = { Text(stringResource(R.string.wo_description, WriteOffRules.MIN_DESCRIPTION)) },
                        minLines = 3,
                        shape = RoundedCornerShape(Radius.r8),
                        modifier = Modifier.fillMaxWidth().testTag("woDescription"),
                    )
                    Text(
                        text = stringResource(
                            if (state.photoRequired) R.string.wo_photos_required else R.string.wo_photos_optional,
                            state.photoCount,
                            WriteOffRules.MAX_PHOTOS,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("woPhotoCount"),
                    )
                    OutlinedButton(
                        onClick = actions.onTakePhoto,
                        enabled = state.canAddPhoto,
                        modifier = Modifier.fillMaxWidth().testTag("woPhoto"),
                    ) {
                        Text(stringResource(R.string.fault_add_photo))
                    }
                    if (state.photoCount > 0) {
                        TextButton(onClick = actions.onRemovePhotos) {
                            Text(stringResource(R.string.wo_remove_photos))
                        }
                    }
                }
            }

            state.error?.let {
                Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("woError"))
            }
            Button(
                onClick = actions.onSend,
                enabled = state.canSend,
                shape = RoundedCornerShape(Radius.r8),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("woSend"),
            ) {
                if (state.step == WriteOffStep.SENDING) {
                    CircularProgressIndicator(Modifier.height(20.dp))
                } else {
                    Text(stringResource(R.string.fault_send))
                }
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun WriteOffPreview() {
    InventarTheme {
        WriteOffScreen(
            WriteOffUiState(
                step = WriteOffStep.FORM,
                item = ItemCard("A1", "Printer HP", "TTPU-AV-77", "Orgtexnika", status = AccountStatus.IN_USE, condition = TechCondition.UNUSABLE),
                reason = WriteOffReason.UNUSABLE,
                photoCount = 1,
            ),
            WriteOffActions(),
        )
    }
}

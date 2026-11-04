package uz.ttpu.inventar.android.ui.fault

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Spacing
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

/** K3.3 / FT-7.1 fault report for one item, opened from its card. */
@Composable
fun FaultReportRoute(itemId: String, onBack: () -> Unit, viewModel: FaultReportViewModel = koinViewModel(key = "fault-$itemId")) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(itemId) { viewModel.start(itemId) }
    BackHandler(onBack = onBack)
    // Thumbnail photo via the system camera: no extra permission or FileProvider needed.
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        viewModel.onPhoto(bmp?.let { ByteArrayOutputStream().apply { it.compress(Bitmap.CompressFormat.JPEG, 85, this) }.toByteArray() })
    }
    FaultReportScreen(
        state,
        FaultActions(onBack, viewModel::onDescriptionChanged, viewModel::onUrgencyChanged, { camera.launch(null) }, viewModel::send),
    )
}

@Composable
fun FaultReportScreen(state: FaultUiState, actions: FaultActions) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.s200),
        verticalArrangement = Arrangement.spacedBy(Spacing.s100),
    ) {
        TextButton(onClick = actions.onBack) { Text("← " + stringResource(R.string.action_back)) }
        Text(stringResource(R.string.fault_title), style = MaterialTheme.typography.titleMedium)
        state.item?.let {
            Text(it.name, style = MaterialTheme.typography.headlineSmall)
            Text(it.inventoryNumber, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.step == FaultStep.LOADING) CircularProgressIndicator()
        if (state.writtenOff) Text(stringResource(R.string.fault_written_off), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("faultWrittenOff"))

        when (state.step) {
            FaultStep.DONE -> state.receipt?.let { r ->
                Text(stringResource(R.string.fault_done, r.ticketId), style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("faultDone"))
                // FT-7.3: under warranty → show the supplier contact.
                if (r.underWarranty) Text(stringResource(R.string.fault_warranty, r.supplierContact.orEmpty()), modifier = Modifier.testTag("faultWarranty"))
                Button(onClick = actions.onBack, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_back)) }
            }
            else -> {
                OutlinedTextField(
                    value = state.description,
                    onValueChange = actions.onDescription,
                    label = { Text(stringResource(R.string.fault_description)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("faultDescription"),
                )
                Text(stringResource(R.string.fault_urgency), style = MaterialTheme.typography.labelMedium)
                val levels = listOf(Urgency.LOW to R.string.fault_urgency_low, Urgency.NORMAL to R.string.fault_urgency_normal, Urgency.HIGH to R.string.fault_urgency_high)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    levels.forEachIndexed { i, (u, label) ->
                        SegmentedButton(selected = state.urgency == u, onClick = { actions.onUrgency(u) }, shape = SegmentedButtonDefaults.itemShape(i, levels.size)) {
                            Text(stringResource(label), maxLines = 1)
                        }
                    }
                }
                OutlinedButton(onClick = actions.onTakePhoto, modifier = Modifier.fillMaxWidth().testTag("faultPhoto")) {
                    Text(stringResource(if (state.photo == null) R.string.fault_add_photo else R.string.fault_photo_added))
                }
                state.error?.let { Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("faultError")) }
                Button(onClick = actions.onSend, enabled = state.canSend, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("faultSend")) {
                    if (state.step == FaultStep.SENDING) CircularProgressIndicator(Modifier.height(20.dp)) else Text(stringResource(R.string.fault_send))
                }
            }
        }
    }
}

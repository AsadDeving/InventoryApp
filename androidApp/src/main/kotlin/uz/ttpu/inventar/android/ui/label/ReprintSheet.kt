package uz.ttpu.inventar.android.ui.label

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.domain.label.LabelContent
import uz.ttpu.inventar.presentation.label.ReprintUiState
import uz.ttpu.inventar.presentation.label.ReprintViewModel
import uz.ttpu.inventar.platform.PrinterInfo

/** K5.2 / FT-9.6: reprint a damaged label on the portable printer, with a reason. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReprintSheet(item: LabelContent, onClose: () -> Unit, viewModel: ReprintViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshPrinters() }
    LaunchedEffect(item) {
        viewModel.start(item)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }
    ModalBottomSheet(onDismissRequest = onClose) {
        ReprintContent(state, viewModel::select, viewModel::onReason, viewModel::print)
    }
}

@Composable
fun ReprintContent(state: ReprintUiState, onSelect: (PrinterInfo) -> Unit, onReason: (String) -> Unit, onPrint: () -> Unit) {
    Column(Modifier.padding(Spacing.s200), verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
        Text(stringResource(R.string.reprint_title), style = MaterialTheme.typography.titleMedium)
        state.item?.let { Text("${it.name} · ${it.inventoryNumber}", style = MaterialTheme.typography.bodySmall) }
        if (state.printers.isEmpty()) {
            Text(stringResource(R.string.reprint_no_printer), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("noPrinter"))
        }
        state.printers.forEach { p ->
            FilterChip(selected = state.selected == p, onClick = { onSelect(p) }, label = { Text(p.name) }, modifier = Modifier.testTag("printer_${p.address}"))
        }
        OutlinedTextField(
            value = state.reason,
            onValueChange = onReason,
            label = { Text(stringResource(R.string.reprint_reason)) },
            modifier = Modifier.fillMaxWidth().testTag("reprintReason"),
        )
        state.failure?.let { Text(stringResource(R.string.reprint_failed, it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("reprintError")) }
        if (state.done) {
            Text(stringResource(R.string.reprint_done), color = InventarThemeExtras.status.onSuccessContainer, modifier = Modifier.testTag("reprintDone"))
        }
        Button(onClick = onPrint, enabled = state.canPrint, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reprintPrint")) {
            if (state.printing) CircularProgressIndicator(Modifier.height(20.dp)) else Text(stringResource(R.string.reprint_print))
        }
    }
}

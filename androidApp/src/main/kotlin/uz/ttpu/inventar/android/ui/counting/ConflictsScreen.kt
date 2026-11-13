package uz.ttpu.inventar.android.ui.counting

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarDetailTopBar
import uz.ttpu.inventar.android.ui.item.label
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.Formatters
import uz.ttpu.inventar.domain.sync.SessionConflict
import uz.ttpu.inventar.presentation.counting.ConflictsUiState
import uz.ttpu.inventar.presentation.counting.ConflictsViewModel

/** K4.3 / FT-9.7: the chair picks the right version of an item two members recorded differently. */
@Composable
fun ConflictsRoute(sessionId: String, onBack: () -> Unit, viewModel: ConflictsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(sessionId) { viewModel.load(sessionId) }
    ConflictsScreen(state, onBack, onRefresh = { viewModel.load(sessionId) }, onChoose = viewModel::choose)
}

@Composable
fun ConflictsScreen(
    state: ConflictsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onChoose: (SessionConflict, String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        InventarDetailTopBar(
            title = stringResource(R.string.conflicts_title),
            onBack = onBack,
            trailing = {
                TextButton(onClick = onRefresh) { Text(stringResource(R.string.acc_refresh)) }
            },
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s100),
        ) {
            item {
                Text(
                    text = stringResource(R.string.conflicts_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.s100),
                )
                state.error?.let {
                    Text(it.text(), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("conflictsError"))
                }
            }
            if (state.loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(Spacing.s300), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (state.conflicts.isEmpty()) {
                item {
                    Text(stringResource(R.string.conflicts_none), modifier = Modifier.testTag("conflictsNone"))
                }
            }
            items(state.conflicts, key = { it.id }) { c ->
                InventarCard(
                    contentPadding = PaddingValues(Spacing.s200),
                    modifier = Modifier.fillMaxWidth().testTag("conflict_${c.id}"),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                        Text(c.itemName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        c.inventoryNumber?.let {
                            Text(it, style = InventoryNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        c.options.forEach { o ->
                            OutlinedButton(
                                onClick = { onChoose(c, o.id) },
                                enabled = state.busyId == null,
                                modifier = Modifier.fillMaxWidth().testTag("option_${o.id}"),
                            ) {
                                Text("${o.roomName} · ${stringResource(o.condition.label())} · ${o.memberName}, ${Formatters.date(o.scannedAt).orEmpty()}")
                            }
                        }
                    }
                }
            }
        }
    }
}

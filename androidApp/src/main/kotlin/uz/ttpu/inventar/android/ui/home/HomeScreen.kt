package uz.ttpu.inventar.android.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.feature.home.HomeUiState
import uz.ttpu.inventar.feature.home.HomeViewModel

/** Route = wiring (ViewModel from Koin). Screen = pure UI, previewable and testable without DI. */
@Composable
fun HomeRoute(viewModel: HomeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(state)
}

@Composable
fun HomeScreen(state: HomeUiState, modifier: Modifier = Modifier) {
    Scaffold(modifier = modifier) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(state.appName, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.testTag("appName"))
            Text(state.greeting, style = MaterialTheme.typography.titleMedium)
            Text(state.platformLine, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("platform"))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    InventarTheme {
        HomeScreen(HomeUiState(appName = "Raqamli inventar", greeting = "Salom!", platformLine = "Android 15 (API 35)"))
    }
}

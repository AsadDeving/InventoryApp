package uz.ttpu.inventar.android.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.android.ui.label.LabelVerificationRoute
import uz.ttpu.inventar.android.ui.labeling.InitialLabelingRoute
import uz.ttpu.inventar.android.ui.movement.IssueRoute
import uz.ttpu.inventar.domain.movement.MovementKind
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.presentation.home.HomeUiState
import uz.ttpu.inventar.presentation.home.HomeViewModel
import uz.ttpu.inventar.presentation.shell.MainTab
import uz.ttpu.inventar.presentation.shell.tabsFor
import uz.ttpu.inventar.android.ui.property.MyPropertyRoute
import uz.ttpu.inventar.android.ui.gate.GateRoute

/** Route = wiring (ViewModel from Koin). Screen = pure UI, previewable and testable without DI. */
@Composable
fun HomeRoute(user: User, viewModel: HomeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var labeling by rememberSaveable { mutableStateOf(false) }
    var initialLabeling by rememberSaveable { mutableStateOf(false) }
    var issuing by rememberSaveable { mutableStateOf(false) }
    var transferring by rememberSaveable { mutableStateOf(false) }
    var myProperty by rememberSaveable { mutableStateOf(false) }
    var gate by rememberSaveable { mutableStateOf(false) }
    if (gate) {
        BackHandler { gate = false }
        GateRoute()
        return
    }
    if (myProperty) {
        BackHandler { myProperty = false }
        MyPropertyRoute(onOpenTasks = { myProperty = false })
        return
    }
    if (transferring) {
        IssueRoute(onBack = { transferring = false }, kind = MovementKind.TRANSFER)
        return
    }
    if (issuing) {
        IssueRoute(onBack = { issuing = false })
        return
    }
    if (labeling) {
        LabelVerificationRoute(onBack = { labeling = false })
        return
    }
    if (initialLabeling) {
        InitialLabelingRoute(onBack = { initialLabeling = false })
        return
    }
    // FT-4.5 is the warehouse manager's job (TZ §4.3); admins can do it too.
    val canLabel = Role.WAREHOUSE_MANAGER in user.roles || Role.ADMIN in user.roles
    // TZ §12.2: initial labeling is done by the commission, with the warehouse.
    val canInitialLabel = canLabel || Role.COMMISSION_MEMBER in user.roles
    HomeScreen(
        state, user,
        onOpenLabeling = if (canLabel) ({ labeling = true }) else null,
        onOpenInitialLabeling = if (canInitialLabel) ({ initialLabeling = true }) else null,
        onOpenIssue = if (canLabel) ({ issuing = true }) else null,
        // FT-6.1: the responsible person or the department head starts a transfer.
        onOpenTransfer = if (user.roles.any { it == Role.RESPONSIBLE_PERSON || it == Role.DEPARTMENT_HEAD }) ({ transferring = true }) else null,
        // FT-14.1 is for everyone; commission members lose the tab to Counting (D11), so it lives here for them.
        onOpenMyProperty = if (MainTab.MY_PROPERTY !in tabsFor(user.roles)) ({ myProperty = true }) else null,
        // FT-6.5: a guard with other roles keeps the Scan tab, so the gate check is one tap from Home.
        onOpenGate = if (Role.SECURITY in user.roles && MainTab.GATE !in tabsFor(user.roles)) ({ gate = true }) else null,
    )
}

/** M1 placeholder home: real dashboard ("Sizga 2 ta buyum berildi", KPI cards) arrives with M2/M3. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    user: User,
    modifier: Modifier = Modifier,
    onOpenLabeling: (() -> Unit)? = null,
    onOpenInitialLabeling: (() -> Unit)? = null,
    onOpenIssue: (() -> Unit)? = null,
    onOpenTransfer: (() -> Unit)? = null,
    onOpenMyProperty: (() -> Unit)? = null,
    onOpenGate: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(Spacing.s200),
        verticalArrangement = Arrangement.spacedBy(Spacing.s75),
    ) {
        Text(state.appName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("appName"))
        Text(stringResource(R.string.home_greeting, user.fullName), style = MaterialTheme.typography.headlineSmall)
        user.department?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Text(state.platformLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("platform"))
        onOpenLabeling?.let {
            Button(onClick = it, modifier = Modifier.fillMaxWidth().padding(top = Spacing.s200).testTag("openLabeling")) {
                Text(stringResource(R.string.label_open))
            }
        }
        onOpenInitialLabeling?.let {
            Button(onClick = it, modifier = Modifier.fillMaxWidth().testTag("openInitialLabeling")) {
                Text(stringResource(R.string.il_open))
            }
        }
        onOpenIssue?.let {
            Button(onClick = it, modifier = Modifier.fillMaxWidth().testTag("openIssue")) {
                Text(stringResource(R.string.issue_open))
            }
        }
        onOpenTransfer?.let {
            Button(onClick = it, modifier = Modifier.fillMaxWidth().testTag("openTransfer")) {
                Text(stringResource(R.string.transfer_open))
            }
        }
        onOpenGate?.let {
            Button(onClick = it, modifier = Modifier.fillMaxWidth().testTag("openGate")) {
                Text(stringResource(R.string.home_gate))
            }
        }
        onOpenMyProperty?.let {
            Button(onClick = it, modifier = Modifier.fillMaxWidth().testTag("openMyProperty")) {
                Text(stringResource(R.string.home_my_property))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    InventarTheme {
        HomeScreen(
            HomeUiState(appName = "Raqamli inventar", greeting = "Salom!", platformLine = "Android 15 (API 35)"),
            User("u-42", "Jasur Karimov", null, "Kompyuter muhandisligi kafedrasi", emptySet(), 30),
        )
    }
}

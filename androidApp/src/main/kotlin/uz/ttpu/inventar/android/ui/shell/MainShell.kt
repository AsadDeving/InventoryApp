package uz.ttpu.inventar.android.ui.shell

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.approval.TasksRoute
import uz.ttpu.inventar.android.ui.counting.CountingRoute
import uz.ttpu.inventar.android.ui.fault.FaultReportRoute
import uz.ttpu.inventar.android.ui.gate.GateRoute
import uz.ttpu.inventar.android.ui.home.HomeRoute
import uz.ttpu.inventar.android.ui.item.ItemCardScreen
import uz.ttpu.inventar.android.ui.label.LabelVerificationRoute
import uz.ttpu.inventar.android.ui.labeling.InitialLabelingRoute
import uz.ttpu.inventar.android.ui.movement.IssueRoute
import uz.ttpu.inventar.android.ui.profile.ProfileRoute
import uz.ttpu.inventar.android.ui.property.MyPropertyRoute
import uz.ttpu.inventar.android.ui.scan.ScanRoute
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.writeoff.WriteOffRoute
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.domain.movement.MovementKind
import uz.ttpu.inventar.domain.push.PushDestination
import uz.ttpu.inventar.domain.scan.ScanTarget
import uz.ttpu.inventar.presentation.item.ItemCardViewModel
import uz.ttpu.inventar.presentation.shell.MainTab
import uz.ttpu.inventar.presentation.shell.ShellViewModel
import uz.ttpu.inventar.presentation.shell.tabsFor

internal data class TabSpec(@StringRes val label: Int, @DrawableRes val icon: Int, val milestone: String)

internal val MainTab.spec: TabSpec
    get() = when (this) {
        MainTab.HOME -> TabSpec(R.string.tab_home, R.drawable.ic_tab_home, "M2")
        MainTab.SCAN -> TabSpec(R.string.tab_scan, R.drawable.ic_tab_scan, "M2")
        MainTab.COUNTING -> TabSpec(R.string.tab_counting, R.drawable.ic_tab_counting, "M4")
        MainTab.GATE -> TabSpec(R.string.tab_gate, R.drawable.ic_tab_gate, "M3")
        MainTab.MY_PROPERTY -> TabSpec(R.string.tab_my_property, R.drawable.ic_tab_box, "M3")
        MainTab.TASKS -> TabSpec(R.string.tab_tasks, R.drawable.ic_tab_tasks, "M3")
        MainTab.PROFILE -> TabSpec(R.string.tab_profile, R.drawable.ic_tab_profile, "M1")
    }

private enum class ShellSubRoute {
    NONE,
    LABEL_VERIFICATION,
    INITIAL_LABELING,
    ISSUE,
    TRANSFER,
    COUNTING_OVERLAY,
    GATE_OVERLAY,
    MY_PROPERTY_OVERLAY,
    SCAN_OVERLAY,
}

/** Logged-in app: bottom navigation whose tabs depend on the user's roles (K1.4). */
@Composable
fun MainShell(
    user: User,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    onLockNow: () -> Unit = {},
    shellViewModel: ShellViewModel = koinViewModel(),
) {
    val tabs = remember(user.roles) { tabsFor(user.roles) }
    var selectedName by rememberSaveable { mutableStateOf(MainTab.HOME.name) }
    var subRoute by rememberSaveable { mutableStateOf(ShellSubRoute.NONE) }
    val selected = tabs.firstOrNull { it.name == selectedName } ?: MainTab.HOME

    // K3.6: a tapped notification (FT-13.x) switches to its tab; item notifications open the card on top.
    val shell by shellViewModel.state.collectAsStateWithLifecycle()
    var pushItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var pushSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(shell.destination) {
        val dest = shell.destination ?: return@LaunchedEffect
        subRoute = ShellSubRoute.NONE
        selectedName = shellViewModel.tabFor(dest, tabs).name
        if (dest is PushDestination.Item) pushItemId = dest.itemId
        if (dest is PushDestination.CountingSession) pushSessionId = dest.sessionId
        shellViewModel.consumed()
    }
    NotificationPermissionRequest()
    pushItemId?.let { id ->
        PushItemCard(id, onClose = { pushItemId = null })
        return
    }

    val openTabOrOverlay: (MainTab, ShellSubRoute) -> Unit = { tab, fallback ->
        if (tab in tabs) {
            subRoute = ShellSubRoute.NONE
            selectedName = tab.name
        } else {
            subRoute = fallback
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == selected && subRoute == ShellSubRoute.NONE,
                            onClick = {
                                subRoute = ShellSubRoute.NONE
                                selectedName = tab.name
                            },
                            icon = { Icon(painterResource(tab.spec.icon), contentDescription = null) },
                            label = { Text(stringResource(tab.spec.label), style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            // Tabs never take keyboard focus: a Bluetooth scanner's Enter must not switch tabs
                            // (bug seen on a Galaxy S22). Touch and TalkBack still work.
                            modifier = Modifier.focusProperties { canFocus = false }.testTag("tab_${tab.name}"),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (subRoute) {
                ShellSubRoute.LABEL_VERIFICATION -> LabelVerificationRoute(onBack = { subRoute = ShellSubRoute.NONE })
                ShellSubRoute.INITIAL_LABELING -> InitialLabelingRoute(onBack = { subRoute = ShellSubRoute.NONE })
                ShellSubRoute.ISSUE -> IssueRoute(onBack = { subRoute = ShellSubRoute.NONE }, kind = MovementKind.ISSUE)
                ShellSubRoute.TRANSFER -> IssueRoute(onBack = { subRoute = ShellSubRoute.NONE }, kind = MovementKind.TRANSFER)
                ShellSubRoute.COUNTING_OVERLAY -> {
                    BackHandler { subRoute = ShellSubRoute.NONE }
                    CountingRoute(openSessionId = pushSessionId, onSessionOpened = { pushSessionId = null })
                }
                ShellSubRoute.GATE_OVERLAY -> {
                    BackHandler { subRoute = ShellSubRoute.NONE }
                    GateRoute()
                }
                ShellSubRoute.MY_PROPERTY_OVERLAY -> {
                    BackHandler { subRoute = ShellSubRoute.NONE }
                    MyPropertyRoute(onOpenTasks = {
                        subRoute = ShellSubRoute.NONE
                        selectedName = MainTab.TASKS.name
                    })
                }
                ShellSubRoute.SCAN_OVERLAY -> {
                    BackHandler { subRoute = ShellSubRoute.NONE }
                    ScanRoute()
                }
                ShellSubRoute.NONE -> when (selected) {
                    MainTab.HOME -> HomeRoute(
                        user = user,
                        onOpenLabeling = { subRoute = ShellSubRoute.LABEL_VERIFICATION },
                        onOpenInitialLabeling = { subRoute = ShellSubRoute.INITIAL_LABELING },
                        onOpenIssue = { subRoute = ShellSubRoute.ISSUE },
                        onOpenTransfer = { subRoute = ShellSubRoute.TRANSFER },
                        onOpenGate = { openTabOrOverlay(MainTab.GATE, ShellSubRoute.GATE_OVERLAY) },
                        onOpenMyProperty = { openTabOrOverlay(MainTab.MY_PROPERTY, ShellSubRoute.MY_PROPERTY_OVERLAY) },
                        onOpenScan = { openTabOrOverlay(MainTab.SCAN, ShellSubRoute.SCAN_OVERLAY) },
                        onOpenFault = { openTabOrOverlay(MainTab.MY_PROPERTY, ShellSubRoute.MY_PROPERTY_OVERLAY) },
                        onOpenCounting = { openTabOrOverlay(MainTab.COUNTING, ShellSubRoute.COUNTING_OVERLAY) },
                        onOpenTasks = { openTabOrOverlay(MainTab.TASKS, ShellSubRoute.NONE) },
                    )
                    MainTab.SCAN -> ScanRoute()
                    MainTab.MY_PROPERTY -> MyPropertyRoute(onOpenTasks = { selectedName = MainTab.TASKS.name })
                    MainTab.GATE -> GateRoute()
                    MainTab.COUNTING -> CountingRoute(openSessionId = pushSessionId, onSessionOpened = { pushSessionId = null })
                    MainTab.TASKS -> TasksRoute(
                        onOpenCounting = { sessionId ->
                            if (sessionId != null) pushSessionId = sessionId
                            openTabOrOverlay(MainTab.COUNTING, ShellSubRoute.COUNTING_OVERLAY)
                        },
                    )
                    MainTab.PROFILE -> ProfileRoute(user = user, onLogout = onLogout, onLockNow = onLockNow)
                }
            }
        }
    }
}

/** Item card opened from a notification (e.g. FT-13.8 "Qidiruvda"). */
@Composable
private fun PushItemCard(itemId: String, onClose: () -> Unit, viewModel: ItemCardViewModel = koinViewModel()) {
    val card by viewModel.state.collectAsStateWithLifecycle()
    var faultItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var writeOffItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var transferItemId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(itemId) { viewModel.open(ScanTarget.Item(itemId)) }
    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        when {
            writeOffItemId != null -> WriteOffRoute(itemId = writeOffItemId!!, onBack = { writeOffItemId = null })
            faultItemId != null -> FaultReportRoute(itemId = faultItemId!!, onBack = { faultItemId = null })
            transferItemId != null -> IssueRoute(kind = MovementKind.TRANSFER, initialItemId = transferItemId, onBack = { transferItemId = null })
            else -> {
                BackHandler(onBack = onClose)
                ItemCardScreen(
                    state = card,
                    onBack = { viewModel.close(); onClose() },
                    onChoose = viewModel::choose,
                    onRetry = viewModel::retry,
                    onReportFault = { faultItemId = it },
                    onWriteOff = { writeOffItemId = it },
                    onTransfer = { transferItemId = it },
                )
            }
        }
    }
}

/** Android 13+: ask once for notification permission after login (K3.6). Denial is fine: Tasks still lists everything. */
@Composable
private fun NotificationPermissionRequest() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun MainShellPreview() {
    InventarTheme {
        MainShell(
            user = User("u-42", "Jasur Karimov", null, "Kompyuter muhandisligi kafedrasi", setOf(Role.RESPONSIBLE_PERSON), 30),
            onLogout = {},
        )
    }
}

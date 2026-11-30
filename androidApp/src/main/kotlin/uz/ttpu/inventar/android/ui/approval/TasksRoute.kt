package uz.ttpu.inventar.android.ui.approval

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarPillBadge
import uz.ttpu.inventar.android.ui.components.InventarSegmentTabs
import uz.ttpu.inventar.android.ui.components.InventarTopBar
import uz.ttpu.inventar.android.ui.components.NotificationsSheet
import uz.ttpu.inventar.android.ui.components.SegmentTabItem
import uz.ttpu.inventar.android.ui.movement.AcceptanceActions
import uz.ttpu.inventar.android.ui.movement.AcceptanceScreen
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.domain.approval.ApprovalType
import uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel
import uz.ttpu.inventar.presentation.approval.ApprovalsViewModel
import uz.ttpu.inventar.presentation.counting.CountingViewModel

private enum class TasksSegment { APPROVALS, COUNTING, REPAIR }

/**
 * Figma `Mobile / Vazifalar` (`65:5226`):
 * - Top bar `"Vazifalar"` + `"N ta tasdiq, M ta sanoq xonasi"` subtitle + Bell icon
 * - 3-way Segmented Tabs (`Tasdiqlash`, `Sanoq`, `Ta'mir`)
 * - Approvals & Pending Acceptances list with one-tap approve/confirm or reject
 */
@Composable
fun TasksRoute(
    onOpenCounting: (String?) -> Unit = {},
    acceptances: AcceptanceViewModel = koinViewModel(),
    approvals: ApprovalsViewModel = koinViewModel(),
    counting: CountingViewModel = koinViewModel(),
) {
    val accState by acceptances.state.collectAsStateWithLifecycle()
    val apprState by approvals.state.collectAsStateWithLifecycle()
    val countState by counting.state.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(TasksSegment.APPROVALS) }
    var showNotifications by remember { mutableStateOf(false) }

    val totalApprovals = apprState.items.size + accState.pending.size
    val totalRooms = countState.rooms.size.coerceAtLeast(countState.sessions.size)
    val repairApprovals = remember(apprState.items) {
        apprState.items.filter { it.type == ApprovalType.REPAIR_RETURN }
    }

    val apprActions = ApprovalActions(
        onApprove = approvals::approve,
        onStartReject = approvals::startReject,
        onReason = approvals::onReason,
        onCancelReject = approvals::cancelReject,
        onReject = approvals::reject,
        onRefresh = approvals::refresh,
    )

    if (showNotifications) {
        NotificationsSheet(
            approvals = apprState.items,
            acceptances = accState.pending,
            onDismiss = { showNotifications = false },
            onOpenTasks = { showNotifications = false },
        )
    }

    ApprovalRejectDialog(apprState, apprActions)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        InventarTopBar(
            title = stringResource(R.string.tab_tasks),
            subtitle = stringResource(R.string.tasks_subtitle_summary, totalApprovals, totalRooms),
            onNotificationClick = { showNotifications = true },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.s250, vertical = Spacing.s100),
        ) {
            InventarSegmentTabs(
                items = listOf(
                    SegmentTabItem(TasksSegment.APPROVALS, stringResource(R.string.tasks_tab_approvals), totalApprovals, "tasksTab_APPROVALS"),
                    SegmentTabItem(TasksSegment.COUNTING, stringResource(R.string.tasks_tab_counting), totalRooms, "tasksTab_COUNTING"),
                    SegmentTabItem(TasksSegment.REPAIR, stringResource(R.string.tasks_tab_repair), repairApprovals.size, "tasksTab_REPAIR"),
                ),
                selected = selectedTab,
                onSelect = { selectedTab = it },
            )
        }

        when (selectedTab) {
            TasksSegment.APPROVALS -> {
                AcceptanceScreen(
                    state = accState,
                    actions = AcceptanceActions(
                        onSelect = acceptances::select,
                        onClose = acceptances::close,
                        onStartConfirm = acceptances::startConfirm,
                        onSignWithEimzo = acceptances::confirmWithEimzo,
                        onCode = acceptances::onCodeChanged,
                        onConfirm = acceptances::confirm,
                        onStartReject = acceptances::startReject,
                        onReason = acceptances::onReasonChanged,
                        onReject = acceptances::reject,
                        onRefresh = {
                            acceptances.refresh()
                            approvals.refresh()
                        },
                    ),
                    header = { approvalsSection(apprState, apprActions) },
                )
            }
            TasksSegment.COUNTING -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.s250, vertical = Spacing.s100),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s100),
                ) {
                    if (countState.sessions.isEmpty()) {
                        Text(
                            text = stringResource(R.string.count_no_sessions),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        countState.sessions.forEach { session ->
                            InventarCard(
                                onClick = { onOpenCounting(session.id) },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(Spacing.s200),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s25)) {
                                        Text(
                                            text = session.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${session.startsOn} – ${session.endsOn}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    InventarPillBadge(
                                        text = stringResource(if (session.downloaded) R.string.count_downloaded else R.string.count_tap_to_download),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                    countState.rooms.forEach { room ->
                        val ratio = if (room.expected > 0) room.found.toFloat() / room.expected.toFloat() else 0f
                        InventarCard(
                            onClick = { onOpenCounting(countState.session?.id) },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(Spacing.s200),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = listOfNotNull(room.building, room.name).joinToString(" · "),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                    InventarPillBadge(
                                        text = "${room.found} / ${room.expected}",
                                        containerColor = if (room.finished) InventarThemeExtras.status.successContainer else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (room.finished) InventarThemeExtras.status.onSuccessContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip( androidx.compose.foundation.shape.RoundedCornerShape(Radius.full)),
                                )
                            }
                        }
                    }
                }
            }
            TasksSegment.REPAIR -> {
                AcceptanceScreen(
                    state = accState.copy(pending = emptyList()),
                    actions = AcceptanceActions(),
                    header = {
                        approvalsSection(
                            state = apprState.copy(items = repairApprovals),
                            actions = apprActions,
                        )
                    },
                )
            }
        }
    }
}

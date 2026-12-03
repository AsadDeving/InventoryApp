package uz.ttpu.inventar.android.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarPillBadge
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarTopBar
import uz.ttpu.inventar.android.ui.components.NotificationsSheet
import uz.ttpu.inventar.android.ui.components.QuickActionCard
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.presentation.home.HomeUiState
import uz.ttpu.inventar.presentation.home.HomeViewModel

@Composable
fun HomeRoute(
    user: User,
    onOpenLabeling: () -> Unit = {},
    onOpenInitialLabeling: () -> Unit = {},
    onOpenIssue: () -> Unit = {},
    onOpenTransfer: () -> Unit = {},
    onOpenGate: () -> Unit = {},
    onOpenMyProperty: () -> Unit = {},
    onOpenScan: () -> Unit = {},
    onOpenFault: () -> Unit = {},
    onOpenCounting: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showNotifications by remember { mutableStateOf(false) }

    if (showNotifications) {
        NotificationsSheet(
            approvals = state.pendingApprovals,
            acceptances = state.pendingAcceptances,
            onDismiss = { showNotifications = false },
            onOpenTasks = onOpenTasks,
        )
    }

    HomeScreen(
        state = state,
        user = user,
        onOpenLabeling = onOpenLabeling,
        onOpenInitialLabeling = onOpenInitialLabeling,
        onOpenIssue = onOpenIssue,
        onOpenTransfer = onOpenTransfer,
        onOpenGate = onOpenGate,
        onOpenMyProperty = onOpenMyProperty,
        onOpenScan = onOpenScan,
        onOpenFault = onOpenFault,
        onOpenCounting = onOpenCounting,
        onOpenTasks = onOpenTasks,
        onOpenNotifications = { showNotifications = true },
    )
}

/**
 * Figma `Mobile / Asosiy` (`65:5115`):
 * - Greeting header (`Xayrli tong, <FirstName>`) + department/role subtitle + Bell icon
 * - Active inventory session card (`#F0F3FB` container, `1.dp` `#2457C5` stroke) with progress bar & `"Sanoqni davom ettirish"` button
 * - 2×2 Quick Actions grid (`Skanerlash`, `Nosozlik xabari`, `Ko'chirish`, `Mening mulkim`) + role tools
 * - `"Tasdiq kutilmoqda"` card with count badge and pending rows
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    user: User,
    onOpenLabeling: () -> Unit = {},
    onOpenInitialLabeling: () -> Unit = {},
    onOpenIssue: () -> Unit = {},
    onOpenTransfer: () -> Unit = {},
    onOpenGate: () -> Unit = {},
    onOpenMyProperty: () -> Unit = {},
    onOpenScan: () -> Unit = {},
    onOpenFault: () -> Unit = {},
    onOpenCounting: () -> Unit = {},
    onOpenTasks: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
) {
    val firstName = remember(user.fullName) {
        user.fullName.trim().substringBefore(' ').ifBlank { user.fullName }
    }
    val subtitle = remember(user.department, user.position) {
        listOfNotNull(user.department, user.position).joinToString(" · ")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        InventarTopBar(
            title = stringResource(R.string.home_greeting_morning, firstName),
            subtitle = subtitle.ifBlank { state.greeting },
            onNotificationClick = onOpenNotifications,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.s250, vertical = Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
        ) {
            // Active inventory counting banner card (Figma 65:5115)
            val session = state.activeSession
            if (session != null || Role.COMMISSION_MEMBER in user.roles) {
                val assignedCount = state.assignedRooms.size
                val finishedRooms = state.assignedRooms.count { it.finished }
                val progress = if (assignedCount > 0) finishedRooms.toFloat() / assignedCount.toFloat() else 0f

                InventarCard(
                    modifier = Modifier.fillMaxWidth(),
                    radius = Radius.r16,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    borderColor = InventarThemeExtras.status.infoBorder,
                    contentPadding = PaddingValues(Spacing.s200),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                        Text(
                            text = pluralStringResource(R.plurals.home_active_inventory, assignedCount, assignedCount),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.home_active_inventory_sub,
                                session?.name ?: stringResource(R.string.tab_counting),
                                finishedRooms,
                                assignedCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = InventarThemeExtras.status.textSecondary,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(Radius.full)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        )
                        InventarPrimaryButton(
                            text = stringResource(R.string.home_continue_counting),
                            onClick = onOpenCounting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("openCounting"),
                            height = 44.dp,
                        )
                    }
                }
            }

            // 2×2 Primary Quick Actions Grid (Figma 65:5115)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                ) {
                    QuickActionCard(
                        title = stringResource(R.string.home_quick_scan),
                        iconRes = R.drawable.ic_tab_scan,
                        onClick = onOpenScan,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("openScan"),
                    )
                    QuickActionCard(
                        title = stringResource(R.string.home_quick_fault),
                        iconRes = R.drawable.ic_wrench,
                        onClick = onOpenFault,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("openFault"),
                        iconTint = MaterialTheme.colorScheme.onSurface,
                        iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                ) {
                    QuickActionCard(
                        title = stringResource(R.string.home_quick_transfer),
                        iconRes = R.drawable.ic_arrows_left_right,
                        onClick = onOpenTransfer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("openTransfer"),
                        iconTint = MaterialTheme.colorScheme.onSurface,
                        iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    QuickActionCard(
                        title = stringResource(R.string.home_quick_property),
                        iconRes = R.drawable.ic_tab_box,
                        onClick = onOpenMyProperty,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("openMyProperty"),
                        iconTint = MaterialTheme.colorScheme.onSurface,
                        iconBackground = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                // Role-specific quick action tiles (Decision A4)
                val roleActions = buildList<Triple<String, Int, Pair<String, () -> Unit>>> {
                    if (Role.WAREHOUSE_MANAGER in user.roles) {
                        add(Triple(stringResource(R.string.label_open), R.drawable.ic_tab_scan, "openLabeling" to onOpenLabeling))
                        add(Triple(stringResource(R.string.issue_open), R.drawable.ic_truck, "openIssue" to onOpenIssue))
                    }
                    if (Role.COMMISSION_MEMBER in user.roles || Role.WAREHOUSE_MANAGER in user.roles) {
                        add(Triple(stringResource(R.string.il_open), R.drawable.ic_tab_counting, "openInitialLabeling" to onOpenInitialLabeling))
                    }
                    if (Role.SECURITY in user.roles) {
                        add(Triple(stringResource(R.string.home_gate), R.drawable.ic_tab_gate, "openGate" to onOpenGate))
                    }
                }
                roleActions.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                    ) {
                        pair.forEach { (label, icon, tagAndAction) ->
                            QuickActionCard(
                                title = label,
                                iconRes = icon,
                                onClick = tagAndAction.second,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(tagAndAction.first),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // "Tasdiq kutilmoqda" card (Figma 65:5115)
            InventarCard(
                modifier = Modifier.fillMaxWidth(),
                radius = Radius.r16,
                contentPadding = PaddingValues(0.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.s200, vertical = Spacing.s100),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_pending_approvals),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    InventarPillBadge(
                        text = state.totalPendingTasks.toString(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                if (state.pendingAcceptances.isEmpty() && state.pendingApprovals.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_pending_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Spacing.s200),
                    )
                } else {
                    state.pendingAcceptances.take(3).forEachIndexed { idx, acc ->
                        if (idx > 0) {
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        PendingTaskRow(
                            iconRes = R.drawable.ic_truck,
                            title = "${acc.item.name} · ${acc.room.name}",
                            subtitle = acc.fromName,
                            onClick = onOpenTasks,
                        )
                    }
                    state.pendingApprovals.take(3).forEachIndexed { idx, appr ->
                        if (idx > 0 || state.pendingAcceptances.isNotEmpty()) {
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        PendingTaskRow(
                            iconRes = R.drawable.ic_arrows_left_right,
                            title = appr.title,
                            subtitle = listOfNotNull(appr.item?.name, appr.requestedBy).joinToString(" · "),
                            onClick = onOpenTasks,
                        )
                    }
                }
            }

            // App & platform footer metadata (keeps HomeScreenTest contract intact)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.s50),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.appName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("appName"),
                )
                Text(
                    text = state.platformLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("platform"),
                )
            }
        }
    }
}

@Composable
private fun PendingTaskRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.s200, vertical = Spacing.s100),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(Radius.r8)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.s25)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "→",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

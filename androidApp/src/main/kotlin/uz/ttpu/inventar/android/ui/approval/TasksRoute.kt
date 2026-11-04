package uz.ttpu.inventar.android.ui.approval

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.ui.movement.AcceptanceActions
import uz.ttpu.inventar.android.ui.movement.AcceptanceScreen
import uz.ttpu.inventar.presentation.acceptance.AcceptanceViewModel
import uz.ttpu.inventar.presentation.approval.ApprovalsViewModel

/**
 * Vazifalar tab (K3.4, FT-14.2): every request waiting on me in one list —
 * approvals (one tap) on top, then items issued or transferred to me (code confirmation, FT-5.3).
 */
@Composable
fun TasksRoute(
    acceptance: AcceptanceViewModel = koinViewModel(),
    approvals: ApprovalsViewModel = koinViewModel(),
) {
    val acc by acceptance.state.collectAsStateWithLifecycle()
    val appr by approvals.state.collectAsStateWithLifecycle()
    AcceptanceScreen(
        acc,
        AcceptanceActions(
            onRefresh = { acceptance.refresh(); approvals.refresh() },
            onSelect = acceptance::select,
            onClose = acceptance::close,
            onStartConfirm = acceptance::startConfirm,
            onCode = acceptance::onCodeChanged,
            onConfirm = acceptance::confirm,
            onStartReject = acceptance::startReject,
            onReason = acceptance::onReasonChanged,
            onReject = acceptance::reject,
        ),
        header = {
            approvalsSection(
                appr,
                ApprovalActions(approvals::approve, approvals::startReject, approvals::cancelReject, approvals::onReason, approvals::reject),
            )
        },
    )
}

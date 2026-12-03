package uz.ttpu.inventar.android.ui.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.AppLanguage
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarPillBadge
import uz.ttpu.inventar.android.ui.components.InventarSecondaryButton
import uz.ttpu.inventar.android.ui.components.InventarSegmentTabs
import uz.ttpu.inventar.android.ui.components.InventarToggleRow
import uz.ttpu.inventar.android.ui.components.InventarTopBar
import uz.ttpu.inventar.android.ui.components.SegmentTabItem
import uz.ttpu.inventar.android.ui.currentLanguage
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.i18n.Language
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.User
import uz.ttpu.inventar.presentation.profile.ProfileUiState
import uz.ttpu.inventar.presentation.profile.ProfileViewModel

data class ProfileActions(
    val onToggleInApp: (Boolean) -> Unit = {},
    val onToggleTelegram: (Boolean) -> Unit = {},
    val onToggleEmail: (Boolean) -> Unit = {},
    val onTogglePin: (Boolean) -> Unit = {},
    val onToggleBiometric: (Boolean) -> Unit = {},
    val onChangePin: (String) -> Unit = {},
    val onLockNow: () -> Unit = {},
    val onRefreshOffline: () -> Unit = {},
)

@StringRes
internal fun Role.label(): Int = when (this) {
    Role.ADMIN -> R.string.role_admin
    Role.WAREHOUSE_MANAGER -> R.string.role_warehouse_manager
    Role.ACCOUNTANT -> R.string.role_accountant
    Role.FINANCE -> R.string.role_finance
    Role.DEPARTMENT_HEAD -> R.string.role_department_head
    Role.RESPONSIBLE_PERSON -> R.string.role_responsible_person
    Role.COMMISSION_MEMBER -> R.string.role_commission_member
    Role.TECHNICIAN -> R.string.role_technician
    Role.SECURITY -> R.string.role_security
    Role.MANAGEMENT -> R.string.role_management
}

@StringRes
private fun Language.label(): Int = when (this) {
    Language.UZ -> R.string.language_uz
    Language.RU -> R.string.language_ru
    Language.EN -> R.string.language_en
}

@Composable
fun ProfileRoute(
    user: User,
    onLogout: () -> Unit,
    onLockNow: () -> Unit = {},
    viewModel: ProfileViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProfileScreen(
        user = user,
        onLogout = onLogout,
        state = state,
        actions = ProfileActions(
            onToggleInApp = viewModel::onToggleInApp,
            onToggleTelegram = viewModel::onToggleTelegram,
            onToggleEmail = viewModel::onToggleEmail,
            onTogglePin = viewModel::onTogglePin,
            onToggleBiometric = viewModel::onToggleBiometric,
            onChangePin = viewModel::onChangePin,
            onLockNow = onLockNow,
            onRefreshOffline = viewModel::onRefreshOfflineCache,
        ),
    )
}

/**
 * Figma `Mobile / Profil` (`65:5331`):
 * - Top bar `"Profil"` + `"Shaxsiy sozlamalar va xavfsizlik"`
 * - User card with 48x48dp `#1C9C83` circular initials avatar, name, department/position, and role pill badges
 * - `Til` card with 3-way `InventarSegmentTabs` (`O'zbekcha`, `Русский`, `English`, preserving `language_${tag}` testTags)
 * - `Bildirishnoma kanallari` card with `InventarToggleRow`s
 * - `Xavfsizlik` card with PIN & Biometric toggles
 * - `Internetsiz rejim` card with offline session/outbox counts + refresh button
 * - Full-width `"Chiqish"` secondary button (`testTag("logout")`)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    user: User,
    onLogout: () -> Unit,
    onLanguage: (Language) -> Unit = AppLanguage::set,
    state: ProfileUiState = ProfileUiState(),
    actions: ProfileActions = ProfileActions(),
) {
    val current = currentLanguage()
    val status = InventarThemeExtras.status
    val initials = user.fullName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
        .ifEmpty { "U" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = Spacing.s300),
    ) {
        InventarTopBar(
            title = stringResource(R.string.tab_profile),
            subtitle = stringResource(R.string.profile_subtitle),
            showBell = false,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.s200),
            verticalArrangement = Arrangement.spacedBy(Spacing.s150),
        ) {
            // 1. User Profile Card
            InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s150)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s150),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(status.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(Spacing.s25),
                        ) {
                            Text(
                                text = user.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val subline = listOfNotNull(user.position, user.department).joinToString(" · ")
                            if (subline.isNotBlank()) {
                                Text(
                                    text = subline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (user.roles.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s75)) {
                            Text(
                                text = stringResource(R.string.profile_roles),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(Spacing.s75),
                                verticalArrangement = Arrangement.spacedBy(Spacing.s75),
                            ) {
                                user.roles.sorted().forEach { role ->
                                    InventarPillBadge(
                                        text = stringResource(role.label()),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Language Card (`Til`)
            InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    Text(
                        text = stringResource(R.string.profile_language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val languages = Language.entries
                    InventarSegmentTabs(
                        items = languages.map { lang ->
                            SegmentTabItem(
                                value = lang,
                                label = stringResource(lang.label()),
                                testTag = "language_${lang.tag}",
                            )
                        },
                        selected = current,
                        onSelect = { onLanguage(it) },
                    )
                }
            }

            // 3. Notification Channels Card (`Bildirishnoma kanallari`)
            InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Text(
                        text = stringResource(R.string.profile_channels_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    InventarToggleRow(
                        label = stringResource(R.string.profile_channel_in_app),
                        checked = state.settings.notifyInApp,
                        onCheckedChange = actions.onToggleInApp,
                        testTag = "toggle_in_app",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InventarToggleRow(
                        label = stringResource(R.string.profile_channel_telegram),
                        checked = state.settings.notifyTelegram,
                        onCheckedChange = actions.onToggleTelegram,
                        testTag = "toggle_telegram",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InventarToggleRow(
                        label = stringResource(R.string.profile_channel_email),
                        checked = state.settings.notifyEmail,
                        onCheckedChange = actions.onToggleEmail,
                        testTag = "toggle_email",
                    )
                }
            }

            // 4. Security Card (`Xavfsizlik`)
            InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Text(
                        text = stringResource(R.string.profile_security_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    InventarToggleRow(
                        label = stringResource(R.string.profile_pin_quick),
                        checked = state.settings.pinEnabled,
                        onCheckedChange = actions.onTogglePin,
                        testTag = "toggle_pin",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InventarToggleRow(
                        label = stringResource(R.string.profile_biometric),
                        checked = state.settings.biometricEnabled,
                        onCheckedChange = actions.onToggleBiometric,
                        testTag = "toggle_biometric",
                    )
                    if (state.settings.pinEnabled) {
                        var showPinDialog by rememberSaveable { mutableStateOf(false) }
                        var newPin by rememberSaveable { mutableStateOf("") }
                        var pinSaved by rememberSaveable { mutableStateOf(false) }

                        if (showPinDialog) {
                            AlertDialog(
                                onDismissRequest = {
                                    showPinDialog = false
                                    newPin = ""
                                },
                                title = { Text(stringResource(R.string.profile_pin_dialog_title)) },
                                text = {
                                    OutlinedTextField(
                                        value = newPin,
                                        onValueChange = { value ->
                                            val digits = value.filter { it.isDigit() }.take(4)
                                            newPin = digits
                                        },
                                        label = { Text(stringResource(R.string.profile_pin_dialog_label)) },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        modifier = Modifier.fillMaxWidth().testTag("newPinInput"),
                                    )
                                },
                                confirmButton = {
                                    TextButton(
                                        enabled = newPin.length == 4,
                                        onClick = {
                                            actions.onChangePin(newPin)
                                            showPinDialog = false
                                            newPin = ""
                                            pinSaved = true
                                        },
                                    ) {
                                        Text(stringResource(R.string.count_save))
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = {
                                        showPinDialog = false
                                        newPin = ""
                                    }) {
                                        Text(stringResource(R.string.il_cancel))
                                    }
                                },
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                        ) {
                            InventarSecondaryButton(
                                text = stringResource(R.string.profile_change_pin),
                                onClick = {
                                    pinSaved = false
                                    showPinDialog = true
                                },
                                height = 40.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "changePinBtn",
                            )
                            InventarSecondaryButton(
                                text = stringResource(R.string.profile_lock_now),
                                onClick = actions.onLockNow,
                                height = 40.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "lockNowBtn",
                            )
                        }
                        if (pinSaved) {
                            Text(
                                text = stringResource(R.string.profile_pin_saved),
                                style = MaterialTheme.typography.bodySmall,
                                color = status.onSuccessContainer,
                            )
                        }
                    }
                }
            }

            // 5. Offline Mode Card (`Internetsiz rejim`)
            InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.profile_offline_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        InventarPillBadge(
                            text = stringResource(
                                R.string.profile_offline_status,
                                state.downloadedSessions,
                                state.pendingUploads.toInt(),
                            ),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    InventarSecondaryButton(
                        text = stringResource(R.string.profile_offline_refresh),
                        onClick = actions.onRefreshOffline,
                        enabled = !state.syncing,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "profileRefreshOffline",
                    )
                }
            }

            // 6. Sign Out Button (`Chiqish`)
            InventarSecondaryButton(
                text = stringResource(R.string.profile_logout),
                onClick = onLogout,
                leadingIcon = R.drawable.ic_sign_out,
                modifier = Modifier.fillMaxWidth(),
                testTag = "logout",
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun ProfilePreview() {
    InventarTheme {
        ProfileScreen(
            user = User(
                id = "u-1",
                fullName = "Jasur Karimov",
                position = "Katta o'qituvchi",
                department = "Kompyuter muhandisligi kafedrasi",
                roles = setOf(Role.RESPONSIBLE_PERSON, Role.COMMISSION_MEMBER),
                sessionTimeoutMinutes = 30,
            ),
            onLogout = {},
        )
    }
}

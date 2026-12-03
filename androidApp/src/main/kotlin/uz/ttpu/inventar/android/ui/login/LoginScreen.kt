package uz.ttpu.inventar.android.ui.login

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.scan.CameraScanner
import uz.ttpu.inventar.android.ui.AppLanguage
import uz.ttpu.inventar.android.ui.components.InventarBrandMark
import uz.ttpu.inventar.android.ui.components.InventarCard
import uz.ttpu.inventar.android.ui.components.InventarPillBadge
import uz.ttpu.inventar.android.ui.components.InventarPrimaryButton
import uz.ttpu.inventar.android.ui.components.InventarSecondaryButton
import uz.ttpu.inventar.android.ui.currentLanguage
import uz.ttpu.inventar.android.ui.text
import uz.ttpu.inventar.android.ui.theme.InventarTheme
import uz.ttpu.inventar.android.ui.theme.InventarThemeExtras
import uz.ttpu.inventar.android.ui.theme.InventoryNumberStyle
import uz.ttpu.inventar.android.ui.theme.Radius
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.AppError
import uz.ttpu.inventar.core.i18n.Language
import uz.ttpu.inventar.domain.item.PublicItem
import uz.ttpu.inventar.presentation.login.LoginStage
import uz.ttpu.inventar.presentation.login.LoginUiState
import uz.ttpu.inventar.presentation.login.LoginViewModel
import uz.ttpu.inventar.presentation.publicqr.PublicQrUiState
import uz.ttpu.inventar.presentation.publicqr.PublicQrViewModel

private enum class AuthSubScreen { LOGIN, PIN, PUBLIC_QR }

/** Plain callbacks so the screen can be previewed and UI-tested without a ViewModel. */
data class LoginActions(
    val onUsername: (String) -> Unit = {},
    val onPassword: (String) -> Unit = {},
    val onCode: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onBack: () -> Unit = {},
)

@Composable
fun LoginRoute(logoutReason: AppError?, viewModel: LoginViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LoginScreen(
        state = state,
        logoutReason = logoutReason,
        actions = LoginActions(
            onUsername = viewModel::onUsernameChanged,
            onPassword = viewModel::onPasswordChanged,
            onCode = viewModel::onCodeChanged,
            onSubmit = viewModel::submit,
            onBack = viewModel::backToCredentials,
        ),
    )
}

@Composable
fun LoginScreen(
    state: LoginUiState,
    logoutReason: AppError?,
    actions: LoginActions,
    modifier: Modifier = Modifier,
) {
    var subScreen by rememberSaveable { mutableStateOf(AuthSubScreen.LOGIN) }

    when (subScreen) {
        AuthSubScreen.PIN -> {
            val requiresLoginMsg = stringResource(R.string.pin_requires_login)
            var infoError by rememberSaveable { mutableStateOf<String?>(requiresLoginMsg) }
            PinLockScreen(
                onSwitchToCredentials = { subScreen = AuthSubScreen.LOGIN },
                onPinSubmitted = { infoError = requiresLoginMsg },
                onBiometricClick = { infoError = requiresLoginMsg },
                errorMessage = infoError,
                modifier = modifier,
            )
            return
        }
        AuthSubScreen.PUBLIC_QR -> {
            PublicQrRoute(
                onStaffLogin = { subScreen = AuthSubScreen.LOGIN },
                modifier = modifier,
            )
            return
        }
        AuthSubScreen.LOGIN -> Unit
    }

    val currentLang = currentLanguage()

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.s250, vertical = Spacing.s300),
            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
        ) {
            // Top bar: Brand + Language pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InventarBrandMark(size = 40.dp)
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.login_university_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s50)) {
                    Language.entries.forEach { lang ->
                        val selected = lang == currentLang
                        Surface(
                            shape = RoundedCornerShape(Radius.r8),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(Radius.r8))
                                .clickable { AppLanguage.set(lang) },
                        ) {
                            Text(
                                text = lang.tag.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(Spacing.s100))

            // Main Figma Login / 2FA Card (`63:4468`, `63:4552`)
            InventarCard(contentPadding = PaddingValues(Spacing.s250)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s150)) {
                    when (state.stage) {
                        LoginStage.CREDENTIALS -> CredentialsStep(state, actions)
                        LoginStage.TWO_FACTOR -> TwoFactorStep(state, actions)
                    }

                    // Server error for this attempt wins; otherwise explain why we were logged out (expired, revoked).
                    (state.error ?: logoutReason)?.let { error ->
                        Surface(
                            shape = RoundedCornerShape(Radius.r8),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = error.text(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .padding(Spacing.s150)
                                    .testTag("loginError")
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }

                    Button(
                        onClick = actions.onSubmit,
                        enabled = state.canSubmit,
                        shape = RoundedCornerShape(Radius.r8),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("loginSubmit"),
                    ) {
                        if (state.isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    if (state.stage == LoginStage.CREDENTIALS) R.string.login_submit else R.string.login_2fa_submit,
                                ),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (state.stage == LoginStage.TWO_FACTOR) {
                        TextButton(onClick = actions.onBack, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.action_back))
                        }
                    }
                }
            }

            // Secondary quick access cards (`Mobile / Kirish PIN` & `Mobile / QR ommaviy ko'rinish`)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
            ) {
                InventarSecondaryButton(
                    text = stringResource(R.string.pin_open_quick),
                    onClick = { subScreen = AuthSubScreen.PIN },
                    leadingIcon = R.drawable.ic_fingerprint,
                    modifier = Modifier.weight(1f),
                    testTag = "openPinLock",
                )
                InventarSecondaryButton(
                    text = stringResource(R.string.public_qr_open),
                    onClick = { subScreen = AuthSubScreen.PUBLIC_QR },
                    leadingIcon = R.drawable.ic_tab_scan,
                    modifier = Modifier.weight(1f),
                    testTag = "openPublicQr",
                )
            }
        }
    }
}

@Composable
private fun CredentialsStep(state: LoginUiState, actions: LoginActions) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    Text(
        text = stringResource(R.string.login_submit),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = stringResource(R.string.login_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        value = state.username,
        onValueChange = actions.onUsername,
        label = { Text(stringResource(R.string.login_username)) },
        singleLine = true,
        shape = RoundedCornerShape(Radius.r8),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().testTag("loginUsername"),
    )
    OutlinedTextField(
        value = state.password,
        onValueChange = actions.onPassword,
        label = { Text(stringResource(R.string.login_password)) },
        singleLine = true,
        shape = RoundedCornerShape(Radius.r8),
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { actions.onSubmit() }),
        trailingIcon = {
            TextButton(onClick = { passwordVisible = !passwordVisible }) {
                Text(stringResource(if (passwordVisible) R.string.login_hide_password else R.string.login_show_password))
            }
        },
        modifier = Modifier.fillMaxWidth().testTag("loginPassword"),
    )
}

@Composable
private fun TwoFactorStep(state: LoginUiState, actions: LoginActions) {
    Text(
        text = stringResource(R.string.login_2fa_title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = stringResource(if (state.requiresTotp) R.string.login_totp_hint else R.string.login_2fa_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    OutlinedTextField(
        value = state.code,
        onValueChange = actions.onCode,
        label = { Text(stringResource(R.string.login_2fa_code)) },
        singleLine = true,
        shape = RoundedCornerShape(Radius.r8),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { actions.onSubmit() }),
        modifier = Modifier.fillMaxWidth().testTag("loginCode"),
    )
}

/**
 * Figma `Mobile / Kirish PIN` (`66:5309`):
 * - Brand mark + title + university subtitle
 * - `"PIN-kodni kiriting"` prompt + 4 PIN dots
 * - 3x4 keypad (`1..9`, biometric icon, `0`, `⌫`)
 * - `"Barmoq izi bilan kirish"` secondary button + `"Login va parol bilan kirish"` link
 * - `"Ilova 30 daqiqa ishlatilmasa qayta PIN so'raladi"` footer note
 */
@Composable
fun PinLockScreen(
    onSwitchToCredentials: () -> Unit,
    modifier: Modifier = Modifier,
    onPinSubmitted: (String) -> Unit = {},
    onBiometricClick: () -> Unit = {},
    timeoutMinutes: Int = 30,
    biometricEnabled: Boolean = true,
    errorMessage: String? = null,
) {
    var pin by rememberSaveable { mutableStateOf("") }

    fun appendDigit(digit: String) {
        if (pin.length < 4) {
            val next = pin + digit
            if (next.length == 4) {
                pin = ""
                onPinSubmitted(next)
            } else {
                pin = next
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.s300, vertical = Spacing.s300),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
        ) {
            Spacer(Modifier.height(Spacing.s100))
            InventarBrandMark(size = 48.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.login_university_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(Spacing.s100))

            Text(
                text = stringResource(R.string.pin_enter_prompt),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            // 4 PIN dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s200),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(4) { index ->
                    val filled = index < pin.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                if (filled) MaterialTheme.colorScheme.primary else Color.Transparent,
                            )
                            .border(
                                width = 2.dp,
                                color = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            ),
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .testTag("pinError")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            Spacer(Modifier.height(Spacing.s100))

            // 3x4 PIN Keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("BIO", "0", "DEL"),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.s150),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s250)) {
                        row.forEach { key ->
                            val enabled = key != "BIO" || biometricEnabled
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .clickable(enabled = enabled) {
                                        when (key) {
                                            "BIO" -> onBiometricClick()
                                            "DEL" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                            else -> appendDigit(key)
                                        }
                                    }
                                    .testTag("pinKey_$key"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "BIO" -> Icon(
                                            painter = painterResource(R.drawable.ic_fingerprint),
                                            contentDescription = stringResource(R.string.pin_biometric_btn),
                                            tint = if (biometricEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.size(26.dp),
                                        )
                                        "DEL" -> Text(
                                            text = "⌫",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        else -> Text(
                                            text = key,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(Spacing.s100))

            if (biometricEnabled) {
                InventarSecondaryButton(
                    text = stringResource(R.string.pin_biometric_btn),
                    onClick = onBiometricClick,
                    leadingIcon = R.drawable.ic_fingerprint,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "pinBiometricBtn",
                )
            }

            TextButton(
                onClick = onSwitchToCredentials,
                modifier = Modifier.testTag("pinSwitchCredentials"),
            ) {
                Text(
                    text = stringResource(R.string.pin_use_credentials),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = pluralStringResource(R.plurals.pin_timeout_hint, timeoutMinutes, timeoutMinutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun PublicQrRoute(
    onStaffLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PublicQrViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var cameraAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraAllowed = it }
    LaunchedEffect(Unit) {
        if (!cameraAllowed) permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    PublicQrScreen(
        state = state,
        cameraAllowed = cameraAllowed,
        onCameraCode = viewModel::onCameraCode,
        onQueryChanged = viewModel::onQueryChanged,
        onSubmitQuery = viewModel::submitQuery,
        onClear = viewModel::clear,
        onStaffLogin = onStaffLogin,
        modifier = modifier,
    )
}

/**
 * Figma `Mobile / QR ommaviy ko'rinish` (`16:1364`):
 * - Brand header + `"TTPU mulki"` green badge
 * - Live QR scanner + manual code lookup backed by `GET /api/v1/public/items/{id}`
 * - Public asset summary card + facilities contact box + Call & Staff Login actions
 */
@Composable
fun PublicQrScreen(
    onStaffLogin: () -> Unit,
    modifier: Modifier = Modifier,
    state: PublicQrUiState = PublicQrUiState(),
    cameraAllowed: Boolean = false,
    onCameraCode: (String) -> Unit = {},
    onQueryChanged: (String) -> Unit = {},
    onSubmitQuery: () -> Unit = {},
    onClear: () -> Unit = {},
) {
    val context = LocalContext.current
    val status = InventarThemeExtras.status
    val item = state.item
    val supportPhone = item?.contactPhone ?: PublicItem.DEFAULT_SUPPORT_PHONE

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.s250, vertical = Spacing.s300),
            verticalArrangement = Arrangement.spacedBy(Spacing.s200),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s100),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InventarBrandMark(size = 36.dp)
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.login_university_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                InventarPillBadge(
                    text = item?.ownershipLabel?.takeIf(String::isNotBlank) ?: stringResource(R.string.public_qr_badge),
                    containerColor = status.successContainer,
                    contentColor = status.onSuccessContainer,
                    leadingIcon = R.drawable.ic_shield_check,
                )
            }

            if (item == null) {
                if (cameraAllowed) {
                    CameraScanner(
                        torchOn = false,
                        onCode = onCameraCode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(Radius.r16)),
                    )
                }

                InventarCard(contentPadding = PaddingValues(Spacing.s200)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s150)) {
                        Text(
                            text = stringResource(R.string.public_qr_scan_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = onQueryChanged,
                            label = { Text(stringResource(R.string.public_qr_input_label)) },
                            leadingIcon = {
                                Icon(
                                    painter = painterResource(R.drawable.ic_search),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(Radius.r8),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSubmitQuery() }),
                            modifier = Modifier.fillMaxWidth().testTag("publicQrInput"),
                        )
                        InventarPrimaryButton(
                            text = stringResource(R.string.public_qr_check_btn),
                            onClick = onSubmitQuery,
                            enabled = state.query.isNotBlank() && !state.loading,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "publicQrCheck",
                        )
                        if (state.loading) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(24.dp))
                            }
                        }
                        if (state.foreignCode) {
                            Text(
                                text = stringResource(R.string.scan_rejected),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("publicQrForeign"),
                            )
                        }
                        state.error?.let { err ->
                            Text(
                                text = err.text(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("publicQrError"),
                            )
                        }
                    }
                }
            } else {
                InventarCard(
                    modifier = Modifier.fillMaxWidth().testTag("publicQrCard"),
                    contentPadding = PaddingValues(Spacing.s200),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s150)) {
                        Text(
                            text = item.inventoryNumber,
                            style = InventoryNumberStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (item.category != null || item.location != null || item.department != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        item.category?.let { category ->
                            PublicKeyValueRow(label = stringResource(R.string.card_category), value = category)
                        }
                        item.location?.let { loc ->
                            PublicKeyValueRow(
                                label = stringResource(R.string.card_room),
                                value = loc,
                            )
                        }
                        item.department?.let { dept ->
                            PublicKeyValueRow(
                                label = stringResource(R.string.card_department),
                                value = dept,
                            )
                        }
                    }
                }

                InventarSecondaryButton(
                    text = stringResource(R.string.public_qr_scan_another),
                    onClick = onClear,
                    leadingIcon = R.drawable.ic_tab_scan,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "publicQrScanAnother",
                )
            }

            // Found item contact card
            InventarCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                borderColor = status.borderAccent,
                contentPadding = PaddingValues(Spacing.s200),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s100)) {
                    Text(
                        text = stringResource(R.string.public_qr_found_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = listOfNotNull(supportPhone, item?.contactRoom).joinToString(" · "),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            InventarPrimaryButton(
                text = stringResource(R.string.public_qr_call_btn),
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL, "tel:${supportPhone.filter { !it.isWhitespace() }}".toUri()),
                        )
                    }
                },
                leadingIcon = R.drawable.ic_phone,
                modifier = Modifier.fillMaxWidth(),
                testTag = "publicQrCall",
            )

            InventarSecondaryButton(
                text = stringResource(R.string.public_qr_staff_login),
                onClick = onStaffLogin,
                modifier = Modifier.fillMaxWidth(),
                testTag = "publicQrStaffLogin",
            )
        }
    }
}

@Composable
private fun PublicKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LoginPreview() {
    InventarTheme {
        LoginScreen(
            state = LoginUiState(username = "jkarimov", error = AppError.InvalidCredentials),
            logoutReason = null,
            actions = LoginActions(),
        )
    }
}

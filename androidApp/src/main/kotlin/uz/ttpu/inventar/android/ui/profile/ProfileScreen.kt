package uz.ttpu.inventar.android.ui.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.unit.dp
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.android.ui.AppLanguage
import uz.ttpu.inventar.android.ui.currentLanguage
import uz.ttpu.inventar.android.ui.theme.Spacing
import uz.ttpu.inventar.core.i18n.Language
import uz.ttpu.inventar.domain.auth.Role
import uz.ttpu.inventar.domain.auth.User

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

/** Profile: who I am, my roles, interface language (NFT-4.1) and sign out. */
@Composable
fun ProfileScreen(
    user: User,
    onLogout: () -> Unit,
    onLanguage: (Language) -> Unit = AppLanguage::set,
) {
    val current = currentLanguage()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.s200),
        verticalArrangement = Arrangement.spacedBy(Spacing.s200),
    ) {
        Text(user.fullName, style = MaterialTheme.typography.headlineSmall)
        listOfNotNull(user.position, user.department).forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Text(stringResource(R.string.profile_roles), style = MaterialTheme.typography.titleMedium)
        user.roles.sorted().forEach { Text("• " + stringResource(it.label()), style = MaterialTheme.typography.bodyMedium) }

        Text(stringResource(R.string.profile_language), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.selectableGroup()) {
            Language.entries.forEach { language ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp) // ≥ 48dp touch target
                        .selectable(
                            selected = language == current,
                            onClick = { onLanguage(language) },
                            role = SemanticsRole.RadioButton,
                        )
                        .testTag("language_${language.tag}"),
                ) {
                    RadioButton(selected = language == current, onClick = null)
                    Text(stringResource(language.label()), modifier = Modifier.padding(start = Spacing.s100))
                }
            }
        }

        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().testTag("logout")) {
            Text(stringResource(R.string.profile_logout))
        }
    }
}

package uz.ttpu.inventar.data.local

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import uz.ttpu.inventar.domain.settings.UserSettings
import uz.ttpu.inventar.domain.settings.UserSettingsRepository
import uz.ttpu.inventar.platform.SecureStore

/**
 * Persists [UserSettings] in [SecureStore] (EncryptedSharedPreferences on Android, Keychain on iOS).
 */
class SecureUserSettingsRepository(
    private val store: SecureStore,
) : UserSettingsRepository {

    private val _settings = MutableStateFlow(load())
    override val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    override fun setNotifyInApp(enabled: Boolean) {
        store.put(KEY_NOTIFY_IN_APP, enabled.toString())
        _settings.update { it.copy(notifyInApp = enabled) }
    }

    override fun setNotifyTelegram(enabled: Boolean) {
        store.put(KEY_NOTIFY_TELEGRAM, enabled.toString())
        _settings.update { it.copy(notifyTelegram = enabled) }
    }

    override fun setNotifyEmail(enabled: Boolean) {
        store.put(KEY_NOTIFY_EMAIL, enabled.toString())
        _settings.update { it.copy(notifyEmail = enabled) }
    }

    override fun setPinEnabled(enabled: Boolean) {
        store.put(KEY_PIN_ENABLED, enabled.toString())
        _settings.update { it.copy(pinEnabled = enabled) }
    }

    override fun setBiometricEnabled(enabled: Boolean) {
        store.put(KEY_BIOMETRIC_ENABLED, enabled.toString())
        _settings.update { it.copy(biometricEnabled = enabled) }
    }

    override fun setPinCode(pin: String) {
        store.put(KEY_PIN_CODE, pin)
        _settings.update { it.copy(pinCode = pin) }
    }

    override fun verifyPin(pin: String): Boolean = _settings.value.pinCode == pin

    private fun load(): UserSettings = UserSettings(
        notifyInApp = store.get(KEY_NOTIFY_IN_APP)?.toBooleanStrictOrNull() ?: true,
        notifyTelegram = store.get(KEY_NOTIFY_TELEGRAM)?.toBooleanStrictOrNull() ?: true,
        notifyEmail = store.get(KEY_NOTIFY_EMAIL)?.toBooleanStrictOrNull() ?: false,
        pinEnabled = store.get(KEY_PIN_ENABLED)?.toBooleanStrictOrNull() ?: true,
        biometricEnabled = store.get(KEY_BIOMETRIC_ENABLED)?.toBooleanStrictOrNull() ?: true,
        pinCode = store.get(KEY_PIN_CODE) ?: UserSettings.DEFAULT_PIN,
    )

    private companion object {
        const val KEY_NOTIFY_IN_APP = "settings.notify.in_app"
        const val KEY_NOTIFY_TELEGRAM = "settings.notify.telegram"
        const val KEY_NOTIFY_EMAIL = "settings.notify.email"
        const val KEY_PIN_ENABLED = "settings.security.pin_enabled"
        const val KEY_BIOMETRIC_ENABLED = "settings.security.biometric_enabled"
        const val KEY_PIN_CODE = "settings.security.pin_code"
    }
}

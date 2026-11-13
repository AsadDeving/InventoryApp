package uz.ttpu.inventar.domain.settings

import kotlinx.coroutines.flow.StateFlow

/**
 * User preferences shown on the Profile screen (Figma 65:5331) and PIN lock screen (Figma 66:5309):
 * notification channel toggles and quick-unlock security preferences.
 */
data class UserSettings(
    val notifyInApp: Boolean = true,
    val notifyTelegram: Boolean = true,
    val notifyEmail: Boolean = false,
    val pinEnabled: Boolean = true,
    val biometricEnabled: Boolean = true,
    val pinCode: String = DEFAULT_PIN,
) {
    companion object {
        const val DEFAULT_PIN = "1234"
    }
}

/** Domain contract for reading and updating device-persisted user preferences. */
interface UserSettingsRepository {
    val settings: StateFlow<UserSettings>
    fun setNotifyInApp(enabled: Boolean)
    fun setNotifyTelegram(enabled: Boolean)
    fun setNotifyEmail(enabled: Boolean)
    fun setPinEnabled(enabled: Boolean)
    fun setBiometricEnabled(enabled: Boolean)
    fun setPinCode(pin: String)
    fun verifyPin(pin: String): Boolean
}

package uz.ttpu.inventar.platform

import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings

/** [SecureStore] on the iOS Keychain (plan K1.3). */
@OptIn(ExperimentalSettingsImplementation::class)
class KeychainSecureStore : SecureStore {
    private val keychain = KeychainSettings(service = "uz.ttpu.inventar")

    override fun get(key: String): String? = keychain.getStringOrNull(key)
    override fun put(key: String, value: String) = keychain.putString(key, value)
    override fun remove(key: String) = keychain.remove(key)
    override fun clear() = keychain.clear()
}

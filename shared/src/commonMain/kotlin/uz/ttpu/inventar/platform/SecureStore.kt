package uz.ttpu.inventar.platform

/**
 * Small encrypted key-value store for secrets (tokens, device ID, cached profile).
 * Android: AES-GCM key in the Android Keystore. iOS: Keychain. (Plan K1.3, NFT-3.3)
 * Not for bulk data — the offline inventory DB is SQLDelight + SQLCipher (K4.1).
 */
interface SecureStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)

    /** Wipes everything, e.g. on logout or when the admin revokes the device (NFT-3.8). */
    fun clear()
}

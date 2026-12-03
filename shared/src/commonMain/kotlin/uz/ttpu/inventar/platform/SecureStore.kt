package uz.ttpu.inventar.platform

/**
 * Small encrypted key-value store for secrets (auth tokens, device ID, cached profile,
 * PIN hash, database encryption key).
 *
 * - Android: AES-GCM key in the Android Keystore (`KeystoreSecureStore`).
 * - iOS: Keychain (`KeychainSecureStore` via `multiplatform-settings`, or a custom Swift
 *   implementation passed to `initKoinIos`).
 *
 * Not for bulk data — the offline inventory DB is SQLDelight (K4.1, NFT-1.5, NFT-2.5).
 *
 * **Async model:**
 * - All methods ([get], [put], [remove], [clear]) are synchronous (not `suspend`, not `Flow`).
 *
 * **Threading:**
 * - Called from both main and background dispatchers (e.g. Ktor auth interceptor, `SessionRepository`,
 *   `PushTokenSync`). Implementations **must be thread-safe**.
 *
 * **Errors:**
 * - [get] returns `null` if the key does not exist or cannot be decrypted (e.g. after key rotation
 *   or restore to a new device) rather than crashing the app.
 * - [put], [remove], and [clear] should handle OS storage failures gracefully; [clear] must make
 *   a best-effort wipe of all app-owned entries (NFT-3.8 remote device revocation).
 *
 * **Cancellation:**
 * - Not cancellable; each operation is a fast local Keystore/Keychain call.
 */
interface SecureStore {
    /** Reads the value stored under [key], or `null` if absent. */
    fun get(key: String): String?

    /** Encrypts and persists [value] under [key], overwriting any previous value. */
    fun put(key: String, value: String)

    /** Deletes the single entry for [key] if present. */
    fun remove(key: String)

    /** Wipes all entries owned by this app (logout or admin device revocation, NFT-3.8). */
    fun clear()
}

package uz.ttpu.inventar.domain.auth

import uz.ttpu.inventar.network.AuthTokens
import uz.ttpu.inventar.network.TokenStore
import uz.ttpu.inventar.platform.SecureStore

/** Persists tokens in the encrypted [SecureStore] (Keystore / Keychain). */
class SecureTokenStore(private val store: SecureStore) : TokenStore {

    override suspend fun read(): AuthTokens? {
        val access = store.get(ACCESS) ?: return null
        val refresh = store.get(REFRESH) ?: return null
        return AuthTokens(access, refresh)
    }

    override suspend fun save(tokens: AuthTokens) {
        store.put(ACCESS, tokens.accessToken)
        store.put(REFRESH, tokens.refreshToken)
    }

    override suspend fun clear() {
        store.remove(ACCESS)
        store.remove(REFRESH)
    }

    private companion object {
        const val ACCESS = "auth.access"
        const val REFRESH = "auth.refresh"
    }
}

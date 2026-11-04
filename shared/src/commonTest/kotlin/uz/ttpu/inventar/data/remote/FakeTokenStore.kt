package uz.ttpu.inventar.data.remote

class FakeTokenStore(var tokens: AuthTokens? = null) : TokenStore {
    var clearCount = 0
    override suspend fun read(): AuthTokens? = tokens
    override suspend fun save(tokens: AuthTokens) {
        this.tokens = tokens
    }
    override suspend fun clear() {
        tokens = null
        clearCount++
    }
}

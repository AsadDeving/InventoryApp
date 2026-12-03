package uz.ttpu.inventar.testing

import uz.ttpu.inventar.platform.Platform
import uz.ttpu.inventar.platform.PlatformKind
import uz.ttpu.inventar.platform.SecureStore

object FakePlatform : Platform {
    override val kind = PlatformKind.ANDROID
    override val name = "TestOS"
    override val osVersion = "1.0"
    override val model = "Test Phone"
}

class FakeSecureStore : SecureStore {
    val values = mutableMapOf<String, String>()
    override fun get(key: String) = values[key]
    override fun put(key: String, value: String) {
        values[key] = value
    }
    override fun remove(key: String) {
        values.remove(key)
    }
    override fun clear() = values.clear()
}

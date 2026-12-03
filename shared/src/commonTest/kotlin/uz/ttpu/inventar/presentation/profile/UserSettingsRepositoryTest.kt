package uz.ttpu.inventar.presentation.profile

import uz.ttpu.inventar.data.local.SecureUserSettingsRepository
import uz.ttpu.inventar.domain.settings.UserSettings
import uz.ttpu.inventar.testing.FakeSecureStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserSettingsRepositoryTest {

    @Test
    fun pinVerificationAndPersistenceWork() {
        val store = FakeSecureStore()
        val repo = SecureUserSettingsRepository(store)
        assertTrue(repo.verifyPin(UserSettings.DEFAULT_PIN))
        assertFalse(repo.verifyPin("0000"))

        repo.setPinCode("4829")
        assertFalse(repo.verifyPin(UserSettings.DEFAULT_PIN))
        assertTrue(repo.verifyPin("4829"))

        // Reloading from the same SecureStore retains the updated PIN and toggles.
        repo.setBiometricEnabled(false)
        val reloaded = SecureUserSettingsRepository(store)
        assertEquals("4829", reloaded.settings.value.pinCode)
        assertFalse(reloaded.settings.value.biometricEnabled)
        assertTrue(reloaded.verifyPin("4829"))
    }
}

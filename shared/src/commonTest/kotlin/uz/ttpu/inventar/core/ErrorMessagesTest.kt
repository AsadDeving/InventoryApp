package uz.ttpu.inventar.core

import uz.ttpu.inventar.core.i18n.Language
import uz.ttpu.inventar.core.i18n.message
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ErrorMessagesTest {

    private val allErrors = listOf(
        AppError.NoConnection, AppError.Timeout, AppError.InvalidCredentials, AppError.InvalidSignIn, AppError.AccountLocked,
        AppError.TwoFactorInvalid, AppError.SessionExpired, AppError.DeviceRevoked, AppError.Forbidden,
        AppError.NotFound, AppError.Conflict, AppError.Validation(null), AppError.Server(500), AppError.Unknown(null),
    )

    @Test
    fun everyErrorHasDistinctTextInAllThreeLanguages() {
        for (error in allErrors) {
            val texts = Language.entries.map { error.message(it) }
            assertTrue(texts.all { it.isNotBlank() }, "$error has a blank message")
            assertEquals(3, texts.toSet().size, "$error is not translated: $texts")
        }
    }

    @Test
    fun serverValidationDetailIsShownAsIs() {
        assertEquals("Seriya raqami takrorlangan", AppError.Validation("Seriya raqami takrorlangan").message(Language.RU))
    }

    @Test
    fun languageFallsBackToUzbek() {
        assertEquals(Language.RU, Language.fromTag("ru-RU"))
        assertEquals(Language.UZ, Language.fromTag("de"))
        assertEquals(Language.UZ, Language.fromTag(null))
    }
}

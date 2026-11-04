package uz.ttpu.inventar.data.remote

import io.github.aakira.napier.Antilog
import io.github.aakira.napier.LogLevel
import io.github.aakira.napier.Napier
import kotlinx.coroutines.test.runTest
import uz.ttpu.inventar.testing.FakeBackend
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** K6.1: no tokens, passwords or personal data in logs, even in debug builds. */
class NoSecretsInLogsTest {
    private val lines = mutableListOf<String>()
    private val capture = object : Antilog() {
        override fun performLog(priority: LogLevel, tag: String?, throwable: Throwable?, message: String?) {
            lines += "$tag: $message"
        }
    }

    @AfterTest
    fun tearDown() = Napier.takeLogarithm()

    @Test
    fun loginAndProfileLogOnlyMethodUrlAndStatus() = runTest {
        Napier.base(capture)
        val b = FakeBackend(backgroundScope)
        b.session.login("jkarimov", "S3cret-Pa55")
        val all = lines.joinToString("\n")
        assertTrue(lines.any { it.startsWith("HTTP") }, "HTTP logging is on in this (debug) config")
        listOf("S3cret-Pa55", "\"a1\"", "Bearer a1", "r1", "Jasur Karimov").forEach { secret ->
            assertFalse(secret in all, "'$secret' leaked into logs:\n$all")
        }
    }

    @Test
    fun hostForPinningIsTakenFromBaseUrl() {
        assertEquals("inventar.ttpu.uz", ApiConfig("https://inventar.ttpu.uz/", "1").host)
        assertEquals("localhost", ApiConfig("http://localhost:4010/", "1").host)
    }
}

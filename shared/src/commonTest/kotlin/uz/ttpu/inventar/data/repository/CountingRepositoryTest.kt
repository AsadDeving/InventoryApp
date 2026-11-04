package uz.ttpu.inventar.data.repository

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.local.OutboxRepositoryImpl
import uz.ttpu.inventar.data.remote.CountingApi
import uz.ttpu.inventar.domain.counting.CountMark
import uz.ttpu.inventar.domain.counting.CountRules
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import uz.ttpu.inventar.testing.MockHttp.Companion.notFound
import uz.ttpu.inventar.testing.testSqlDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** K4.1: package download, local queries and "write = data + outbox" over a real SQLite. */
class CountingRepositoryTest {
    private val http = MockHttp { path, _ ->
        when (path) {
            "counting/sessions" -> json("""[{"id":"S1","name":"Yillik 2026","startsOn":"2026-11-01","endsOn":"2026-11-30","isChair":true}]""")
            "counting/sessions/S1/package" -> json(samplePackage(itemsPerRoom = 3))
            else -> notFound()
        }
    }
    private val local = LocalDatabase(testSqlDriver())
    private val outbox = OutboxRepositoryImpl(local)
    private val repo = CountingRepositoryImpl(CountingApi(http.client), local, outbox)

    @Test
    fun downloadThenCountOffline() = runTest {
        assertEquals(listOf(false), repo.refreshSessions().getOrThrow().map { it.downloaded })
        assertEquals(6, repo.download("S1").getOrThrow())
        assertEquals(listOf(true), repo.refreshSessions().getOrThrow().map { it.downloaded })

        val rooms = repo.rooms("S1").first()
        assertEquals(listOf("R1" to 3, "R2" to 3), rooms.map { it.id to it.expected })

        // Expected item in its room → green; item of R2 scanned in R1 → yellow; unknown label → yellow.
        val inR1 = repo.expected("S1", "R1-I0")
        val fromR2 = repo.expected("S1", "R2-I1")
        assertEquals(CountMark.EXPECTED, CountRules.mark("R1", inR1))
        assertEquals(CountMark.OTHER_ROOM, CountRules.mark("R1", fromR2))
        assertEquals(CountMark.UNKNOWN, CountRules.mark("R1", repo.expected("S1", "NOPE")))

        repo.record("S1", "R1", "R1-I0", CountMark.EXPECTED, TechCondition.GOOD, null, null)
        repo.record("S1", "R1", "R2-I1", CountMark.OTHER_ROOM, TechCondition.NEEDS_REPAIR, "Oyog'i singan", byteArrayOf(1, 2))
        repo.record("S1", "R1", CountRules.unknownKey("https://inventar.ttpu.uz/a/X9"), CountMark.UNKNOWN, TechCondition.GOOD, null, null)

        val sheet = repo.roomSheet("S1", "R1").first()!!
        assertEquals(1, sheet.room.found)
        assertEquals(CountMark.EXPECTED, sheet.lines.first { it.item.itemId == "R1-I0" }.entry?.mark)
        assertEquals(2, sheet.extras.size)
        assertTrue(sheet.extras.any { it.hasPhoto && it.comment == "Oyog'i singan" })
        assertEquals(3L, outbox.pendingCount().first(), "each scan queued once")

        // Changing the condition of an already counted item replaces its unsent outbox row.
        repo.record("S1", "R1", "R1-I0", CountMark.EXPECTED, TechCondition.UNUSABLE, "Yonmaydi", null)
        assertEquals(3L, outbox.pendingCount().first())

        repo.finishRoom("S1", "R1")
        assertTrue(repo.rooms("S1").first().first { it.id == "R1" }.finished)
        assertEquals(4L, outbox.pendingCount().first())
    }

    @Test
    fun findByInventoryOrSerialNumber() = runTest {
        repo.download("S1").getOrThrow()
        assertEquals(listOf("R2-I2"), repo.findByNumber("S1", "TTPU-R2-I2").map { it.itemId })
        assertEquals(listOf("R1-I1"), repo.findByNumber("S1", "SN-R1-I1").map { it.itemId }, "serial number")
        assertEquals(listOf("R1-I2"), repo.findByNumber("S1", "R1-I2").map { it.itemId }, "end of the inventory number")
        assertTrue(repo.findByNumber("S1", "I2").isEmpty(), "too short to search")
    }

    @Test
    fun reDownloadKeepsCountedResults() = runTest {
        repo.download("S1").getOrThrow()
        repo.record("S1", "R1", "R1-I0", CountMark.EXPECTED, TechCondition.GOOD, null, null)
        repo.download("S1").getOrThrow()
        assertEquals(1, repo.rooms("S1").first().first { it.id == "R1" }.found)
    }

    companion object {
        fun samplePackage(rooms: Int = 2, itemsPerRoom: Int): String {
            val roomJson = (1..rooms).joinToString(",") { """{"id":"R$it","name":"$it-xona","building":"A blok"}""" }
            val items = (1..rooms).flatMap { r ->
                (0 until itemsPerRoom).map { i ->
                    """{"itemId":"R$r-I$i","roomId":"R$r","name":"Buyum $r/$i","inventoryNumber":"TTPU-R$r-I$i","serialNumber":"SN-R$r-I$i","status":"IN_USE"}"""
                }
            }.joinToString(",")
            return """{"session":{"id":"S1","name":"Yillik 2026","startsOn":"2026-11-01","endsOn":"2026-11-30","isChair":true},"rooms":[$roomJson],"items":[$items]}"""
        }
    }
}

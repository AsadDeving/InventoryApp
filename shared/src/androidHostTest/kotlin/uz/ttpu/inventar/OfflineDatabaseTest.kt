package uz.ttpu.inventar

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import uz.ttpu.inventar.data.local.LocalDatabase
import uz.ttpu.inventar.data.local.OutboxRepositoryImpl
import uz.ttpu.inventar.data.local.db.InventarDatabase
import uz.ttpu.inventar.data.remote.CountingApi
import uz.ttpu.inventar.data.repository.CountingRepositoryImpl
import uz.ttpu.inventar.data.repository.CountingRepositoryTest
import uz.ttpu.inventar.domain.counting.CountMark
import uz.ttpu.inventar.domain.item.TechCondition
import uz.ttpu.inventar.testing.MockHttp
import uz.ttpu.inventar.testing.MockHttp.Companion.json
import java.io.File
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.measureTime

/**
 * NFT-1.5 (≥ 5 000 items offline) and NFT-2.5 (data survives killing the app / reboot),
 * proven with a database *file*: close the driver ("kill"), open a new one ("restart").
 */
class OfflineDatabaseTest {
    private val file = File.createTempFile("inventar", ".db").also { it.delete(); it.deleteOnExit() }
    private fun open() = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}", Properties(), InventarDatabase.Schema)

    private val http = MockHttp { path, _ ->
        when (path) {
            // 50 rooms × 110 items = 5 500 items (above the NFT-1.5 floor).
            "counting/sessions/S1/package" -> json(CountingRepositoryTest.samplePackage(rooms = 50, itemsPerRoom = 110))
            else -> json("[]")
        }
    }

    @Test
    fun fiveThousandItemsSurviveARestart() = runTest {
        val driver1 = open()
        val local1 = LocalDatabase(driver1)
        val repo1 = CountingRepositoryImpl(CountingApi(http.client), local1, OutboxRepositoryImpl(local1))

        val download = measureTime { assertEquals(5500, repo1.download("S1").getOrThrow()) }
        repo1.record("S1", "R7", "R7-I3", CountMark.EXPECTED, TechCondition.GOOD, null, null)
        driver1.close() // app killed

        val driver2 = open() // app restarted / phone rebooted
        val local2 = LocalDatabase(driver2)
        val outbox2 = OutboxRepositoryImpl(local2)
        val repo2 = CountingRepositoryImpl(CountingApi(http.client), local2, outbox2)

        val rooms = repo2.rooms("S1").first()
        assertEquals(50, rooms.size)
        assertEquals(1, rooms.first { it.id == "R7" }.found, "counted result kept")
        assertEquals(1L, outbox2.pendingCount().first(), "unsent write kept")

        val lookup = measureTime { assertEquals(1, repo2.findByNumber("S1", "TTPU-R42-I99").size) }
        val sheet = measureTime { assertEquals(110, repo2.roomSheet("S1", "R13").first()!!.lines.size) }
        println("NFT-1.5: download 5500 = $download, number lookup = $lookup, room sheet = $sheet")
        assertTrue(lookup.inWholeMilliseconds < 300, "scan lookup must stay under the 300 ms feedback budget (K6.3)")
        driver2.close()
    }
}

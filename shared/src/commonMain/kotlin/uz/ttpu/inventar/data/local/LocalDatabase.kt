package uz.ttpu.inventar.data.local

import app.cash.sqldelight.db.SqlDriver
import uz.ttpu.inventar.data.local.db.InventarDatabase

/**
 * K4.1: the one database of the app. The platform supplies the [SqlDriver]
 * (Android: SQLCipher-encrypted file; iOS: native SQLite with file protection).
 */
class LocalDatabase(driver: SqlDriver) {
    val db: InventarDatabase = InventarDatabase(driver)
    val queries get() = db.inventarQueries

    /** NFT-3.8: wipe everything when the server revokes this device. */
    fun wipe() = queries.wipeAll()
}

/** Name of the database file on both platforms. */
const val DATABASE_NAME = "inventar.db"

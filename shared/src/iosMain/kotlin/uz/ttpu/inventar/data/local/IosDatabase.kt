package uz.ttpu.inventar.data.local

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import uz.ttpu.inventar.data.local.db.InventarDatabase

/**
 * K4.1 iOS: native SQLite in the app container. The file gets iOS Data Protection
 * (encrypted while the phone is locked); SQLCipher for iOS is a K6.1 follow-up for the iOS developer.
 */
fun openIosDatabase(): SqlDriver = NativeSqliteDriver(InventarDatabase.Schema, DATABASE_NAME)

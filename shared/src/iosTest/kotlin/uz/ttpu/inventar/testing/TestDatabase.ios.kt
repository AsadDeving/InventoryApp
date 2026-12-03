package uz.ttpu.inventar.testing

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.inMemoryDriver
import uz.ttpu.inventar.data.local.db.InventarDatabase

actual fun testSqlDriver(): SqlDriver = inMemoryDriver(InventarDatabase.Schema)

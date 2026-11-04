package uz.ttpu.inventar.testing

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import uz.ttpu.inventar.data.local.db.InventarDatabase

actual fun testSqlDriver(): SqlDriver =
    JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { InventarDatabase.Schema.create(it) }

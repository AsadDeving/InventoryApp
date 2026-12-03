package uz.ttpu.inventar.testing

import app.cash.sqldelight.db.SqlDriver

/** A fresh in-memory database with the app schema (JDBC SQLite on the JVM, native SQLite on iOS). */
expect fun testSqlDriver(): SqlDriver

package uz.ttpu.inventar.data.local

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import uz.ttpu.inventar.data.local.db.InventarDatabase
import uz.ttpu.inventar.platform.SecureStore
import java.security.SecureRandom

/**
 * K4.1 + K6.1: the offline database is a SQLCipher-encrypted file (NFT-2.5 survives reboot;
 * NFT-3.x data at rest is unreadable if the phone is lost). The 256-bit key is random per install
 * and kept in the Keystore-backed [SecureStore]; wiping the store (device revoked, NFT-3.8)
 * makes the old file useless, and [openEncryptedDatabase] then starts a fresh one.
 */
fun openEncryptedDatabase(context: Context, secureStore: SecureStore): SqlDriver {
    System.loadLibrary("sqlcipher")
    val keyHex = secureStore.get(KEY_DB) ?: run {
        // Key lost or first start: an old file can't be opened any more, so remove it.
        context.deleteDatabase(DATABASE_NAME)
        ByteArray(32).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }.also { secureStore.put(KEY_DB, it) }
    }
    val key = keyHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    return AndroidSqliteDriver(
        schema = InventarDatabase.Schema,
        context = context,
        name = DATABASE_NAME,
        factory = SupportOpenHelperFactory(key),
    )
}

private const val KEY_DB = "db.key"

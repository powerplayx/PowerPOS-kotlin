package com.powerpos.mobile.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.powerpos.mobile.PowerPosApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = PowerPosApp::class)
class ShopSchemaMigrationTest {
    @Test
    fun freshDatabaseHasNoSelfOrderColumns() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        app.deleteDatabase(PosRepository.DB_NAME)
        val repo = PosRepository(app)
        repo.initialize()

        val path = app.getDatabasePath(PosRepository.DB_NAME).path
        val db = SQLiteDatabase.openDatabase(path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            val columns = shopColumns(db)
            assertFalse("self_order_url" in columns)
            assertFalse("self_order_enabled" in columns)
            assertEquals(11, db.version)
            val pendingColumns = mutableSetOf<String>()
            db.rawQuery("PRAGMA table_info(pending_bills)", null).use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) pendingColumns += cursor.getString(nameIndex)
            }
            assertTrue("run_number" in pendingColumns)
            assertEquals(1, tableCount(db, "pending_counters"))
            db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("ok", cursor.getString(0))
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun legacyPendingBillsAreBackfilledWithPerShopDayRunNumbers() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        val file = File(app.cacheDir, "pending-run-migration-test.db")
        file.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(
                "CREATE TABLE pending_bills (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "shop_id INTEGER NOT NULL, created_at TEXT NOT NULL)",
            )
            db.execSQL(
                "INSERT INTO pending_bills (id, shop_id, created_at) VALUES " +
                    "(7, 2, '2027-01-01 09:00:00'), (3, 1, '2027-01-01 08:00:00'), " +
                    "(9, 1, '2027-01-01 09:00:00'), (4, 1, '2027-01-02 08:00:00'), " +
                    "(8, 2, '2027-01-01 10:00:00')",
            )

            migratePendingRunNumbers(db)
            migratePendingRunNumbers(db)

            assertEquals(1, runNumber(db, 3))
            assertEquals(2, runNumber(db, 9))
            assertEquals(1, runNumber(db, 4))
            assertEquals(1, runNumber(db, 7))
            assertEquals(2, runNumber(db, 8))
            assertEquals(2, counter(db, 1, "2027-01-01"))
            assertEquals(1, counter(db, 1, "2027-01-02"))
            assertEquals(2, counter(db, 2, "2027-01-01"))
            db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("ok", cursor.getString(0))
            }
        } finally {
            db.close()
            file.delete()
        }
    }

    @Test
    fun legacySelfOrderColumnsAreRemovedWithoutTouchingShopOrChildRows() {
        val app = ApplicationProvider.getApplicationContext<PowerPosApp>()
        val file = File(app.cacheDir, "shop-migration-test.db")
        file.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(shopsTable("shops"))
            db.execSQL("ALTER TABLE shops ADD COLUMN self_order_url TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE shops ADD COLUMN self_order_enabled INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "CREATE TABLE products (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "shop_id INTEGER NOT NULL REFERENCES shops(id) ON DELETE CASCADE, name TEXT NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE sales (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "shop_id INTEGER NOT NULL REFERENCES shops(id), total REAL NOT NULL)",
            )
            db.setForeignKeyConstraintsEnabled(true)
            db.execSQL(
                "INSERT INTO shops (code, name, self_order_url, self_order_enabled, created_at, updated_at) " +
                    "VALUES ('SHOP-1', 'Legacy Shop', 'https://shop.example/order?t=old', 1, 't', 't')",
            )
            db.execSQL("INSERT INTO products (shop_id, name) VALUES (1, 'Pad Thai')")
            db.execSQL("INSERT INTO sales (shop_id, total) VALUES (1, 120.0)")

            removeSelfOrderColumns(db)

            val columns = shopColumns(db)
            assertFalse("self_order_url" in columns)
            assertFalse("self_order_enabled" in columns)
            assertEquals(25, columns.size)
            db.rawQuery("SELECT code, name FROM shops LIMIT 1", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("SHOP-1", cursor.getString(0))
                assertEquals("Legacy Shop", cursor.getString(1))
            }
            db.rawQuery(
                "SELECT COUNT(*) FROM products WHERE shop_id = 1 AND name = 'Pad Thai'",
                null,
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            db.rawQuery("SELECT COUNT(*) FROM sales WHERE shop_id = 1 AND total = 120.0", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            db.rawQuery("PRAGMA foreign_key_check", null).use { cursor ->
                assertFalse(cursor.moveToFirst())
            }
            db.rawQuery("PRAGMA foreign_keys", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            db.rawQuery("PRAGMA foreign_key_list(products)", null).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("shops", cursor.getString(cursor.getColumnIndexOrThrow("table")))
            }
        } finally {
            db.close()
            file.delete()
        }
    }

    private fun shopColumns(db: SQLiteDatabase): Set<String> {
        val columns = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(shops)", null).use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) columns += cursor.getString(nameIndex)
        }
        return columns
    }

    private fun tableCount(db: SQLiteDatabase, table: String): Int {
        db.rawQuery("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)).use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getInt(0)
        }
    }

    private fun runNumber(db: SQLiteDatabase, id: Long): Int {
        db.rawQuery("SELECT run_number FROM pending_bills WHERE id = ?", arrayOf(id.toString())).use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getInt(0)
        }
    }

    private fun counter(db: SQLiteDatabase, shopId: Long, billDate: String): Int {
        db.rawQuery(
            "SELECT last_number FROM pending_counters WHERE shop_id = ? AND bill_date = ?",
            arrayOf(shopId.toString(), billDate),
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getInt(0)
        }
    }
}

package com.example.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FieldPunchDatabaseAndTransactionTest {

    @Test
    fun `database name differs from legacy fieldpunch_db and opens alongside legacy v5 db`() = runTest {
        assertNotEquals("fieldpunch.db", FieldPunchDatabase.DATABASE_NAME)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val legacyDbFile = context.getDatabasePath("fieldpunch.db")
        legacyDbFile.parentFile?.mkdirs()

        // Create a legacy v1.2.0-like SQLite DB at schema version 5 with 8 unrelated tables
        SQLiteDatabase.openOrCreateDatabase(legacyDbFile, null).use { legacy ->
            for (i in 1..8) {
                legacy.execSQL("CREATE TABLE IF NOT EXISTS legacy_table_$i (id INTEGER PRIMARY KEY, label TEXT)")
            }
            legacy.version = 5
        }
        assertTrue("Legacy fieldpunch.db should exist before opening v1.3 DB", legacyDbFile.exists())

        val db = Room.databaseBuilder(
            context,
            FieldPunchDatabase::class.java,
            FieldPunchDatabase.DATABASE_NAME,
        ).allowMainThreadQueries().build()

        try {
            val id = db.projectDao().insert(ProjectEntity(name = "Upgrade Safe Project"))
            val loaded = db.projectDao().getById(id)
            assertEquals("Upgrade Safe Project", loaded?.name)
            // Legacy DB must remain untouched
            assertTrue("Legacy fieldpunch.db must not be deleted", legacyDbFile.exists())
            SQLiteDatabase.openDatabase(legacyDbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { legacy ->
                assertEquals(5, legacy.version)
            }
        } finally {
            db.close()
            context.deleteDatabase(FieldPunchDatabase.DATABASE_NAME)
            context.deleteDatabase("fieldpunch.db")
        }
    }

    @Test
    fun `createItem transaction rolls back item and project counter when photo insert fails`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FieldPunchDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val repo = FieldPunchRepository(
                context = context,
                db = db,
                settingsStore = SettingsDataStore(context),
                photoStorage = PhotoFileStorage(context),
            )
            val projectId = repo.createProject(name = "Transaction Test Site")
            assertEquals(1, db.projectDao().getById(projectId)?.nextItemNumber)

            // Install a SQLite trigger that forces a mid-transaction failure on photo insert
            db.openHelper.writableDatabase.execSQL(
                """
                CREATE TRIGGER fail_photo_insert
                BEFORE INSERT ON photos
                BEGIN
                    SELECT RAISE(ABORT, 'simulated photo insert failure');
                END;
                """.trimIndent()
            )

            val fakePhoto = SessionPhoto(
                id = "sp_1",
                originalPath = "/tmp/orig.jpg",
                displayPath = "/tmp/orig.jpg",
            )

            try {
                repo.createItem(
                    projectId = projectId,
                    title = "Should roll back",
                    location = "Room 101",
                    trades = listOf("Electrical", "Custom Rolled Back Trade"),
                    subcontractors = listOf("Rolled Back Sub"),
                    sessionPhotos = listOf(fakePhoto),
                )
                fail("Expected createItem to throw due to simulated photo insert failure")
            } catch (expected: Exception) {
                assertTrue(
                    "Unexpected exception: ${expected.message}",
                    expected.message?.contains("simulated photo insert failure") == true,
                )
            }

            // Everything written before the failure inside createItem must have been rolled back
            val items = db.punchItemDao().getByProject(projectId)
            assertTrue("punch_items should remain empty after rollback", items.isEmpty())
            val photos = db.photoDao().getByProject(projectId)
            assertTrue("photos should remain empty after rollback", photos.isEmpty())
            val projectAfter = db.projectDao().getById(projectId)!!
            assertEquals("nextItemNumber should still be 1 after rollback", 1, projectAfter.nextItemNumber)
            assertTrue(
                "project trades roster should not retain rolled-back trade",
                "Custom Rolled Back Trade" !in projectAfter.trades,
            )
            assertTrue(
                "project subcontractors should not retain rolled-back sub",
                "Rolled Back Sub" !in projectAfter.subcontractors,
            )
        } finally {
            db.close()
        }
    }
}

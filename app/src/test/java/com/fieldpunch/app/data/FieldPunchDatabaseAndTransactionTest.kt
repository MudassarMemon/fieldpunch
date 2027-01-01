// Tests for database file naming, transactions, and purge behavior.
package com.fieldpunch.app.data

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

    @Test
    fun `trailing placeholders survive 30-day purge and all-items purge without reusing numbers`() = runTest {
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
            val t0 = 1_700_000_000_000L
            val projectId = repo.createProject(name = "Purge Persistence Site", now = t0)
            val id1 = repo.createItem(projectId = projectId, title = "Item 1", now = t0)
            val id2 = repo.createItem(projectId = projectId, title = "Item 2", now = t0)
            val id3 = repo.createItem(projectId = projectId, title = "Item 3", now = t0)
            val id4 = repo.createItem(projectId = projectId, title = "Item 4", now = t0)

            // Soft-delete trailing items #3 and #4
            repo.softDeleteItems(listOf(id3, id4), now = t0)

            // Before 30 days: purge keeps them restorable
            repo.purgeExpiredDeleted(now = t0 + RECENTLY_DELETED_RETENTION_MS - 1_000L)
            val projectBeforePurge = db.projectDao().getById(projectId)!!
            val itemsBeforePurge = repo.getItemsByProject(projectId)
            assertEquals(5, projectBeforePurge.nextItemNumber)
            val rowsBeforePurge = buildPunchListRowsWithPlaceholders(itemsBeforePurge, projectBeforePurge.nextItemNumber)
            assertEquals(
                PunchListRow.DeletedPlaceholder(3, 4, hasRestorable = true),
                rowsBeforePurge.last(),
            )

            // After 30 days: purge hard-deletes #3 and #4, but trailing placeholder #3–#4 survives
            repo.purgeExpiredDeleted(now = t0 + RECENTLY_DELETED_RETENTION_MS + 1_000L)
            val projectAfterPurge = db.projectDao().getById(projectId)!!
            val itemsAfterPurge = repo.getItemsByProject(projectId)
            assertEquals(2, itemsAfterPurge.size)
            assertEquals(5, projectAfterPurge.nextItemNumber)

            val rowsAfterPurge = buildPunchListRowsWithPlaceholders(itemsAfterPurge, projectAfterPurge.nextItemNumber)
            assertEquals(3, rowsAfterPurge.size)
            assertEquals(1, (rowsAfterPurge[0] as PunchListRow.Item).item.itemNumber)
            assertEquals(2, (rowsAfterPurge[1] as PunchListRow.Item).item.itemNumber)
            assertEquals(
                PunchListRow.DeletedPlaceholder(3, 4, hasRestorable = false),
                rowsAfterPurge[2],
            )

            // Creating a new item after purge allocates #5 (never reuses #3 or #4)
            val id5 = repo.createItem(projectId = projectId, title = "Item 5", now = t0 + RECENTLY_DELETED_RETENTION_MS + 2_000L)
            assertEquals(5, db.punchItemDao().getById(id5)?.itemNumber)

            // Soft-delete and purge EVERY remaining item (#1, #2, #5)
            val tDeleteAll = t0 + RECENTLY_DELETED_RETENTION_MS + 3_000L
            repo.softDeleteItems(listOf(id1, id2, id5), now = tDeleteAll)
            repo.purgeExpiredDeleted(now = tDeleteAll + RECENTLY_DELETED_RETENTION_MS + 1_000L)

            val projectAllPurged = db.projectDao().getById(projectId)!!
            val itemsAllPurged = repo.getItemsByProject(projectId)
            assertTrue("All rows should be hard-deleted after purge", itemsAllPurged.isEmpty())
            assertEquals(6, projectAllPurged.nextItemNumber)
            assertEquals(
                listOf(PunchListRow.DeletedPlaceholder(1, 5, hasRestorable = false)),
                buildPunchListRowsWithPlaceholders(itemsAllPurged, projectAllPurged.nextItemNumber),
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun `permanentlyDeleteItem, emptyRecentlyDeleted, updateProject, and sample seeder keep nextItemNumber consistent`() = runTest {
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

            // Verify sample seeder keeps nextItemNumber consistent
            val sampleProjectId = loadSampleJobsiteProject(repo)
            val sampleProject = db.projectDao().getById(sampleProjectId)!!
            val sampleItems = repo.getItemsByProject(sampleProjectId)
            assertTrue("Sample project should seed items", sampleItems.isNotEmpty())
            assertEquals(sampleItems.size + 1, sampleProject.nextItemNumber)
            assertEquals((1..sampleItems.size).toList(), sampleItems.map { it.itemNumber })
            val seededRows = buildPunchListRowsWithPlaceholders(sampleItems, sampleProject.nextItemNumber)
            assertTrue(
                "Freshly seeded project should have no placeholder gaps",
                seededRows.none { it is PunchListRow.DeletedPlaceholder },
            )

            // Updating project metadata must preserve nextItemNumber
            repo.updateProject(sampleProject.copy(name = "Renamed Sample Project"))
            assertEquals(sampleProject.nextItemNumber, db.projectDao().getById(sampleProjectId)!!.nextItemNumber)

            // Permanent delete and emptyRecentlyDeleted must preserve nextItemNumber
            val lastTwo = sampleItems.takeLast(2)
            repo.softDeleteItems(lastTwo.map { it.id })
            repo.permanentlyDeleteItem(lastTwo[0].id)
            repo.emptyRecentlyDeleted(sampleProjectId)

            val afterPermanent = db.projectDao().getById(sampleProjectId)!!
            assertEquals(sampleItems.size + 1, afterPermanent.nextItemNumber)
            val rowsAfterPermanent = buildPunchListRowsWithPlaceholders(
                repo.getItemsByProject(sampleProjectId),
                afterPermanent.nextItemNumber,
            )
            assertEquals(
                PunchListRow.DeletedPlaceholder(
                    startNumber = lastTwo[0].itemNumber,
                    endNumber = lastTwo[1].itemNumber,
                    hasRestorable = false,
                ),
                rowsAfterPermanent.last(),
            )
        } finally {
            db.close()
        }
    }
}

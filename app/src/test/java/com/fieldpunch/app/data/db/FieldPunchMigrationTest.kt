package com.fieldpunch.app.data.db

import android.content.Context
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FieldPunchMigrationTest {
    @Test
    fun migration2To3AddsCoverColumnAndMovesPartialStatusToInProgress() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `siteAddress` TEXT NOT NULL, `clientName` TEXT NOT NULL, `projectCode` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `punch_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `itemNumber` INTEGER NOT NULL, `title` TEXT NOT NULL, `location` TEXT NOT NULL, `trade` TEXT NOT NULL, `priority` TEXT NOT NULL, `status` TEXT NOT NULL, `assignee` TEXT NOT NULL, `dueDateEpochDay` INTEGER, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                            )
                        }

                        override fun onUpgrade(
                            db: androidx.sqlite.db.SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        val db = helper.writableDatabase
        db.execSQL(
            "INSERT INTO projects (name, siteAddress, clientName, projectCode, notes, createdAt, updatedAt) VALUES ('A', '', '', '', '', 1, 1)",
        )
        db.execSQL(
            "INSERT INTO punch_items (projectId, itemNumber, title, location, trade, priority, status, assignee, notes, createdAt, updatedAt) VALUES (1, 1, 'Door', '', 'General', 'MEDIUM', 'PARTIALLY_COMPLETED', '', '', 1, 1)",
        )

        FieldPunchDatabase.MIGRATION_2_3.migrate(db)

        db.query("SELECT coverFileName FROM projects WHERE id = 1").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("")
        }
        db.query("SELECT status FROM punch_items WHERE id = 1").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("IN_PROGRESS")
        }
        helper.close()
    }

    @Test
    fun migration1To2AddsPhotoMetadataMarkupAndWalkColumns() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `siteAddress` TEXT NOT NULL, `clientName` TEXT NOT NULL, `projectCode` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `punch_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `itemNumber` INTEGER NOT NULL, `title` TEXT NOT NULL, `location` TEXT NOT NULL, `trade` TEXT NOT NULL, `priority` TEXT NOT NULL, `status` TEXT NOT NULL, `assignee` TEXT NOT NULL, `dueDateEpochDay` INTEGER, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `photos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `punchItemId` INTEGER NOT NULL, `fileName` TEXT NOT NULL, `tag` TEXT NOT NULL, `caption` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`punchItemId`) REFERENCES `punch_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                            )
                        }

                        override fun onUpgrade(
                            db: androidx.sqlite.db.SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        val db = helper.writableDatabase
        db.execSQL(
            "INSERT INTO projects (name, siteAddress, clientName, projectCode, notes, createdAt, updatedAt) VALUES ('A', '', '', '', '', 1, 1)",
        )
        db.execSQL(
            "INSERT INTO punch_items (projectId, itemNumber, title, location, trade, priority, status, assignee, notes, createdAt, updatedAt) VALUES (1, 1, 'Door', '', 'Doors & Hardware', 'HIGH', 'OPEN', 'Pacific Door', '', 1, 1)",
        )
        db.execSQL(
            "INSERT INTO photos (projectId, punchItemId, fileName, tag, caption, sortOrder, createdAt) VALUES (1, 1, 'door.jpg', 'ISSUE', 'latch', 0, 42)",
        )

        FieldPunchDatabase.MIGRATION_1_2.migrate(db)

        db.query("SELECT punchItemId, originalFileName, capturedAtMillis, markupJson, isWalkPhoto FROM photos WHERE id = 1").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getLong(0)).isEqualTo(1L)
            assertThat(cursor.getString(1)).isEqualTo("")
            assertThat(cursor.getLong(2)).isEqualTo(42L)
            assertThat(cursor.getString(3)).isEqualTo("")
            assertThat(cursor.getInt(4)).isEqualTo(0)
        }
        db.query("SELECT name FROM project_trades WHERE projectId = 1 AND name = 'Doors & Hardware'").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
        }
        db.query("SELECT tradeName FROM punch_item_trades WHERE punchItemId = 1").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("Doors & Hardware")
        }
        db.query("SELECT subcontractorName FROM punch_item_subcontractors WHERE punchItemId = 1").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("Pacific Door")
        }
        helper.close()
    }

    @Test
    fun migration3To4AddsDeletedAtAndMonotonicNextItemNumber() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(3) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `projects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `siteAddress` TEXT NOT NULL, `clientName` TEXT NOT NULL, `projectCode` TEXT NOT NULL, `notes` TEXT NOT NULL, `coverFileName` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                            )
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `punch_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `projectId` INTEGER NOT NULL, `itemNumber` INTEGER NOT NULL, `title` TEXT NOT NULL, `location` TEXT NOT NULL, `trade` TEXT NOT NULL, `priority` TEXT NOT NULL, `status` TEXT NOT NULL, `assignee` TEXT NOT NULL, `dueDateEpochDay` INTEGER, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                            )
                        }

                        override fun onUpgrade(
                            db: androidx.sqlite.db.SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        val db = helper.writableDatabase
        db.execSQL(
            "INSERT INTO projects (name, siteAddress, clientName, projectCode, notes, coverFileName, createdAt, updatedAt) VALUES ('A', '', '', '', '', '', 1, 1)",
        )
        db.execSQL(
            "INSERT INTO projects (name, siteAddress, clientName, projectCode, notes, coverFileName, createdAt, updatedAt) VALUES ('B', '', '', '', '', '', 1, 1)",
        )
        db.execSQL(
            "INSERT INTO punch_items (projectId, itemNumber, title, location, trade, priority, status, assignee, notes, createdAt, updatedAt) VALUES (1, 1, 'Door', '', 'General', 'MEDIUM', 'OPEN', '', '', 1, 1)",
        )
        db.execSQL(
            "INSERT INTO punch_items (projectId, itemNumber, title, location, trade, priority, status, assignee, notes, createdAt, updatedAt) VALUES (1, 15, 'Highest', '', 'General', 'MEDIUM', 'OPEN', '', '', 1, 1)",
        )

        FieldPunchDatabase.MIGRATION_3_4.migrate(db)

        db.query("SELECT deletedAt FROM punch_items WHERE itemNumber = 15").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.isNull(0)).isTrue()
        }
        db.query("SELECT nextItemNumber FROM projects WHERE id = 1").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getInt(0)).isEqualTo(16)
        }
        db.query("SELECT nextItemNumber FROM projects WHERE id = 2").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getInt(0)).isEqualTo(1)
        }
        helper.close()
    }

    @Test
    fun migration4To5AddsAuthorNameWithoutRewritingExistingHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(4) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `punch_updates` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `punchItemId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `body` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`punchItemId`) REFERENCES `punch_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                            )
                        }

                        override fun onUpgrade(
                            db: androidx.sqlite.db.SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        val db = helper.writableDatabase
        db.execSQL(
            "INSERT INTO punch_updates (punchItemId, kind, body, createdAt) VALUES (1, 'MANUAL', 'Existing note', 10)",
        )

        FieldPunchDatabase.MIGRATION_4_5.migrate(db)

        db.query("SELECT body, authorName FROM punch_updates WHERE id = 1").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("Existing note")
            assertThat(cursor.getString(1)).isEqualTo("")
        }
        helper.close()
    }
}

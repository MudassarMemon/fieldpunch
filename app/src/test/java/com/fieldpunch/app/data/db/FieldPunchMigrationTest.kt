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
}

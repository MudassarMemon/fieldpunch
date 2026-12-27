package com.fieldpunch.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.fieldpunch.app.data.model.ConstructionTrades

@Database(
    entities = [
        ProjectEntity::class,
        PunchItemEntity::class,
        PhotoEntity::class,
        ProjectTradeEntity::class,
        ProjectSubcontractorEntity::class,
        PunchItemTradeEntity::class,
        PunchItemSubcontractorEntity::class,
        PunchUpdateEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class FieldPunchDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun punchItemDao(): PunchItemDao
    abstract fun photoDao(): PhotoDao
    abstract fun projectTradeDao(): ProjectTradeDao
    abstract fun projectSubcontractorDao(): ProjectSubcontractorDao
    abstract fun punchItemTradeDao(): PunchItemTradeDao
    abstract fun punchItemSubcontractorDao(): PunchItemSubcontractorDao
    abstract fun punchUpdateDao(): PunchUpdateDao

    companion object {
        const val NAME = "fieldpunch.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_trades` (
                      `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      `projectId` INTEGER NOT NULL,
                      `name` TEXT NOT NULL,
                      FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_project_trades_projectId` ON `project_trades` (`projectId`)")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_project_trades_projectId_name` ON `project_trades` (`projectId`, `name`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `project_subcontractors` (
                      `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      `projectId` INTEGER NOT NULL,
                      `name` TEXT NOT NULL,
                      FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_project_subcontractors_projectId` ON `project_subcontractors` (`projectId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_project_subcontractors_projectId_name` ON `project_subcontractors` (`projectId`, `name`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `punch_item_trades` (
                      `punchItemId` INTEGER NOT NULL,
                      `tradeName` TEXT NOT NULL,
                      PRIMARY KEY(`punchItemId`, `tradeName`),
                      FOREIGN KEY(`punchItemId`) REFERENCES `punch_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_punch_item_trades_punchItemId` ON `punch_item_trades` (`punchItemId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `punch_item_subcontractors` (
                      `punchItemId` INTEGER NOT NULL,
                      `subcontractorName` TEXT NOT NULL,
                      `isCompleted` INTEGER NOT NULL,
                      `completedAt` INTEGER,
                      PRIMARY KEY(`punchItemId`, `subcontractorName`),
                      FOREIGN KEY(`punchItemId`) REFERENCES `punch_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_punch_item_subcontractors_punchItemId` ON `punch_item_subcontractors` (`punchItemId`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `punch_updates` (
                      `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      `punchItemId` INTEGER NOT NULL,
                      `kind` TEXT NOT NULL,
                      `body` TEXT NOT NULL,
                      `createdAt` INTEGER NOT NULL,
                      FOREIGN KEY(`punchItemId`) REFERENCES `punch_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_punch_updates_punchItemId` ON `punch_updates` (`punchItemId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `photos_new` (
                      `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      `projectId` INTEGER NOT NULL,
                      `punchItemId` INTEGER,
                      `updateId` INTEGER,
                      `fileName` TEXT NOT NULL,
                      `originalFileName` TEXT NOT NULL,
                      `tag` TEXT NOT NULL,
                      `caption` TEXT NOT NULL,
                      `sortOrder` INTEGER NOT NULL,
                      `createdAt` INTEGER NOT NULL,
                      `capturedAtMillis` INTEGER NOT NULL,
                      `latitude` REAL,
                      `longitude` REAL,
                      `compassHeadingDegrees` REAL,
                      `markupJson` TEXT NOT NULL,
                      `isWalkPhoto` INTEGER NOT NULL,
                      FOREIGN KEY(`projectId`) REFERENCES `projects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                      FOREIGN KEY(`punchItemId`) REFERENCES `punch_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO photos_new (
                      id, projectId, punchItemId, updateId, fileName, originalFileName, tag, caption, sortOrder,
                      createdAt, capturedAtMillis, latitude, longitude, compassHeadingDegrees, markupJson, isWalkPhoto
                    )
                    SELECT id, projectId, punchItemId, NULL, fileName, '', tag, caption, sortOrder,
                      createdAt, createdAt, NULL, NULL, NULL, '', 0
                    FROM photos
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE photos")
                db.execSQL("ALTER TABLE photos_new RENAME TO photos")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_photos_projectId` ON `photos` (`projectId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_photos_punchItemId` ON `photos` (`punchItemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_photos_updateId` ON `photos` (`updateId`)")

                db.query("SELECT id FROM projects").use { cursor ->
                    while (cursor.moveToNext()) {
                        val projectId = cursor.getLong(0)
                        ConstructionTrades.seeded.forEach { trade ->
                            db.execSQL(
                                "INSERT OR IGNORE INTO project_trades (projectId, name) VALUES (?, ?)",
                                arrayOf<Any>(projectId, trade),
                            )
                        }
                    }
                }
                db.query("SELECT id, projectId, trade, assignee FROM punch_items").use { cursor ->
                    while (cursor.moveToNext()) {
                        val itemId = cursor.getLong(0)
                        val projectId = cursor.getLong(1)
                        val trade = cursor.getString(2).orEmpty().ifBlank { "General" }
                        val assignee = cursor.getString(3).orEmpty()
                        db.execSQL(
                            "INSERT OR IGNORE INTO project_trades (projectId, name) VALUES (?, ?)",
                            arrayOf<Any>(projectId, trade),
                        )
                        db.execSQL(
                            "INSERT OR IGNORE INTO punch_item_trades (punchItemId, tradeName) VALUES (?, ?)",
                            arrayOf<Any>(itemId, trade),
                        )
                        if (assignee.isNotBlank()) {
                            db.execSQL(
                                "INSERT OR IGNORE INTO project_subcontractors (projectId, name) VALUES (?, ?)",
                                arrayOf<Any>(projectId, assignee),
                            )
                            db.execSQL(
                                "INSERT OR IGNORE INTO punch_item_subcontractors (punchItemId, subcontractorName, isCompleted, completedAt) VALUES (?, ?, 0, NULL)",
                                arrayOf<Any>(itemId, assignee),
                            )
                        }
                    }
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN coverFileName TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE punch_items SET status = 'IN_PROGRESS' WHERE status = 'PARTIALLY_COMPLETED'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE punch_items ADD COLUMN deletedAt INTEGER")
                db.execSQL("ALTER TABLE projects ADD COLUMN nextItemNumber INTEGER NOT NULL DEFAULT 1")
                db.execSQL(
                    """
                    UPDATE projects SET nextItemNumber =
                      COALESCE((SELECT MAX(itemNumber) FROM punch_items WHERE projectId = projects.id), 0) + 1
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE punch_updates ADD COLUMN authorName TEXT NOT NULL DEFAULT ''")
            }
        }

        fun create(context: Context): FieldPunchDatabase =
            Room.databaseBuilder(context.applicationContext, FieldPunchDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()

        fun createInMemory(context: Context): FieldPunchDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, FieldPunchDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }
}

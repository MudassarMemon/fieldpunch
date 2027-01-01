package com.fieldpunch.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class FieldPunchTypeConverters {
    @TypeConverter
    fun fromStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun toStringList(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    @TypeConverter
    fun fromSubcontractorList(list: List<PunchItemSubcontractor>): String {
        val arr = JSONArray()
        for (sub in list) {
            val obj = JSONObject()
            obj.put("name", sub.subcontractorName)
            obj.put("done", sub.isCompleted)
            if (sub.completedAt != null) obj.put("at", sub.completedAt)
            arr.put(obj)
        }
        return arr.toString()
    }

    @TypeConverter
    fun toSubcontractorList(json: String): List<PunchItemSubcontractor> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                PunchItemSubcontractor(
                    subcontractorName = obj.optString("name", ""),
                    isCompleted = obj.optBoolean("done", false),
                    completedAt = if (obj.has("at") && !obj.isNull("at")) obj.optLong("at") else null,
                )
            }.filter { it.subcontractorName.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    @TypeConverter
    fun fromPunchStatus(status: PunchStatus): String = status.name

    @TypeConverter
    fun toPunchStatus(value: String): PunchStatus = PunchStatus.parse(value)

    @TypeConverter
    fun fromPunchPriority(priority: PunchPriority): String = priority.name

    @TypeConverter
    fun toPunchPriority(value: String): PunchPriority = PunchPriority.parse(value)

    @TypeConverter
    fun fromPhotoTag(tag: PhotoTag): String = tag.name

    @TypeConverter
    fun toPhotoTag(value: String): PhotoTag = PhotoTag.parse(value)

    @TypeConverter
    fun fromUpdateKind(kind: UpdateKind): String = kind.name

    @TypeConverter
    fun toUpdateKind(value: String): UpdateKind = UpdateKind.parse(value)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAll(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PunchItemDao {
    @Query("SELECT * FROM punch_items ORDER BY itemNumber ASC")
    fun observeAll(): Flow<List<PunchItemEntity>>

    @Query("SELECT * FROM punch_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PunchItemEntity?

    @Query("SELECT * FROM punch_items WHERE projectId = :projectId ORDER BY itemNumber ASC")
    suspend fun getByProject(projectId: Long): List<PunchItemEntity>

    @Query("SELECT * FROM punch_items WHERE projectId = :projectId AND deletedAt IS NOT NULL")
    suspend fun getDeletedByProject(projectId: Long): List<PunchItemEntity>

    @Query("SELECT * FROM punch_items WHERE deletedAt IS NOT NULL AND deletedAt <= :cutoffMillis")
    suspend fun getExpiredDeleted(cutoffMillis: Long): List<PunchItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PunchItemEntity): Long

    @Update
    suspend fun update(item: PunchItemEntity)

    @Query("DELETE FROM punch_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM punch_items WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: Long)
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos")
    suspend fun getAll(): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PhotoEntity?

    @Query("SELECT * FROM photos WHERE punchItemId = :itemId")
    suspend fun getByItem(itemId: Long): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE projectId = :projectId")
    suspend fun getByProject(projectId: Long): List<PhotoEntity>

    @Query("SELECT COUNT(*) FROM photos WHERE punchItemId = :itemId AND updateId IS NULL")
    suspend fun countPrimaryForItem(itemId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(photo: PhotoEntity): Long

    @Update
    suspend fun update(photo: PhotoEntity)

    @Query("DELETE FROM photos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM photos WHERE punchItemId = :itemId")
    suspend fun deleteByItem(itemId: Long)

    @Query("DELETE FROM photos WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: Long)
}

@Dao
interface PunchUpdateDao {
    @Query("SELECT * FROM punch_updates ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<PunchUpdateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(update: PunchUpdateEntity): Long

    @Query("DELETE FROM punch_updates WHERE punchItemId = :itemId")
    suspend fun deleteByItem(itemId: Long)

    @Query("DELETE FROM punch_updates WHERE punchItemId IN (SELECT id FROM punch_items WHERE projectId = :projectId)")
    suspend fun deleteByProject(projectId: Long)
}

@Database(
    entities = [
        ProjectEntity::class,
        PunchItemEntity::class,
        PhotoEntity::class,
        PunchUpdateEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(FieldPunchTypeConverters::class)
abstract class FieldPunchDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun punchItemDao(): PunchItemDao
    abstract fun photoDao(): PhotoDao
    abstract fun punchUpdateDao(): PunchUpdateDao

    companion object {
        // v1.2.0 used "fieldpunch.db" (Room schema v5, 8 tables). Open a new database file so
        // upgrading from v1.2.0 never crashes with a downgrade/schema mismatch; leave old file intact.
        const val DATABASE_NAME = "fieldpunch_v13.db"

        @Volatile
        private var instance: FieldPunchDatabase? = null

        fun getInstance(context: Context): FieldPunchDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FieldPunchDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
        }
    }
}

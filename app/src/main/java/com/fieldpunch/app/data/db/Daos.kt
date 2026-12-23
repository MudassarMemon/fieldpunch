package com.fieldpunch.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAll(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeById(id: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getById(id: Long): ProjectEntity?

    @Insert
    suspend fun insert(project: ProjectEntity): Long

    @Update
    suspend fun update(project: ProjectEntity)

    @Delete
    suspend fun delete(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int
}

@Dao
interface PunchItemDao {
    @Query("SELECT * FROM punch_items WHERE projectId = :projectId ORDER BY itemNumber ASC")
    fun observeByProject(projectId: Long): Flow<List<PunchItemEntity>>

    @Query("SELECT * FROM punch_items WHERE projectId = :projectId ORDER BY itemNumber ASC")
    suspend fun getByProject(projectId: Long): List<PunchItemEntity>

    @Query("SELECT * FROM punch_items WHERE id = :id")
    fun observeById(id: Long): Flow<PunchItemEntity?>

    @Query("SELECT * FROM punch_items WHERE id = :id")
    suspend fun getById(id: Long): PunchItemEntity?

    @Query("SELECT * FROM punch_items")
    fun observeAll(): Flow<List<PunchItemEntity>>

    @Query("SELECT * FROM punch_items")
    suspend fun getAll(): List<PunchItemEntity>

    @Insert
    suspend fun insert(item: PunchItemEntity): Long

    @Update
    suspend fun update(item: PunchItemEntity)

    @Delete
    suspend fun delete(item: PunchItemEntity)

    @Query("DELETE FROM punch_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COALESCE(MAX(itemNumber), 0) FROM punch_items WHERE projectId = :projectId")
    suspend fun maxItemNumber(projectId: Long): Int

    @Query("SELECT COUNT(*) FROM punch_items WHERE projectId = :projectId AND status = :status")
    suspend fun countByStatus(projectId: Long, status: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM punch_items
        WHERE projectId = :projectId
          AND (:status IS NULL OR status = :status)
          AND (:trade IS NULL OR trade = :trade)
          AND (:priority IS NULL OR priority = :priority)
          AND (
            :query = '' OR
            title LIKE '%' || :query || '%' OR
            location LIKE '%' || :query || '%' OR
            trade LIKE '%' || :query || '%' OR
            assignee LIKE '%' || :query || '%' OR
            notes LIKE '%' || :query || '%'
          )
        """,
    )
    suspend fun countFiltered(
        projectId: Long,
        status: String?,
        trade: String?,
        priority: String?,
        query: String,
    ): Int

    @Query(
        """
        SELECT * FROM punch_items
        WHERE projectId = :projectId
          AND (:status IS NULL OR status = :status)
          AND (:trade IS NULL OR trade = :trade)
          AND (:priority IS NULL OR priority = :priority)
          AND (
            :query = '' OR
            title LIKE '%' || :query || '%' OR
            location LIKE '%' || :query || '%' OR
            trade LIKE '%' || :query || '%' OR
            assignee LIKE '%' || :query || '%' OR
            notes LIKE '%' || :query || '%'
          )
        ORDER BY itemNumber ASC
        """,
    )
    suspend fun getFiltered(
        projectId: Long,
        status: String?,
        trade: String?,
        priority: String?,
        query: String,
    ): List<PunchItemEntity>
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos WHERE punchItemId = :punchItemId ORDER BY sortOrder ASC, id ASC")
    fun observeByItem(punchItemId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE punchItemId = :punchItemId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByItem(punchItemId: Long): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE projectId = :projectId ORDER BY punchItemId ASC, sortOrder ASC")
    suspend fun getByProject(projectId: Long): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE projectId = :projectId")
    fun observeByProject(projectId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE id = :id")
    suspend fun getById(id: Long): PhotoEntity?

    @Query("SELECT * FROM photos")
    suspend fun getAll(): List<PhotoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(photo: PhotoEntity): Long

    @Update
    suspend fun update(photo: PhotoEntity)

    @Delete
    suspend fun delete(photo: PhotoEntity)

    @Query("DELETE FROM photos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM photos WHERE punchItemId = :punchItemId")
    suspend fun countByItem(punchItemId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM photos WHERE punchItemId = :punchItemId")
    suspend fun maxSortOrder(punchItemId: Long): Int
}

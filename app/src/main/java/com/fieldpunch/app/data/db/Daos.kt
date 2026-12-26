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
    @Query("SELECT * FROM punch_items WHERE projectId = :projectId AND deletedAt IS NULL ORDER BY itemNumber ASC")
    fun observeByProject(projectId: Long): Flow<List<PunchItemEntity>>

    @Query("SELECT * FROM punch_items WHERE projectId = :projectId AND deletedAt IS NULL ORDER BY itemNumber ASC")
    suspend fun getByProject(projectId: Long): List<PunchItemEntity>

    @Query("SELECT * FROM punch_items WHERE projectId = :projectId ORDER BY itemNumber ASC")
    fun observeAllByProject(projectId: Long): Flow<List<PunchItemEntity>>

    @Query("SELECT * FROM punch_items WHERE projectId = :projectId ORDER BY itemNumber ASC")
    suspend fun getAllByProject(projectId: Long): List<PunchItemEntity>

    @Query("SELECT * FROM punch_items WHERE projectId = :projectId AND deletedAt IS NOT NULL ORDER BY itemNumber ASC")
    fun observeDeletedByProject(projectId: Long): Flow<List<PunchItemEntity>>

    @Query("SELECT * FROM punch_items WHERE projectId = :projectId AND deletedAt IS NOT NULL ORDER BY itemNumber ASC")
    suspend fun getDeletedByProject(projectId: Long): List<PunchItemEntity>

    @Query("SELECT * FROM punch_items WHERE deletedAt IS NOT NULL AND deletedAt <= :cutoff")
    suspend fun getExpiredDeleted(cutoff: Long): List<PunchItemEntity>

    @Query("SELECT COUNT(*) FROM punch_items WHERE projectId = :projectId AND deletedAt IS NOT NULL")
    fun observeDeletedCount(projectId: Long): Flow<Int>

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

    @Query("SELECT COUNT(*) FROM punch_items WHERE projectId = :projectId AND status = :status AND deletedAt IS NULL")
    suspend fun countByStatus(projectId: Long, status: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM punch_items
        WHERE projectId = :projectId
          AND deletedAt IS NULL
          AND (:status IS NULL OR status = :status)
          AND (:trade IS NULL OR trade = :trade OR trade LIKE '%' || :trade || '%')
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
          AND deletedAt IS NULL
          AND (:status IS NULL OR status = :status)
          AND (:trade IS NULL OR trade = :trade OR trade LIKE '%' || :trade || '%')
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
    @Query("SELECT * FROM photos WHERE punchItemId = :punchItemId AND updateId IS NULL ORDER BY sortOrder ASC, id ASC")
    fun observeByItem(punchItemId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos WHERE punchItemId = :punchItemId AND updateId IS NULL ORDER BY sortOrder ASC, id ASC")
    suspend fun getByItem(punchItemId: Long): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE punchItemId = :punchItemId ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllForItem(punchItemId: Long): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE updateId = :updateId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByUpdate(updateId: Long): List<PhotoEntity>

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

    @Query("SELECT COUNT(*) FROM photos WHERE punchItemId = :punchItemId AND updateId IS NULL")
    suspend fun countByItem(punchItemId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM photos WHERE punchItemId = :punchItemId AND updateId IS NULL")
    suspend fun maxSortOrder(punchItemId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM photos WHERE projectId = :projectId AND isWalkPhoto = 1 AND punchItemId IS NULL")
    suspend fun maxWalkSortOrder(projectId: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM photos WHERE updateId = :updateId")
    suspend fun maxUpdateSortOrder(updateId: Long): Int
}

@Dao
interface ProjectTradeDao {
    @Query("SELECT * FROM project_trades WHERE projectId = :projectId ORDER BY name ASC")
    fun observeByProject(projectId: Long): Flow<List<ProjectTradeEntity>>

    @Query("SELECT * FROM project_trades WHERE projectId = :projectId ORDER BY name ASC")
    suspend fun getByProject(projectId: Long): List<ProjectTradeEntity>

    @Query("SELECT * FROM project_trades WHERE projectId = :projectId AND name = :name LIMIT 1")
    suspend fun find(projectId: Long, name: String): ProjectTradeEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(trade: ProjectTradeEntity): Long

    @Query("DELETE FROM project_trades WHERE projectId = :projectId AND name = :name")
    suspend fun deleteByName(projectId: Long, name: String)
}

@Dao
interface ProjectSubcontractorDao {
    @Query("SELECT * FROM project_subcontractors WHERE projectId = :projectId ORDER BY name ASC")
    fun observeByProject(projectId: Long): Flow<List<ProjectSubcontractorEntity>>

    @Query("SELECT * FROM project_subcontractors WHERE projectId = :projectId ORDER BY name ASC")
    suspend fun getByProject(projectId: Long): List<ProjectSubcontractorEntity>

    @Query("SELECT * FROM project_subcontractors WHERE projectId = :projectId AND name = :name LIMIT 1")
    suspend fun find(projectId: Long, name: String): ProjectSubcontractorEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(sub: ProjectSubcontractorEntity): Long

    @Query("DELETE FROM project_subcontractors WHERE projectId = :projectId AND name = :name")
    suspend fun deleteByName(projectId: Long, name: String)
}

@Dao
interface PunchItemTradeDao {
    @Query("SELECT * FROM punch_item_trades WHERE punchItemId = :punchItemId ORDER BY tradeName ASC")
    suspend fun getByItem(punchItemId: Long): List<PunchItemTradeEntity>

    @Query("SELECT * FROM punch_item_trades")
    fun observeAll(): Flow<List<PunchItemTradeEntity>>

    @Query("SELECT * FROM punch_item_trades")
    suspend fun getAll(): List<PunchItemTradeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(row: PunchItemTradeEntity)

    @Query("DELETE FROM punch_item_trades WHERE punchItemId = :punchItemId")
    suspend fun deleteByItem(punchItemId: Long)
}

@Dao
interface PunchItemSubcontractorDao {
    @Query("SELECT * FROM punch_item_subcontractors WHERE punchItemId = :punchItemId ORDER BY subcontractorName ASC")
    fun observeByItem(punchItemId: Long): Flow<List<PunchItemSubcontractorEntity>>

    @Query("SELECT * FROM punch_item_subcontractors WHERE punchItemId = :punchItemId ORDER BY subcontractorName ASC")
    suspend fun getByItem(punchItemId: Long): List<PunchItemSubcontractorEntity>

    @Query("SELECT * FROM punch_item_subcontractors")
    fun observeAll(): Flow<List<PunchItemSubcontractorEntity>>

    @Query("SELECT * FROM punch_item_subcontractors")
    suspend fun getAll(): List<PunchItemSubcontractorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(row: PunchItemSubcontractorEntity)

    @Update
    suspend fun update(row: PunchItemSubcontractorEntity)

    @Query("DELETE FROM punch_item_subcontractors WHERE punchItemId = :punchItemId")
    suspend fun deleteByItem(punchItemId: Long)

    @Query("SELECT * FROM punch_item_subcontractors WHERE punchItemId = :punchItemId AND subcontractorName = :name LIMIT 1")
    suspend fun find(punchItemId: Long, name: String): PunchItemSubcontractorEntity?
}

@Dao
interface PunchUpdateDao {
    @Query("SELECT * FROM punch_updates WHERE punchItemId = :punchItemId ORDER BY createdAt ASC, id ASC")
    fun observeByItem(punchItemId: Long): Flow<List<PunchUpdateEntity>>

    @Query("SELECT * FROM punch_updates WHERE punchItemId = :punchItemId ORDER BY createdAt ASC, id ASC")
    suspend fun getByItem(punchItemId: Long): List<PunchUpdateEntity>

    @Query("SELECT * FROM punch_updates")
    suspend fun getAll(): List<PunchUpdateEntity>

    @Query("SELECT COUNT(*) FROM punch_updates WHERE punchItemId = :punchItemId")
    suspend fun countByItem(punchItemId: Long): Int

    @Insert
    suspend fun insert(update: PunchUpdateEntity): Long

    @Query("DELETE FROM punch_updates WHERE id = :id")
    suspend fun deleteById(id: Long)
}

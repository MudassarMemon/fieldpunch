package com.fieldpunch.app.data.repo

import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.ProjectWithCounts
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.db.PunchItemWithPhotos
import com.fieldpunch.app.data.db.StatusCounts
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FieldPunchRepository(
    private val db: FieldPunchDatabase,
    private val photoStorage: PhotoStorage,
) {
    private val projects = db.projectDao()
    private val items = db.punchItemDao()
    private val photos = db.photoDao()

    fun observeProjectsWithCounts(): Flow<List<ProjectWithCounts>> =
        combine(projects.observeAll(), items.observeAll()) { projectList, itemList ->
            val grouped = itemList.groupBy { it.projectId }
            projectList.map { project ->
                ProjectWithCounts(project, countsFor(grouped[project.id].orEmpty()))
            }
        }

    fun observeProject(id: Long): Flow<ProjectEntity?> = projects.observeById(id)

    fun observeItems(projectId: Long): Flow<List<PunchItemEntity>> = items.observeByProject(projectId)

    fun observeItem(id: Long): Flow<PunchItemEntity?> = items.observeById(id)

    fun observePhotos(punchItemId: Long): Flow<List<PhotoEntity>> = photos.observeByItem(punchItemId)

    fun observeProjectPhotos(projectId: Long): Flow<List<PhotoEntity>> = photos.observeByProject(projectId)

    suspend fun getProject(id: Long): ProjectEntity? = projects.getById(id)

    suspend fun getItem(id: Long): PunchItemEntity? = items.getById(id)

    suspend fun getPhoto(id: Long): PhotoEntity? = photos.getById(id)

    suspend fun getItems(projectId: Long): List<PunchItemEntity> = items.getByProject(projectId)

    suspend fun getPhotosForItem(punchItemId: Long): List<PhotoEntity> = photos.getByItem(punchItemId)

    suspend fun getPhotosForProject(projectId: Long): List<PhotoEntity> = photos.getByProject(projectId)

    suspend fun getItemsWithPhotos(projectId: Long): List<PunchItemWithPhotos> {
        val itemList = items.getByProject(projectId)
        val photoList = photos.getByProject(projectId).groupBy { it.punchItemId }
        return itemList.map { PunchItemWithPhotos(it, photoList[it.id].orEmpty()) }
    }

    suspend fun statusCounts(projectId: Long): StatusCounts = countsFor(items.getByProject(projectId))

    suspend fun filteredItems(
        projectId: Long,
        status: PunchStatus?,
        trade: String?,
        priority: PunchPriority?,
        query: String,
    ): List<PunchItemEntity> = items.getFiltered(
        projectId = projectId,
        status = status?.name,
        trade = trade,
        priority = priority?.name,
        query = query.trim(),
    )

    suspend fun createProject(
        name: String,
        siteAddress: String,
        clientName: String,
        projectCode: String,
        notes: String,
        now: Long = System.currentTimeMillis(),
    ): Long {
        require(name.isNotBlank()) { "Project name is required" }
        val id = projects.insert(
            ProjectEntity(
                name = name.trim(),
                siteAddress = siteAddress.trim(),
                clientName = clientName.trim(),
                projectCode = projectCode.trim(),
                notes = notes.trim(),
                createdAt = now,
                updatedAt = now,
            ),
        )
        photoStorage.ensurePhotosDir(id)
        return id
    }

    suspend fun updateProject(project: ProjectEntity, now: Long = System.currentTimeMillis()) {
        require(project.name.isNotBlank()) { "Project name is required" }
        projects.update(project.copy(name = project.name.trim(), updatedAt = now))
    }

    suspend fun deleteProject(projectId: Long) {
        val project = projects.getById(projectId) ?: return
        projects.delete(project)
        photoStorage.deleteProjectFiles(projectId)
    }

    suspend fun createItem(
        projectId: Long,
        title: String,
        location: String,
        trade: String,
        priority: PunchPriority,
        status: PunchStatus,
        assignee: String,
        dueDateEpochDay: Long?,
        notes: String,
        now: Long = System.currentTimeMillis(),
    ): Long {
        require(title.isNotBlank()) { "Title is required" }
        val number = items.maxItemNumber(projectId) + 1
        val id = items.insert(
            PunchItemEntity(
                projectId = projectId,
                itemNumber = number,
                title = title.trim(),
                location = location.trim(),
                trade = trade.trim().ifBlank { "General" },
                priority = priority.name,
                status = status.name,
                assignee = assignee.trim(),
                dueDateEpochDay = dueDateEpochDay,
                notes = notes.trim(),
                createdAt = now,
                updatedAt = now,
            ),
        )
        touchProject(projectId, now)
        return id
    }

    suspend fun updateItem(item: PunchItemEntity, now: Long = System.currentTimeMillis()) {
        require(item.title.isNotBlank()) { "Title is required" }
        items.update(
            item.copy(
                title = item.title.trim(),
                location = item.location.trim(),
                trade = item.trade.trim().ifBlank { "General" },
                assignee = item.assignee.trim(),
                notes = item.notes.trim(),
                updatedAt = now,
            ),
        )
        touchProject(item.projectId, now)
    }

    suspend fun cycleItemStatus(itemId: Long, now: Long = System.currentTimeMillis()) {
        val item = items.getById(itemId) ?: return
        val next = PunchStatus.fromStorage(item.status).next()
        items.update(item.copy(status = next.name, updatedAt = now))
        touchProject(item.projectId, now)
    }

    suspend fun deleteItem(itemId: Long) {
        val item = items.getById(itemId) ?: return
        val itemPhotos = photos.getByItem(itemId)
        items.delete(item)
        itemPhotos.forEach { photoStorage.deletePhoto(item.projectId, it.fileName) }
        touchProject(item.projectId)
        cleanupProjectOrphans(item.projectId)
    }

    suspend fun addPhotoFromFile(
        projectId: Long,
        punchItemId: Long,
        source: java.io.File,
        tag: PhotoTag,
        caption: String,
        now: Long = System.currentTimeMillis(),
    ): Long {
        val fileName = photoStorage.importFromFile(projectId, source)
        return insertPhoto(projectId, punchItemId, fileName, tag, caption, now)
    }

    suspend fun addPhotoFromUri(
        projectId: Long,
        punchItemId: Long,
        uri: android.net.Uri,
        tag: PhotoTag,
        caption: String,
        now: Long = System.currentTimeMillis(),
    ): Long {
        val fileName = photoStorage.importFromUri(projectId, uri)
        return insertPhoto(projectId, punchItemId, fileName, tag, caption, now)
    }

    suspend fun addGeneratedPhoto(
        projectId: Long,
        punchItemId: Long,
        tag: PhotoTag,
        caption: String,
        now: Long = System.currentTimeMillis(),
        writer: (java.io.File) -> Unit,
    ): Long {
        val fileName = photoStorage.writeGeneratedJpeg(projectId, writer)
        return insertPhoto(projectId, punchItemId, fileName, tag, caption, now)
    }

    suspend fun updatePhoto(photo: PhotoEntity) {
        photos.update(photo)
    }

    suspend fun deletePhoto(photoId: Long) {
        val photo = photos.getById(photoId) ?: return
        photos.delete(photo)
        photoStorage.deletePhoto(photo.projectId, photo.fileName)
    }

    suspend fun cleanupProjectOrphans(projectId: Long): Int {
        val known = photos.getByProject(projectId).map { it.fileName }.toSet()
        return photoStorage.cleanupOrphans(projectId, known)
    }

    suspend fun cleanupAllOrphans(): Int {
        val projectIds = projects.getAll().map { it.id }.toSet()
        val known = photos.getAll().groupBy { it.projectId }.mapValues { entry ->
            entry.value.map { it.fileName }.toSet()
        }
        val map = projectIds.associateWith { known[it].orEmpty() }
        return photoStorage.cleanupAllOrphans(map)
    }

    fun photoFile(projectId: Long, fileName: String) = photoStorage.photoFile(projectId, fileName)

    private suspend fun insertPhoto(
        projectId: Long,
        punchItemId: Long,
        fileName: String,
        tag: PhotoTag,
        caption: String,
        now: Long,
    ): Long {
        val order = photos.maxSortOrder(punchItemId) + 1
        val id = photos.insert(
            PhotoEntity(
                projectId = projectId,
                punchItemId = punchItemId,
                fileName = fileName,
                tag = tag.name,
                caption = caption.trim(),
                sortOrder = order,
                createdAt = now,
            ),
        )
        touchProject(projectId, now)
        return id
    }

    private suspend fun touchProject(projectId: Long, now: Long = System.currentTimeMillis()) {
        val project = projects.getById(projectId) ?: return
        projects.update(project.copy(updatedAt = now))
    }

    companion object {
        fun countsFor(itemList: List<PunchItemEntity>): StatusCounts {
            var open = 0
            var inProgress = 0
            var closed = 0
            itemList.forEach { item ->
                when (PunchStatus.fromStorage(item.status)) {
                    PunchStatus.OPEN -> open++
                    PunchStatus.IN_PROGRESS -> inProgress++
                    PunchStatus.CLOSED -> closed++
                }
            }
            return StatusCounts(open, inProgress, closed)
        }
    }
}

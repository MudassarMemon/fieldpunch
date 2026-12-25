package com.fieldpunch.app.data.repo

import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.db.FieldPunchDatabase
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.ProjectSubcontractorEntity
import com.fieldpunch.app.data.db.ProjectTradeEntity
import com.fieldpunch.app.data.db.ProjectWithCounts
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.db.PunchItemSubcontractorEntity
import com.fieldpunch.app.data.db.PunchItemTradeEntity
import com.fieldpunch.app.data.db.PunchItemWithPhotos
import com.fieldpunch.app.data.db.PunchUpdateEntity
import com.fieldpunch.app.data.db.PunchUpdateWithPhotos
import com.fieldpunch.app.data.db.StatusCounts
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.PhotoMarkup
import com.fieldpunch.app.data.model.ConstructionTrades
import com.fieldpunch.app.data.model.PhotoMetadata
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchEditAudit
import com.fieldpunch.app.data.model.PunchEditSnapshot
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.UpdateKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class FieldPunchRepository(
    private val db: FieldPunchDatabase,
    private val photoStorage: PhotoStorage,
) {
    private val projects = db.projectDao()
    private val items = db.punchItemDao()
    private val photos = db.photoDao()
    private val projectTrades = db.projectTradeDao()
    private val projectSubs = db.projectSubcontractorDao()
    private val itemTrades = db.punchItemTradeDao()
    private val itemSubs = db.punchItemSubcontractorDao()
    private val updates = db.punchUpdateDao()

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

    fun observeWalkPhotos(projectId: Long): Flow<List<PhotoEntity>> = photos.observeWalkPhotos(projectId)

    fun observeProjectTrades(projectId: Long): Flow<List<ProjectTradeEntity>> = projectTrades.observeByProject(projectId)

    fun observeProjectSubcontractors(projectId: Long): Flow<List<ProjectSubcontractorEntity>> =
        projectSubs.observeByProject(projectId)

    fun observeItemSubcontractors(punchItemId: Long): Flow<List<PunchItemSubcontractorEntity>> =
        itemSubs.observeByItem(punchItemId)

    fun observeUpdates(punchItemId: Long): Flow<List<PunchUpdateEntity>> = updates.observeByItem(punchItemId)

    fun observeAllItemTrades() = itemTrades.observeAll()

    fun observeAllItemSubs() = itemSubs.observeAll()

    suspend fun getProject(id: Long): ProjectEntity? = projects.getById(id)

    suspend fun getItem(id: Long): PunchItemEntity? = items.getById(id)

    suspend fun getPhoto(id: Long): PhotoEntity? = photos.getById(id)

    suspend fun getItems(projectId: Long): List<PunchItemEntity> = items.getByProject(projectId)

    suspend fun getPhotosForItem(punchItemId: Long): List<PhotoEntity> = photos.getByItem(punchItemId)

    suspend fun getAllPhotosForItem(punchItemId: Long): List<PhotoEntity> = photos.getAllForItem(punchItemId)

    suspend fun getPhotosForProject(projectId: Long): List<PhotoEntity> = photos.getByProject(projectId)

    suspend fun getWalkPhotos(projectId: Long): List<PhotoEntity> = photos.getWalkPhotos(projectId)

    suspend fun getProjectTrades(projectId: Long): List<String> = projectTrades.getByProject(projectId).map { it.name }

    suspend fun getProjectSubcontractors(projectId: Long): List<String> =
        projectSubs.getByProject(projectId).map { it.name }

    suspend fun getItemTrades(punchItemId: Long): List<String> = itemTrades.getByItem(punchItemId).map { it.tradeName }

    suspend fun getItemSubcontractors(punchItemId: Long): List<PunchItemSubcontractorEntity> =
        itemSubs.getByItem(punchItemId)

    suspend fun getUpdates(punchItemId: Long): List<PunchUpdateEntity> = updates.getByItem(punchItemId)

    suspend fun getUpdateCount(punchItemId: Long): Int = updates.countByItem(punchItemId)

    suspend fun getItemsWithPhotos(projectId: Long): List<PunchItemWithPhotos> {
        val itemList = items.getByProject(projectId)
        val photoList = photos.getByProject(projectId)
        val trades = itemTrades.getAll().groupBy { it.punchItemId }
        val subs = itemSubs.getAll().groupBy { it.punchItemId }
        val updateRows = updates.getAll().groupBy { it.punchItemId }
        return itemList.map { item ->
            val itemPhotos = photoList.filter { it.punchItemId == item.id && it.updateId == null }
            val itemUpdates = updateRows[item.id].orEmpty().map { update ->
                PunchUpdateWithPhotos(update, photoList.filter { it.updateId == update.id })
            }
            PunchItemWithPhotos(
                item = item,
                photos = itemPhotos,
                trades = trades[item.id].orEmpty().map { it.tradeName }.ifEmpty { listOf(item.trade) },
                subcontractors = subs[item.id].orEmpty(),
                updates = itemUpdates,
            )
        }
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
        trades: List<String> = ConstructionTrades.seeded,
        subcontractors: List<String> = emptyList(),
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
        trades.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { addProjectTrade(id, it) }
        subcontractors.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { addProjectSubcontractor(id, it) }
        return id
    }

    suspend fun updateProject(project: ProjectEntity, now: Long = System.currentTimeMillis()) {
        require(project.name.isNotBlank()) { "Project name is required" }
        projects.update(project.copy(name = project.name.trim(), updatedAt = now))
    }

    suspend fun setProjectCoverFromFile(projectId: Long, source: File, now: Long = System.currentTimeMillis()) {
        val project = projects.getById(projectId) ?: return
        val fileName = photoStorage.importCoverFromFile(projectId, source)
        projects.update(project.copy(coverFileName = fileName, updatedAt = now))
    }

    suspend fun setProjectCoverFromUri(projectId: Long, uri: android.net.Uri, now: Long = System.currentTimeMillis()) {
        val project = projects.getById(projectId) ?: return
        val fileName = photoStorage.importCoverFromUri(projectId, uri)
        projects.update(project.copy(coverFileName = fileName, updatedAt = now))
    }

    fun coverFile(project: ProjectEntity): File? {
        if (project.coverFileName.isBlank()) return null
        val file = photoStorage.coverFile(project.id, project.coverFileName)
        return file.takeIf { it.exists() }
    }

    suspend fun clearProjectCover(projectId: Long, now: Long = System.currentTimeMillis()) {
        val project = projects.getById(projectId) ?: return
        if (project.coverFileName.isNotBlank()) {
            photoStorage.deleteCover(projectId, project.coverFileName)
        }
        projects.update(project.copy(coverFileName = "", updatedAt = now))
    }

    suspend fun deleteProject(projectId: Long) {
        val project = projects.getById(projectId) ?: return
        projects.delete(project)
        photoStorage.deleteProjectFiles(projectId)
    }

    suspend fun addProjectTrade(projectId: Long, name: String): String {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "Trade name is required" }
        projectTrades.insert(ProjectTradeEntity(projectId = projectId, name = trimmed))
        touchProject(projectId)
        return trimmed
    }

    suspend fun addProjectSubcontractor(projectId: Long, name: String): String {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "Subcontractor name is required" }
        projectSubs.insert(ProjectSubcontractorEntity(projectId = projectId, name = trimmed))
        touchProject(projectId)
        return trimmed
    }

    suspend fun removeProjectTrade(projectId: Long, name: String) {
        projectTrades.deleteByName(projectId, name)
        touchProject(projectId)
    }

    suspend fun removeProjectSubcontractor(projectId: Long, name: String) {
        projectSubs.deleteByName(projectId, name)
        touchProject(projectId)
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
        trades: List<String> = emptyList(),
        subcontractors: List<String> = emptyList(),
    ): Long {
        require(title.isNotBlank()) { "Title is required" }
        val resolvedTrades = normalizeNames(trades.ifEmpty { listOf(trade) }, fallback = "General")
        val resolvedSubs = normalizeNames(
            subcontractors.ifEmpty { listOfNotNull(assignee.trim().takeIf { it.isNotBlank() }) },
        )
        resolvedTrades.forEach { addProjectTrade(projectId, it) }
        resolvedSubs.forEach { addProjectSubcontractor(projectId, it) }
        val number = items.maxItemNumber(projectId) + 1
        val id = items.insert(
            PunchItemEntity(
                projectId = projectId,
                itemNumber = number,
                title = title.trim(),
                location = location.trim(),
                trade = resolvedTrades.joinToString(", "),
                priority = priority.name,
                status = status.name,
                assignee = resolvedSubs.joinToString(", "),
                dueDateEpochDay = dueDateEpochDay,
                notes = notes.trim(),
                createdAt = now,
                updatedAt = now,
            ),
        )
        replaceItemTrades(id, resolvedTrades)
        replaceItemSubcontractors(id, resolvedSubs, existing = emptyList())
        addUpdate(
            punchItemId = id,
            kind = UpdateKind.STATUS_CHANGE,
            body = "Item created as ${status.label}",
            now = now,
        )
        touchProject(projectId, now)
        return id
    }

    suspend fun createDraftFromPhotos(
        projectId: Long,
        sessionPhotos: List<SessionPhoto>,
        now: Long = System.currentTimeMillis(),
    ): Long {
        val title = defaultDraftTitle(now)
        val id = createItem(
            projectId = projectId,
            title = title,
            location = "",
            trade = "General",
            priority = PunchPriority.MEDIUM,
            status = PunchStatus.DRAFT,
            assignee = "",
            dueDateEpochDay = null,
            notes = "",
            now = now,
        )
        sessionPhotos.forEach { photo ->
            attachSessionPhoto(projectId, id, photo, PhotoTag.ISSUE, now)
        }
        return id
    }

    suspend fun updateItem(
        item: PunchItemEntity,
        now: Long = System.currentTimeMillis(),
        trades: List<String>? = null,
        subcontractors: List<String>? = null,
    ) {
        require(item.title.isNotBlank()) { "Title is required" }
        val existing = items.getById(item.id)
        val resolvedTrades = normalizeNames(
            trades ?: item.trade.split(",").map { it.trim() },
            fallback = "General",
        )
        val resolvedSubs = normalizeNames(
            subcontractors ?: item.assignee.split(",").map { it.trim() },
        )
        resolvedTrades.forEach { addProjectTrade(item.projectId, it) }
        resolvedSubs.forEach { addProjectSubcontractor(item.projectId, it) }
        val previousSubs = itemSubs.getByItem(item.id)
        val previousTrades = itemTrades.getByItem(item.id).map { it.tradeName }
        items.update(
            item.copy(
                title = item.title.trim(),
                location = item.location.trim(),
                trade = resolvedTrades.joinToString(", "),
                assignee = resolvedSubs.joinToString(", "),
                notes = item.notes.trim(),
                updatedAt = now,
            ),
        )
        replaceItemTrades(item.id, resolvedTrades)
        replaceItemSubcontractors(item.id, resolvedSubs, previousSubs)
        if (existing != null) {
            val before = PunchEditSnapshot(
                title = existing.title,
                location = existing.location,
                trades = previousTrades.ifEmpty { existing.trade.split(",").map { it.trim() } },
                subcontractors = previousSubs.map { it.subcontractorName },
                priority = existing.priority,
                status = existing.status,
                dueDateEpochDay = existing.dueDateEpochDay,
                notes = existing.notes,
            )
            val after = PunchEditSnapshot(
                title = item.title.trim(),
                location = item.location.trim(),
                trades = resolvedTrades,
                subcontractors = resolvedSubs,
                priority = item.priority,
                status = item.status,
                dueDateEpochDay = item.dueDateEpochDay,
                notes = item.notes.trim(),
            )
            PunchEditAudit.diff(before, after).forEach { body ->
                addUpdate(
                    punchItemId = item.id,
                    kind = if (body.startsWith("Status changed")) UpdateKind.STATUS_CHANGE else UpdateKind.EDIT,
                    body = body,
                    now = now,
                )
            }
        }
        applyPartialStatus(item.id, now)
        touchProject(item.projectId, now)
    }

    suspend fun cycleItemStatus(itemId: Long, now: Long = System.currentTimeMillis()) {
        val item = items.getById(itemId) ?: return
        val next = PunchStatus.fromStorage(item.status).next()
        items.update(item.copy(status = next.name, updatedAt = now))
        addUpdate(
            punchItemId = itemId,
            kind = UpdateKind.STATUS_CHANGE,
            body = "Status changed: ${PunchStatus.fromStorage(item.status).label} → ${next.label}",
            now = now,
        )
        touchProject(item.projectId, now)
    }

    suspend fun setSubcontractorCompleted(
        punchItemId: Long,
        subcontractorName: String,
        completed: Boolean,
        now: Long = System.currentTimeMillis(),
    ) {
        val row = itemSubs.find(punchItemId, subcontractorName) ?: return
        itemSubs.update(
            row.copy(
                isCompleted = completed,
                completedAt = if (completed) now else null,
            ),
        )
        addUpdate(
            punchItemId = punchItemId,
            kind = if (completed) UpdateKind.SUB_CHECKOFF else UpdateKind.SUB_REOPEN,
            body = if (completed) {
                "$subcontractorName marked complete"
            } else {
                "$subcontractorName reopened"
            },
            now = now,
        )
        applyPartialStatus(punchItemId, now)
        val item = items.getById(punchItemId) ?: return
        touchProject(item.projectId, now)
    }

    suspend fun deleteItem(itemId: Long) {
        val item = items.getById(itemId) ?: return
        val itemPhotos = photos.getAllForItem(itemId)
        items.delete(item)
        itemPhotos.forEach { deletePhotoFiles(it) }
        touchProject(item.projectId)
        cleanupProjectOrphans(item.projectId)
    }

    suspend fun addPhotoFromFile(
        projectId: Long,
        punchItemId: Long,
        source: File,
        tag: PhotoTag,
        caption: String,
        now: Long = System.currentTimeMillis(),
        metadata: PhotoMetadata = PhotoMetadata(capturedAtMillis = now),
        markup: List<MarkupAnnotation> = emptyList(),
        updateId: Long? = null,
    ): Long {
        val originalName = photoStorage.importFromFile(projectId, source)
        return insertProcessedPhoto(
            projectId = projectId,
            punchItemId = punchItemId,
            originalFileName = originalName,
            tag = tag,
            caption = caption,
            now = now,
            metadata = metadata,
            markup = markup,
            updateId = updateId,
            isWalkPhoto = false,
        )
    }

    suspend fun addPhotoFromUri(
        projectId: Long,
        punchItemId: Long,
        uri: android.net.Uri,
        tag: PhotoTag,
        caption: String,
        now: Long = System.currentTimeMillis(),
        metadata: PhotoMetadata = PhotoMetadata(capturedAtMillis = now),
    ): Long {
        val originalName = photoStorage.importFromUri(projectId, uri)
        return insertProcessedPhoto(
            projectId, punchItemId, originalName, tag, caption, now, metadata, emptyList(), null, false,
        )
    }

    suspend fun addGeneratedPhoto(
        projectId: Long,
        punchItemId: Long,
        tag: PhotoTag,
        caption: String,
        now: Long = System.currentTimeMillis(),
        metadata: PhotoMetadata = PhotoMetadata(capturedAtMillis = now),
        markup: List<MarkupAnnotation> = emptyList(),
        updateId: Long? = null,
        writer: (File) -> Unit,
    ): Long {
        val originalName = photoStorage.writeGeneratedJpeg(projectId, writer)
        return insertProcessedPhoto(
            projectId, punchItemId, originalName, tag, caption, now, metadata, markup, updateId, false,
        )
    }

    suspend fun addWalkPhotoFromFile(
        projectId: Long,
        source: File,
        metadata: PhotoMetadata,
        now: Long = System.currentTimeMillis(),
        markup: List<MarkupAnnotation> = emptyList(),
        caption: String = "",
    ): Long {
        val originalName = photoStorage.importFromFile(projectId, source)
        return insertProcessedPhoto(
            projectId = projectId,
            punchItemId = null,
            originalFileName = originalName,
            tag = PhotoTag.ISSUE,
            caption = caption,
            now = now,
            metadata = metadata,
            markup = markup,
            updateId = null,
            isWalkPhoto = true,
        )
    }

    suspend fun addWalkPhotoFromUri(
        projectId: Long,
        uri: android.net.Uri,
        metadata: PhotoMetadata,
        now: Long = System.currentTimeMillis(),
    ): Long {
        val originalName = photoStorage.importFromUri(projectId, uri)
        return insertProcessedPhoto(
            projectId, null, originalName, PhotoTag.ISSUE, "", now, metadata, emptyList(), null, true,
        )
    }

    suspend fun addGeneratedWalkPhoto(
        projectId: Long,
        metadata: PhotoMetadata,
        caption: String,
        now: Long = System.currentTimeMillis(),
        writer: (File) -> Unit,
    ): Long {
        val originalName = photoStorage.writeGeneratedJpeg(projectId, writer)
        return insertProcessedPhoto(
            projectId, null, originalName, PhotoTag.ISSUE, caption, now, metadata, emptyList(), null, true,
        )
    }

    suspend fun saveWalkSession(projectId: Long, sessionPhotos: List<SessionPhoto>, now: Long = System.currentTimeMillis()) {
        sessionPhotos.forEach { photo ->
            addWalkPhotoFromFile(projectId, photo.displayFile, photo.metadata, now, photo.markup, photo.caption)
        }
    }

    suspend fun convertWalkPhotosToItem(
        projectId: Long,
        photoIds: List<Long>,
        asDraft: Boolean,
        now: Long = System.currentTimeMillis(),
    ): Long {
        require(photoIds.isNotEmpty()) { "Select at least one walk photo" }
        val title = if (asDraft) defaultDraftTitle(now) else "Punch item from walk photos"
        val id = createItem(
            projectId = projectId,
            title = title,
            location = "",
            trade = "General",
            priority = PunchPriority.MEDIUM,
            status = if (asDraft) PunchStatus.DRAFT else PunchStatus.OPEN,
            assignee = "",
            dueDateEpochDay = null,
            notes = "",
            now = now,
        )
        attachWalkPhotosToItem(photoIds, id, now)
        return id
    }

    suspend fun attachWalkPhotosToItem(photoIds: List<Long>, punchItemId: Long, now: Long = System.currentTimeMillis()) {
        val item = items.getById(punchItemId) ?: error("Punch item not found")
        photoIds.forEach { photoId ->
            val photo = photos.getById(photoId) ?: return@forEach
            val order = photos.maxSortOrder(punchItemId) + 1
            photos.update(
                photo.copy(
                    punchItemId = punchItemId,
                    isWalkPhoto = false,
                    sortOrder = order,
                    updateId = null,
                ),
            )
        }
        touchProject(item.projectId, now)
    }

    suspend fun attachSessionPhoto(
        projectId: Long,
        punchItemId: Long,
        sessionPhoto: SessionPhoto,
        tag: PhotoTag = PhotoTag.ISSUE,
        now: Long = System.currentTimeMillis(),
        updateId: Long? = null,
    ): Long = addPhotoFromFile(
        projectId = projectId,
        punchItemId = punchItemId,
        source = sessionPhoto.originalFile,
        tag = tag,
        caption = sessionPhoto.caption,
        now = now,
        metadata = sessionPhoto.metadata,
        markup = sessionPhoto.markup,
        updateId = updateId,
    )

    suspend fun applyMarkup(photoId: Long, annotations: List<MarkupAnnotation>) {
        val photo = photos.getById(photoId) ?: return
        val originalName = photo.originalFileName.ifBlank { photo.fileName }
        val originalFile = photoStorage.photoFile(photo.projectId, originalName)
        val displayName = if (annotations.isEmpty()) {
            originalName
        } else {
            val flattened = if (photo.fileName != originalName) photo.fileName else photoStorage.newPhotoFileName()
            PhotoMarkup.flattenToJpeg(originalFile, photoStorage.photoFile(photo.projectId, flattened), annotations)
            flattened
        }
        if (annotations.isEmpty() && photo.fileName != originalName) {
            photoStorage.deletePhoto(photo.projectId, photo.fileName)
        }
        photos.update(
            photo.copy(
                fileName = displayName,
                originalFileName = if (annotations.isEmpty()) "" else originalName,
                markupJson = PhotoMarkup.encode(annotations),
            ),
        )
        val itemId = photo.punchItemId
        if (itemId != null) {
            items.getById(itemId)?.let { touchProject(it.projectId) }
        } else {
            touchProject(photo.projectId)
        }
    }

    suspend fun updatePhoto(photo: PhotoEntity) {
        photos.update(photo)
    }

    suspend fun deletePhoto(photoId: Long) {
        val photo = photos.getById(photoId) ?: return
        photos.delete(photo)
        deletePhotoFiles(photo)
    }

    suspend fun addUpdate(
        punchItemId: Long,
        kind: UpdateKind,
        body: String,
        now: Long = System.currentTimeMillis(),
    ): Long {
        val id = updates.insert(
            PunchUpdateEntity(
                punchItemId = punchItemId,
                kind = kind.name,
                body = body.trim(),
                createdAt = now,
            ),
        )
        items.getById(punchItemId)?.let { item ->
            items.update(item.copy(updatedAt = now))
            touchProject(item.projectId, now)
        }
        return id
    }

    suspend fun addManualUpdate(
        punchItemId: Long,
        body: String,
        sessionPhotos: List<SessionPhoto> = emptyList(),
        rewalk: Boolean = false,
        now: Long = System.currentTimeMillis(),
    ): Long {
        require(body.isNotBlank() || sessionPhotos.isNotEmpty()) { "Add a note or a re-walk photo" }
        val item = items.getById(punchItemId) ?: error("Punch item not found")
        val kind = if (rewalk || sessionPhotos.isNotEmpty()) UpdateKind.REWALK else UpdateKind.MANUAL
        val updateId = addUpdate(punchItemId, kind, body.ifBlank { "Re-walk photos attached" }, now)
        sessionPhotos.forEach { photo ->
            attachSessionPhoto(item.projectId, punchItemId, photo, PhotoTag.ISSUE, now, updateId)
        }
        return updateId
    }

    suspend fun getUpdatesWithPhotos(punchItemId: Long): List<PunchUpdateWithPhotos> {
        return updates.getByItem(punchItemId).map { update ->
            PunchUpdateWithPhotos(update, photos.getByUpdate(update.id))
        }
    }

    suspend fun cleanupProjectOrphans(projectId: Long): Int {
        val known = photos.getByProject(projectId).flatMap { photoFileNames(it) }.toSet()
        return photoStorage.cleanupOrphans(projectId, known)
    }

    suspend fun cleanupAllOrphans(): Int {
        val projectIds = projects.getAll().map { it.id }.toSet()
        val known = photos.getAll().groupBy { it.projectId }.mapValues { entry ->
            entry.value.flatMap { photoFileNames(it) }.toSet()
        }
        val map = projectIds.associateWith { known[it].orEmpty() }
        return photoStorage.cleanupAllOrphans(map)
    }

    fun photoFile(projectId: Long, fileName: String) = photoStorage.photoFile(projectId, fileName)

    fun originalPhotoFile(photo: PhotoEntity): File {
        val name = photo.originalFileName.ifBlank { photo.fileName }
        return photoStorage.photoFile(photo.projectId, name)
    }

    private suspend fun insertProcessedPhoto(
        projectId: Long,
        punchItemId: Long?,
        originalFileName: String,
        tag: PhotoTag,
        caption: String,
        now: Long,
        metadata: PhotoMetadata,
        markup: List<MarkupAnnotation>,
        updateId: Long?,
        isWalkPhoto: Boolean,
    ): Long {
        var displayName = originalFileName
        var storedOriginal = ""
        if (markup.isNotEmpty()) {
            displayName = photoStorage.newPhotoFileName()
            PhotoMarkup.flattenToJpeg(
                photoStorage.photoFile(projectId, originalFileName),
                photoStorage.photoFile(projectId, displayName),
                markup,
            )
            storedOriginal = originalFileName
        }
        val order = when {
            updateId != null -> photos.maxUpdateSortOrder(updateId) + 1
            punchItemId != null -> photos.maxSortOrder(punchItemId) + 1
            else -> photos.maxWalkSortOrder(projectId) + 1
        }
        val id = photos.insert(
            PhotoEntity(
                projectId = projectId,
                punchItemId = punchItemId,
                updateId = updateId,
                fileName = displayName,
                originalFileName = storedOriginal,
                tag = tag.name,
                caption = caption.trim(),
                sortOrder = order,
                createdAt = now,
                capturedAtMillis = metadata.capturedAtMillis,
                latitude = metadata.latitude,
                longitude = metadata.longitude,
                compassHeadingDegrees = metadata.compassHeadingDegrees,
                markupJson = PhotoMarkup.encode(markup),
                isWalkPhoto = isWalkPhoto,
            ),
        )
        touchProject(projectId, now)
        return id
    }

    private suspend fun replaceItemTrades(punchItemId: Long, trades: List<String>) {
        itemTrades.deleteByItem(punchItemId)
        trades.forEach { itemTrades.insert(PunchItemTradeEntity(punchItemId, it)) }
    }

    private suspend fun replaceItemSubcontractors(
        punchItemId: Long,
        names: List<String>,
        existing: List<PunchItemSubcontractorEntity>,
    ) {
        val previous = existing.associateBy { it.subcontractorName }
        itemSubs.deleteByItem(punchItemId)
        names.forEach { name ->
            val prior = previous[name]
            itemSubs.insert(
                PunchItemSubcontractorEntity(
                    punchItemId = punchItemId,
                    subcontractorName = name,
                    isCompleted = prior?.isCompleted ?: false,
                    completedAt = prior?.completedAt,
                ),
            )
        }
    }

    private suspend fun applyPartialStatus(punchItemId: Long, now: Long) {
        val item = items.getById(punchItemId) ?: return
        val status = PunchStatus.fromStorage(item.status)
        if (status == PunchStatus.DRAFT || status == PunchStatus.CLOSED) return
        val subs = itemSubs.getByItem(punchItemId)
        if (subs.isEmpty()) return
        val done = subs.count { it.isCompleted }
        val next = when {
            done in 1 until subs.size -> PunchStatus.IN_PROGRESS
            else -> status
        }
        if (next != status) {
            items.update(item.copy(status = next.name, updatedAt = now))
            addUpdate(
                punchItemId = punchItemId,
                kind = UpdateKind.STATUS_CHANGE,
                body = "Status changed: ${status.label} → ${next.label}",
                now = now,
            )
        }
    }

    private fun deletePhotoFiles(photo: PhotoEntity) {
        photoStorage.deletePhoto(photo.projectId, photo.fileName)
        if (photo.originalFileName.isNotBlank() && photo.originalFileName != photo.fileName) {
            photoStorage.deletePhoto(photo.projectId, photo.originalFileName)
        }
    }

    private fun photoFileNames(photo: PhotoEntity): List<String> =
        listOfNotNull(photo.fileName, photo.originalFileName.takeIf { it.isNotBlank() })

    private suspend fun touchProject(projectId: Long, now: Long = System.currentTimeMillis()) {
        val project = projects.getById(projectId) ?: return
        projects.update(project.copy(updatedAt = now))
    }

    companion object {
        private val draftStamp: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

        fun defaultDraftTitle(now: Long = System.currentTimeMillis()): String =
            "Draft · ${draftStamp.format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()))}"

        fun normalizeNames(values: List<String>, fallback: String? = null): List<String> {
            val cleaned = values.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            return if (cleaned.isEmpty() && fallback != null) listOf(fallback) else cleaned
        }

        fun partialCompletionLabel(subs: List<PunchItemSubcontractorEntity>): String {
            if (subs.isEmpty()) return "No subcontractors assigned"
            val done = subs.count { it.isCompleted }
            val remaining = subs.filterNot { it.isCompleted }.joinToString(", ") { it.subcontractorName }
            return if (done == subs.size) {
                "${subs.size}/${subs.size} subs done"
            } else {
                "$done/${subs.size} subs done — $remaining still open"
            }
        }

        fun countsFor(itemList: List<PunchItemEntity>): StatusCounts {
            var draft = 0
            var open = 0
            var inProgress = 0
            var closed = 0
            itemList.forEach { item ->
                when (PunchStatus.fromStorage(item.status)) {
                    PunchStatus.DRAFT -> draft++
                    PunchStatus.OPEN -> open++
                    PunchStatus.IN_PROGRESS -> inProgress++
                    PunchStatus.CLOSED -> closed++
                }
            }
            return StatusCounts(draft, open, inProgress, closed)
        }
    }
}

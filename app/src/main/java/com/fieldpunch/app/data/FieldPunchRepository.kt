package com.fieldpunch.app.data

import android.content.Context
import androidx.room.withTransaction
import com.fieldpunch.app.markup.MarkupAnnotation
import com.fieldpunch.app.markup.encodeMarkup
import com.fieldpunch.app.markup.renderAnnotatedBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

const val ORPHAN_PHOTO_MAX_AGE_MS = 24L * 60L * 60L * 1000L

class FieldPunchRepository(
    private val context: Context,
    private val db: FieldPunchDatabase,
    private val settingsStore: SettingsDataStore,
    val photoStorage: PhotoFileStorage,
) {
    val projectsFlow: Flow<List<ProjectEntity>> = db.projectDao().observeAll()
    val itemsFlow: Flow<List<PunchItemEntity>> = db.punchItemDao().observeAll()
    val photosFlow: Flow<List<PhotoEntity>> = db.photoDao().observeAll()
    val updatesFlow: Flow<List<PunchUpdateEntity>> = db.punchUpdateDao().observeAll()
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun purgeExpiredDeleted(now: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        val cutoff = now - RECENTLY_DELETED_RETENTION_MS
        val pathsToDelete = db.withTransaction {
            val expired = db.punchItemDao().getExpiredDeleted(cutoff)
            val paths = mutableListOf<String>()
            for (item in expired) {
                val photos = db.photoDao().getByItem(item.id)
                photos.forEach { photo ->
                    paths.add(photo.displayPath)
                    paths.add(photo.originalPath)
                }
                db.punchUpdateDao().deleteByItem(item.id)
                db.photoDao().deleteByItem(item.id)
                db.punchItemDao().deleteById(item.id)
            }
            paths
        }
        pathsToDelete.forEach { photoStorage.deleteFileQuietly(it) }
    }

    /**
     * Removes unreferenced files in fieldpunch_photos/ whose lastModified timestamp is older than
     * [maxAgeMs] (default 24h) and whose path is not referenced by any DB photo, project cover,
     * company logo, or active/recovered capture session photo.
     */
    suspend fun cleanupOrphanPhotos(
        protectedPaths: Set<String> = emptySet(),
        now: Long = System.currentTimeMillis(),
        maxAgeMs: Long = ORPHAN_PHOTO_MAX_AGE_MS,
    ): Int = withContext(Dispatchers.IO) {
        val referenced = HashSet<String>()
        fun addPath(path: String?) {
            if (!path.isNullOrBlank()) {
                referenced.add(File(path).absolutePath)
            }
        }
        db.photoDao().getAll().forEach { photo ->
            addPath(photo.displayPath)
            addPath(photo.originalPath)
        }
        db.projectDao().getAll().forEach { project ->
            addPath(project.coverPath)
        }
        addPath(settingsStore.getCurrent().logoPath)
        protectedPaths.forEach { addPath(it) }

        var deletedCount = 0
        for (file in photoStorage.listPhotoFiles()) {
            val ageMs = now - file.lastModified()
            if (ageMs > maxAgeMs && file.absolutePath !in referenced) {
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    deletedCount++
                }
            }
        }
        deletedCount
    }

    suspend fun updateSettings(
        companyName: String? = null,
        inspectorName: String? = null,
        logoPath: String? = null,
        theme: ThemeMode? = null,
    ) {
        settingsStore.update(companyName, inspectorName, logoPath, theme)
    }

    private suspend fun authorName(): String = settingsStore.getCurrent().inspectorName.trim()

    suspend fun createProject(
        name: String,
        siteAddress: String = "",
        clientName: String = "",
        projectCode: String = "",
        notes: String = "",
        coverPath: String = "",
        trades: List<String> = SEEDED_CONSTRUCTION_TRADES,
        subcontractors: List<String> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        val entity = ProjectEntity(
            name = name.trim(),
            siteAddress = siteAddress.trim(),
            clientName = clientName.trim(),
            projectCode = projectCode.trim(),
            notes = notes.trim(),
            coverPath = coverPath,
            nextItemNumber = 1,
            trades = normalizeTagNames(trades, fallback = "General"),
            subcontractors = normalizeTagNames(subcontractors),
            createdAt = now,
            updatedAt = now,
        )
        db.projectDao().insert(entity)
    }

    suspend fun updateProject(project: ProjectEntity, now: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            db.projectDao().update(
                project.copy(
                    name = project.name.trim(),
                    siteAddress = project.siteAddress.trim(),
                    clientName = project.clientName.trim(),
                    projectCode = project.projectCode.trim(),
                    notes = project.notes.trim(),
                    trades = normalizeTagNames(project.trades, fallback = "General"),
                    subcontractors = normalizeTagNames(project.subcontractors),
                    updatedAt = now,
                )
            )
        }

    suspend fun deleteProject(projectId: Long) = withContext(Dispatchers.IO) {
        val pathsToDelete = db.withTransaction {
            val project = db.projectDao().getById(projectId)
            val projectPhotos = db.photoDao().getByProject(projectId)
            val paths = mutableListOf<String>()
            projectPhotos.forEach { photo ->
                paths.add(photo.displayPath)
                paths.add(photo.originalPath)
            }
            project?.coverPath?.let { if (it.isNotBlank()) paths.add(it) }
            db.punchUpdateDao().deleteByProject(projectId)
            db.photoDao().deleteByProject(projectId)
            db.punchItemDao().deleteByProject(projectId)
            db.projectDao().deleteById(projectId)
            paths
        }
        pathsToDelete.forEach { photoStorage.deleteFileQuietly(it) }
    }

    suspend fun addProjectTrade(projectId: Long, rawName: String): String = withContext(Dispatchers.IO) {
        val cleaned = sanitizeTagName(rawName)
        if (cleaned.isEmpty()) return@withContext ""
        db.withTransaction {
            val project = db.projectDao().getById(projectId) ?: return@withTransaction cleaned
            val next = normalizeTagNames(project.trades + cleaned, fallback = "General")
            db.projectDao().update(project.copy(trades = next, updatedAt = System.currentTimeMillis()))
            cleaned
        }
    }

    suspend fun addProjectSubcontractor(projectId: Long, rawName: String): String = withContext(Dispatchers.IO) {
        val cleaned = sanitizeTagName(rawName)
        if (cleaned.isEmpty()) return@withContext ""
        db.withTransaction {
            val project = db.projectDao().getById(projectId) ?: return@withTransaction cleaned
            val next = normalizeTagNames(project.subcontractors + cleaned)
            db.projectDao().update(project.copy(subcontractors = next, updatedAt = System.currentTimeMillis()))
            cleaned
        }
    }

    suspend fun createItem(
        projectId: Long,
        title: String,
        location: String = "",
        trades: List<String> = listOf("General"),
        subcontractors: List<String> = emptyList(),
        priority: PunchPriority = PunchPriority.MEDIUM,
        status: PunchStatus = PunchStatus.OPEN,
        dueDateIso: String? = null,
        notes: String = "",
        sessionPhotos: List<SessionPhoto> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        db.withTransaction {
            val project = db.projectDao().getById(projectId) ?: error("Project not found")
            val resolvedTrades = normalizeTagNames(trades, fallback = "General")
            val resolvedSubs = normalizeTagNames(subcontractors)
            val itemNumber = project.nextItemNumber
            val item = PunchItemEntity(
                projectId = projectId,
                itemNumber = itemNumber,
                title = title.trim(),
                location = location.trim(),
                trade = resolvedTrades.joinToString(", "),
                trades = resolvedTrades,
                priority = priority,
                status = status,
                assignee = resolvedSubs.joinToString(", "),
                subcontractors = resolvedSubs.map { PunchItemSubcontractor(it, false, null) },
                dueDateIso = dueDateIso?.ifBlank { null },
                notes = notes.trim(),
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            )
            val itemId = db.punchItemDao().insert(item)
            db.projectDao().update(
                project.copy(
                    nextItemNumber = itemNumber + 1,
                    trades = normalizeTagNames(project.trades + resolvedTrades, fallback = "General"),
                    subcontractors = normalizeTagNames(project.subcontractors + resolvedSubs),
                    updatedAt = now,
                )
            )
            sessionPhotos.forEachIndexed { idx, sp ->
                db.photoDao().insert(
                    PhotoEntity(
                        projectId = projectId,
                        punchItemId = itemId,
                        updateId = null,
                        displayPath = sp.displayPath,
                        originalPath = sp.originalPath,
                        tag = sp.tag,
                        caption = sp.caption,
                        sortOrder = idx,
                        createdAt = now,
                        capturedAtMillis = sp.metadata.capturedAtMillis ?: NO_CAPTURE_TIME,
                        latitude = sp.metadata.latitude,
                        longitude = sp.metadata.longitude,
                        compassHeadingDegrees = sp.metadata.compassHeadingDegrees,
                        markupJson = sp.markupJson,
                    )
                )
            }
            itemId
        }
    }

    private suspend fun updateItemLocked(
        itemId: Long,
        title: String,
        location: String,
        trades: List<String>,
        subcontractors: List<String>,
        priority: PunchPriority,
        status: PunchStatus,
        dueDateIso: String?,
        notes: String,
        author: String,
        now: Long,
    ) {
        val existing = db.punchItemDao().getById(itemId) ?: return
        val resolvedTrades = normalizeTagNames(trades, fallback = "General")
        val resolvedSubs = normalizeTagNames(subcontractors)
        val existingSubMap = existing.subcontractors.associateBy { it.subcontractorName }
        val nextSubs = resolvedSubs.map { name ->
            existingSubMap[name] ?: PunchItemSubcontractor(name, false, null)
        }

        val before = PunchEditSnapshot(
            title = existing.title,
            location = existing.location,
            trades = existing.trades,
            subcontractors = existing.subcontractors.map { it.subcontractorName },
            priority = existing.priority,
            status = existing.status,
            dueDateIso = existing.dueDateIso,
            notes = existing.notes,
        )
        var nextStatus = status
        val after = PunchEditSnapshot(
            title = title.trim(),
            location = location.trim(),
            trades = resolvedTrades,
            subcontractors = resolvedSubs,
            priority = priority,
            status = nextStatus,
            dueDateIso = dueDateIso?.ifBlank { null },
            notes = notes.trim(),
        )
        val diffs = diffPunchEdit(before, after)
        for (body in diffs) {
            db.punchUpdateDao().insert(
                PunchUpdateEntity(
                    punchItemId = itemId,
                    kind = if (body.startsWith("Status changed")) UpdateKind.STATUS_CHANGE else UpdateKind.EDIT,
                    body = body,
                    createdAt = now,
                    authorName = author,
                )
            )
        }
        // Auto-transition to IN_PROGRESS if partially completed
        if (nextStatus != PunchStatus.DRAFT && nextStatus != PunchStatus.CLOSED && nextSubs.isNotEmpty()) {
            val done = nextSubs.count { it.isCompleted }
            if (done in 1 until nextSubs.size && nextStatus != PunchStatus.IN_PROGRESS) {
                db.punchUpdateDao().insert(
                    PunchUpdateEntity(
                        punchItemId = itemId,
                        kind = UpdateKind.STATUS_CHANGE,
                        body = "Status changed: ${nextStatus.label} → ${PunchStatus.IN_PROGRESS.label}",
                        createdAt = now,
                        authorName = author,
                    )
                )
                nextStatus = PunchStatus.IN_PROGRESS
            }
        }

        db.punchItemDao().update(
            existing.copy(
                title = title.trim(),
                location = location.trim(),
                trade = resolvedTrades.joinToString(", "),
                trades = resolvedTrades,
                priority = priority,
                status = nextStatus,
                assignee = resolvedSubs.joinToString(", "),
                subcontractors = nextSubs,
                dueDateIso = dueDateIso?.ifBlank { null },
                notes = notes.trim(),
                updatedAt = now,
            )
        )
        val project = db.projectDao().getById(existing.projectId)
        if (project != null) {
            db.projectDao().update(
                project.copy(
                    trades = normalizeTagNames(project.trades + resolvedTrades, fallback = "General"),
                    subcontractors = normalizeTagNames(project.subcontractors + resolvedSubs),
                    updatedAt = now,
                )
            )
        }
    }

    suspend fun updateItem(
        itemId: Long,
        title: String,
        location: String,
        trades: List<String>,
        subcontractors: List<String>,
        priority: PunchPriority,
        status: PunchStatus,
        dueDateIso: String?,
        notes: String,
        now: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        val author = authorName()
        db.withTransaction {
            updateItemLocked(
                itemId = itemId,
                title = title,
                location = location,
                trades = trades,
                subcontractors = subcontractors,
                priority = priority,
                status = status,
                dueDateIso = dueDateIso,
                notes = notes,
                author = author,
                now = now,
            )
        }
    }

    suspend fun bulkUpdateItems(
        itemIds: List<Long>,
        location: String? = null,
        priority: PunchPriority? = null,
        status: PunchStatus? = null,
        trades: List<String>? = null,
        subcontractors: List<String>? = null,
        dueDateIso: String? = null,
        updateDueDate: Boolean = false,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val author = authorName()
        db.withTransaction {
            for (id in itemIds.distinct()) {
                val existing = db.punchItemDao().getById(id) ?: continue
                if (existing.deletedAt != null) continue
                updateItemLocked(
                    itemId = id,
                    title = existing.title.ifBlank { "Untitled draft" },
                    location = location ?: existing.location,
                    trades = trades ?: existing.trades,
                    subcontractors = subcontractors ?: existing.subcontractors.map { it.subcontractorName },
                    priority = priority ?: existing.priority,
                    status = status ?: existing.status,
                    dueDateIso = if (updateDueDate) dueDateIso else existing.dueDateIso,
                    notes = existing.notes,
                    author = author,
                    now = now,
                )
            }
        }
    }

    suspend fun cycleItemStatus(itemId: Long, now: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            val author = authorName()
            db.withTransaction {
                val existing = db.punchItemDao().getById(itemId) ?: return@withTransaction
                if (existing.deletedAt != null) return@withTransaction
                val next = existing.status.next()
                db.punchUpdateDao().insert(
                    PunchUpdateEntity(
                        punchItemId = itemId,
                        kind = UpdateKind.STATUS_CHANGE,
                        body = "Status changed: ${existing.status.label} → ${next.label}",
                        createdAt = now,
                        authorName = author,
                    )
                )
                db.punchItemDao().update(existing.copy(status = next, updatedAt = now))
            }
        }

    suspend fun setSubcontractorCompleted(
        itemId: Long,
        subcontractorName: String,
        completed: Boolean,
        now: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        val author = authorName()
        db.withTransaction {
            val existing = db.punchItemDao().getById(itemId) ?: return@withTransaction
            val nextSubs = existing.subcontractors.map { sub ->
                if (sub.subcontractorName == subcontractorName) {
                    sub.copy(isCompleted = completed, completedAt = if (completed) now else null)
                } else {
                    sub
                }
            }
            db.punchUpdateDao().insert(
                PunchUpdateEntity(
                    punchItemId = itemId,
                    kind = if (completed) UpdateKind.SUB_CHECKOFF else UpdateKind.SUB_REOPEN,
                    body = if (completed) "$subcontractorName marked completed" else "$subcontractorName reopened",
                    createdAt = now,
                    authorName = author,
                )
            )
            var nextStatus = existing.status
            val doneCount = nextSubs.count { it.isCompleted }
            if (nextStatus != PunchStatus.DRAFT && nextStatus != PunchStatus.CLOSED && nextSubs.isNotEmpty()) {
                if (doneCount in 1 until nextSubs.size && nextStatus != PunchStatus.IN_PROGRESS) {
                    db.punchUpdateDao().insert(
                        PunchUpdateEntity(
                            punchItemId = itemId,
                            kind = UpdateKind.STATUS_CHANGE,
                            body = "Status changed: ${nextStatus.label} → ${PunchStatus.IN_PROGRESS.label}",
                            createdAt = now,
                            authorName = author,
                        )
                    )
                    nextStatus = PunchStatus.IN_PROGRESS
                }
            }
            db.punchItemDao().update(
                existing.copy(
                    subcontractors = nextSubs,
                    status = nextStatus,
                    updatedAt = now,
                )
            )
        }
    }

    suspend fun softDeleteItems(itemIds: List<Long>, now: Long = System.currentTimeMillis()): List<PunchItemEntity> =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val deleted = mutableListOf<PunchItemEntity>()
                for (id in itemIds.distinct()) {
                    val existing = db.punchItemDao().getById(id) ?: continue
                    if (existing.deletedAt == null) {
                        val updated = existing.copy(deletedAt = now, updatedAt = now)
                        db.punchItemDao().update(updated)
                        deleted.add(updated)
                    }
                }
                deleted
            }
        }

    suspend fun restoreItems(itemIds: List<Long>, now: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                for (id in itemIds.distinct()) {
                    val existing = db.punchItemDao().getById(id) ?: continue
                    db.punchItemDao().update(existing.copy(deletedAt = null, updatedAt = now))
                }
            }
        }

    suspend fun permanentlyDeleteItem(itemId: Long) = withContext(Dispatchers.IO) {
        val pathsToDelete = db.withTransaction {
            val photos = db.photoDao().getByItem(itemId)
            val paths = mutableListOf<String>()
            photos.forEach { photo ->
                paths.add(photo.displayPath)
                paths.add(photo.originalPath)
            }
            db.punchUpdateDao().deleteByItem(itemId)
            db.photoDao().deleteByItem(itemId)
            db.punchItemDao().deleteById(itemId)
            paths
        }
        pathsToDelete.forEach { photoStorage.deleteFileQuietly(it) }
    }

    suspend fun emptyRecentlyDeleted(projectId: Long) = withContext(Dispatchers.IO) {
        val pathsToDelete = db.withTransaction {
            val deleted = db.punchItemDao().getDeletedByProject(projectId)
            val paths = mutableListOf<String>()
            for (item in deleted) {
                val photos = db.photoDao().getByItem(item.id)
                photos.forEach { photo ->
                    paths.add(photo.displayPath)
                    paths.add(photo.originalPath)
                }
                db.punchUpdateDao().deleteByItem(item.id)
                db.photoDao().deleteByItem(item.id)
                db.punchItemDao().deleteById(item.id)
            }
            paths
        }
        pathsToDelete.forEach { photoStorage.deleteFileQuietly(it) }
    }

    suspend fun addPhoto(
        projectId: Long,
        punchItemId: Long?,
        updateId: Long? = null,
        originalPath: String,
        tag: PhotoTag = PhotoTag.ISSUE,
        caption: String = "",
        metadata: PhotoMetadata = PhotoMetadata(),
        markup: List<MarkupAnnotation> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        val displayPath = if (markup.isNotEmpty()) {
            val origBmp = photoStorage.loadBitmap(originalPath)
            if (origBmp != null) {
                val annotated = renderAnnotatedBitmap(origBmp, markup, context)
                val saved = photoStorage.saveBitmap(annotated, prefix = "markup")
                if (annotated !== origBmp) annotated.recycle()
                origBmp.recycle()
                saved
            } else {
                originalPath
            }
        } else {
            originalPath
        }
        db.withTransaction {
            val sortOrder = if (punchItemId != null && updateId == null) {
                db.photoDao().countPrimaryForItem(punchItemId)
            } else 0
            db.photoDao().insert(
                PhotoEntity(
                    projectId = projectId,
                    punchItemId = punchItemId,
                    updateId = updateId,
                    displayPath = displayPath,
                    originalPath = originalPath,
                    tag = tag,
                    caption = caption,
                    sortOrder = sortOrder,
                    createdAt = now,
                    capturedAtMillis = metadata.capturedAtMillis ?: NO_CAPTURE_TIME,
                    latitude = metadata.latitude,
                    longitude = metadata.longitude,
                    compassHeadingDegrees = metadata.compassHeadingDegrees,
                    markupJson = encodeMarkup(markup),
                )
            )
        }
    }

    suspend fun attachSessionPhotosToItem(
        projectId: Long,
        itemId: Long,
        sessionPhotos: List<SessionPhoto>,
        now: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        db.withTransaction {
            var order = db.photoDao().countPrimaryForItem(itemId)
            for (sp in sessionPhotos) {
                db.photoDao().insert(
                    PhotoEntity(
                        projectId = projectId,
                        punchItemId = itemId,
                        updateId = null,
                        displayPath = sp.displayPath,
                        originalPath = sp.originalPath,
                        tag = sp.tag,
                        caption = sp.caption,
                        sortOrder = order++,
                        createdAt = now,
                        capturedAtMillis = sp.metadata.capturedAtMillis ?: NO_CAPTURE_TIME,
                        latitude = sp.metadata.latitude,
                        longitude = sp.metadata.longitude,
                        compassHeadingDegrees = sp.metadata.compassHeadingDegrees,
                        markupJson = sp.markupJson,
                    )
                )
            }
            val item = db.punchItemDao().getById(itemId)
            if (item != null) {
                db.punchItemDao().update(item.copy(updatedAt = now))
            }
        }
    }

    suspend fun applyPhotoMarkup(photoId: Long, annotations: List<MarkupAnnotation>): Boolean =
        withContext(Dispatchers.IO) {
            val photo = db.photoDao().getById(photoId) ?: return@withContext false
            val json = encodeMarkup(annotations)
            val oldDisplayPath = if (photo.displayPath != photo.originalPath) photo.displayPath else null
            val newDisplayPath = if (annotations.isEmpty()) {
                photo.originalPath
            } else {
                val origBmp = photoStorage.loadBitmap(photo.originalPath) ?: return@withContext false
                val saved = runCatching {
                    val annotated = renderAnnotatedBitmap(origBmp, annotations, context)
                    try {
                        photoStorage.saveBitmap(annotated, prefix = "markup")
                    } finally {
                        if (annotated !== origBmp) annotated.recycle()
                    }
                }.also {
                    origBmp.recycle()
                }.getOrNull() ?: return@withContext false
                saved
            }
            db.photoDao().update(photo.copy(displayPath = newDisplayPath, markupJson = json))
            if (oldDisplayPath != null && oldDisplayPath != newDisplayPath) {
                photoStorage.deleteFileQuietly(oldDisplayPath)
            }
            true
        }

    suspend fun updatePhotoMeta(photoId: Long, tag: PhotoTag, caption: String) =
        withContext(Dispatchers.IO) {
            db.withTransaction {
                val photo = db.photoDao().getById(photoId) ?: return@withTransaction
                db.photoDao().update(photo.copy(tag = tag, caption = caption.trim()))
            }
        }

    suspend fun deletePhoto(photoId: Long) = withContext(Dispatchers.IO) {
        val photo = db.withTransaction {
            val existing = db.photoDao().getById(photoId) ?: return@withTransaction null
            db.photoDao().deleteById(photoId)
            existing
        } ?: return@withContext
        photoStorage.deleteFileQuietly(photo.displayPath)
        if (photo.originalPath != photo.displayPath) {
            photoStorage.deleteFileQuietly(photo.originalPath)
        }
    }

    suspend fun addManualUpdate(
        itemId: Long,
        body: String,
        sessionPhotos: List<SessionPhoto> = emptyList(),
        isRewalk: Boolean = false,
        now: Long = System.currentTimeMillis(),
    ): Long = withContext(Dispatchers.IO) {
        val author = authorName()
        db.withTransaction {
            val item = db.punchItemDao().getById(itemId) ?: error("Item not found")
            val updateId = db.punchUpdateDao().insert(
                PunchUpdateEntity(
                    punchItemId = itemId,
                    kind = if (isRewalk) UpdateKind.REWALK else UpdateKind.MANUAL,
                    body = body.trim(),
                    createdAt = now,
                    authorName = author,
                )
            )
            sessionPhotos.forEachIndexed { idx, sp ->
                db.photoDao().insert(
                    PhotoEntity(
                        projectId = item.projectId,
                        punchItemId = itemId,
                        updateId = updateId,
                        displayPath = sp.displayPath,
                        originalPath = sp.originalPath,
                        tag = sp.tag,
                        caption = sp.caption,
                        sortOrder = idx,
                        createdAt = now,
                        capturedAtMillis = sp.metadata.capturedAtMillis ?: NO_CAPTURE_TIME,
                        latitude = sp.metadata.latitude,
                        longitude = sp.metadata.longitude,
                        compassHeadingDegrees = sp.metadata.compassHeadingDegrees,
                        markupJson = sp.markupJson,
                    )
                )
            }
            db.punchItemDao().update(item.copy(updatedAt = now))
            updateId
        }
    }

    suspend fun getAllProjects(): List<ProjectEntity> = withContext(Dispatchers.IO) {
        db.projectDao().getAll()
    }

    suspend fun getItemsByProject(projectId: Long): List<PunchItemEntity> = withContext(Dispatchers.IO) {
        db.punchItemDao().getByProject(projectId)
    }

    suspend fun getPhotosByItem(itemId: Long): List<PhotoEntity> = withContext(Dispatchers.IO) {
        db.photoDao().getByItem(itemId)
    }

    suspend fun replacePhotoWithAsset(
        photoId: Long,
        newOriginalPath: String,
        markup: List<MarkupAnnotation>,
    ) = withContext(Dispatchers.IO) {
        val existing = db.photoDao().getById(photoId) ?: return@withContext
        val newDisplayPath = if (markup.isNotEmpty()) {
            val origBmp = photoStorage.loadBitmap(newOriginalPath)
            if (origBmp != null) {
                val annotated = renderAnnotatedBitmap(origBmp, markup, context)
                val saved = photoStorage.saveBitmap(annotated, prefix = "markup")
                if (annotated !== origBmp) annotated.recycle()
                origBmp.recycle()
                saved
            } else {
                newOriginalPath
            }
        } else {
            newOriginalPath
        }
        db.photoDao().update(
            existing.copy(
                originalPath = newOriginalPath,
                displayPath = newDisplayPath,
                markupJson = encodeMarkup(markup),
            )
        )
        photoStorage.deleteFileQuietly(existing.displayPath)
        if (existing.originalPath != existing.displayPath) {
            photoStorage.deleteFileQuietly(existing.originalPath)
        }
    }
}

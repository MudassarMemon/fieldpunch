package com.fieldpunch.app.data.capture

import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.model.PhotoMetadata
import com.fieldpunch.app.data.model.PhotoTag
import java.io.File
import java.util.UUID

data class SessionPhoto(
    val id: String = UUID.randomUUID().toString(),
    val originalFile: File,
    var displayFile: File,
    val metadata: PhotoMetadata,
    var markup: List<MarkupAnnotation> = emptyList(),
    var caption: String = "",
    var tag: PhotoTag = PhotoTag.ISSUE,
)

class CaptureSessionStore {
    var projectId: Long = 0L
    var walkMode: Boolean = false
    var attachToItemId: Long? = null
    var rewalkUpdateForItemId: Long? = null
    val photos: MutableList<SessionPhoto> = mutableListOf()

    fun reset(
        projectId: Long,
        walkMode: Boolean = false,
        attachToItemId: Long? = null,
        rewalkUpdateForItemId: Long? = null,
    ) {
        this.projectId = projectId
        this.walkMode = walkMode
        this.attachToItemId = attachToItemId
        this.rewalkUpdateForItemId = rewalkUpdateForItemId
        photos.clear()
        dirtyDetails = false
    }

    fun beginNewPunchSession(projectId: Long) {
        reset(projectId = projectId)
    }

    var dirtyDetails: Boolean = false

    fun hasUnsavedCreation(): Boolean = photos.isNotEmpty() || dirtyDetails

    fun add(photo: SessionPhoto) {
        photos += photo
    }
}

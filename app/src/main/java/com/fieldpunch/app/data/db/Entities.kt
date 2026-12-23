package com.fieldpunch.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val siteAddress: String = "",
    val clientName: String = "",
    val projectCode: String = "",
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "punch_items",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId"), Index(value = ["projectId", "itemNumber"], unique = true)],
)
data class PunchItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val itemNumber: Int,
    val title: String,
    val location: String = "",
    val trade: String = "General",
    val priority: String = "MEDIUM",
    val status: String = "OPEN",
    val assignee: String = "",
    val dueDateEpochDay: Long? = null,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "photos",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PunchItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["punchItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId"), Index("punchItemId")],
)
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val punchItemId: Long,
    val fileName: String,
    val tag: String = "ISSUE",
    val caption: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long,
)

data class StatusCounts(
    val open: Int = 0,
    val inProgress: Int = 0,
    val closed: Int = 0,
) {
    val total: Int get() = open + inProgress + closed
    val completionFraction: Float
        get() = if (total == 0) 0f else closed.toFloat() / total.toFloat()
}

data class ProjectWithCounts(
    val project: ProjectEntity,
    val counts: StatusCounts,
)

data class PunchItemWithPhotos(
    val item: PunchItemEntity,
    val photos: List<PhotoEntity>,
)

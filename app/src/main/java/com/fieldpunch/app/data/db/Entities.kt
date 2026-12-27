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
    val coverFileName: String = "",
    val nextItemNumber: Int = 1,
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
    val deletedAt: Long? = null,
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
    indices = [Index("projectId"), Index("punchItemId"), Index("updateId")],
)
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val punchItemId: Long? = null,
    val updateId: Long? = null,
    val fileName: String,
    val originalFileName: String = "",
    val tag: String = "ISSUE",
    val caption: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long,
    val capturedAtMillis: Long = createdAt,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val compassHeadingDegrees: Float? = null,
    val markupJson: String = "",
    val isWalkPhoto: Boolean = false,
)

@Entity(
    tableName = "project_trades",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId"), Index(value = ["projectId", "name"], unique = true)],
)
data class ProjectTradeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
)

@Entity(
    tableName = "project_subcontractors",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId"), Index(value = ["projectId", "name"], unique = true)],
)
data class ProjectSubcontractorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
)

@Entity(
    tableName = "punch_item_trades",
    primaryKeys = ["punchItemId", "tradeName"],
    foreignKeys = [
        ForeignKey(
            entity = PunchItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["punchItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("punchItemId")],
)
data class PunchItemTradeEntity(
    val punchItemId: Long,
    val tradeName: String,
)

@Entity(
    tableName = "punch_item_subcontractors",
    primaryKeys = ["punchItemId", "subcontractorName"],
    foreignKeys = [
        ForeignKey(
            entity = PunchItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["punchItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("punchItemId")],
)
data class PunchItemSubcontractorEntity(
    val punchItemId: Long,
    val subcontractorName: String,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
)

@Entity(
    tableName = "punch_updates",
    foreignKeys = [
        ForeignKey(
            entity = PunchItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["punchItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("punchItemId")],
)
data class PunchUpdateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val punchItemId: Long,
    val kind: String,
    val body: String,
    val createdAt: Long,
    val authorName: String = "",
)

data class StatusCounts(
    val draft: Int = 0,
    val open: Int = 0,
    val inProgress: Int = 0,
    val closed: Int = 0,
) {
    val total: Int get() = draft + open + inProgress + closed
    val completionFraction: Float
        get() = if (total == 0) 0f else closed.toFloat() / total.toFloat()
}

data class ProjectWithCounts(
    val project: ProjectEntity,
    val counts: StatusCounts,
)

data class PunchUpdateWithPhotos(
    val update: PunchUpdateEntity,
    val photos: List<PhotoEntity>,
)

data class PunchItemWithPhotos(
    val item: PunchItemEntity,
    val photos: List<PhotoEntity>,
    val trades: List<String> = emptyList(),
    val subcontractors: List<PunchItemSubcontractorEntity> = emptyList(),
    val updates: List<PunchUpdateWithPhotos> = emptyList(),
)

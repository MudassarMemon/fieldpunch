// Room entities and domain models for projects, punch items, photos, and history.
package com.fieldpunch.app.data

import androidx.compose.ui.graphics.Color
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.fieldpunch.app.ui.theme.PriorityHighColor
import com.fieldpunch.app.ui.theme.PriorityLowColor
import com.fieldpunch.app.ui.theme.PriorityMediumColor
import com.fieldpunch.app.ui.theme.PriorityUrgentColor
import com.fieldpunch.app.ui.theme.ProjectAvatarPalette
import com.fieldpunch.app.ui.theme.StatusClosedColor
import com.fieldpunch.app.ui.theme.StatusDraftColor
import com.fieldpunch.app.ui.theme.StatusInProgressColor
import com.fieldpunch.app.ui.theme.StatusOpenColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

enum class PunchStatus(val label: String) {
    DRAFT("Draft"),
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    CLOSED("Closed");

    fun next(): PunchStatus = when (this) {
        DRAFT -> OPEN
        OPEN -> IN_PROGRESS
        IN_PROGRESS -> CLOSED
        CLOSED -> OPEN
    }

    fun color(): Color = when (this) {
        DRAFT -> StatusDraftColor
        OPEN -> StatusOpenColor
        IN_PROGRESS -> StatusInProgressColor
        CLOSED -> StatusClosedColor
    }

    companion object {
        fun parse(value: String): PunchStatus {
            if (value == "PARTIALLY_COMPLETED") return IN_PROGRESS
            return entries.firstOrNull { it.name == value } ?: OPEN
        }
    }
}

enum class PunchPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    fun color(): Color = when (this) {
        LOW -> PriorityLowColor
        MEDIUM -> PriorityMediumColor
        HIGH -> PriorityHighColor
        URGENT -> PriorityUrgentColor
    }

    companion object {
        fun parse(value: String): PunchPriority =
            entries.firstOrNull { it.name == value } ?: MEDIUM
    }
}

enum class PhotoTag(val label: String) {
    ISSUE("Issue"),
    BEFORE("Before"),
    AFTER("After");

    companion object {
        fun parse(value: String): PhotoTag =
            entries.firstOrNull { it.name == value } ?: ISSUE
    }
}

enum class UpdateKind(val label: String) {
    MANUAL("Note"),
    STATUS_CHANGE("Status"),
    SUB_CHECKOFF("Subcontractor completed"),
    SUB_REOPEN("Subcontractor reopened"),
    REWALK("Re-walk"),
    EDIT("Edit");

    companion object {
        fun parse(value: String): UpdateKind =
            entries.firstOrNull { it.name == value } ?: MANUAL
    }
}

enum class PunchGroupBy(val label: String) {
    NONE("None"),
    TRADE("Trade"),
    SUBCONTRACTOR("Subcontractor"),
    LOCATION("Location / Room"),
    PRIORITY("Priority"),
    STATUS("Status"),
}

enum class ThemeMode {
    DARK,
    LIGHT,
}

val SEEDED_CONSTRUCTION_TRADES = listOf(
    "General",
    "Electrical",
    "Plumbing",
    "HVAC",
    "Drywall & Paint",
    "Flooring",
    "Carpentry",
    "Doors & Hardware",
    "Exterior & Roofing",
    "Concrete & Masonry",
    "Fire & Life Safety",
    "Landscaping",
)

const val RECENTLY_DELETED_RETENTION_MS = 30L * 24L * 60L * 60L * 1000L

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val siteAddress: String = "",
    val clientName: String = "",
    val projectCode: String = "",
    val notes: String = "",
    val coverPath: String = "",
    val nextItemNumber: Int = 1,
    val trades: List<String> = SEEDED_CONSTRUCTION_TRADES,
    val subcontractors: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class PunchItemSubcontractor(
    val subcontractorName: String,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
)

@Entity(tableName = "punch_items")
data class PunchItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val itemNumber: Int,
    val title: String,
    val location: String = "",
    val trade: String = "General",
    val trades: List<String> = listOf("General"),
    val priority: PunchPriority = PunchPriority.MEDIUM,
    val status: PunchStatus = PunchStatus.OPEN,
    val assignee: String = "",
    val subcontractors: List<PunchItemSubcontractor> = emptyList(),
    val dueDateIso: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
)

const val NO_CAPTURE_TIME = 0L

data class PhotoMetadata(
    val capturedAtMillis: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val compassHeadingDegrees: Float? = null,
) {
    companion object {
        val EMPTY = PhotoMetadata()

        fun fromPhotoEntity(photo: PhotoEntity): PhotoMetadata = PhotoMetadata(
            capturedAtMillis = photo.capturedAtMillis.takeIf { it > NO_CAPTURE_TIME },
            latitude = photo.latitude,
            longitude = photo.longitude,
            compassHeadingDegrees = photo.compassHeadingDegrees,
        )
    }
}

@Entity(tableName = "photos")
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val punchItemId: Long? = null,
    val updateId: Long? = null,
    val displayPath: String,
    val originalPath: String,
    val tag: PhotoTag = PhotoTag.ISSUE,
    val caption: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val capturedAtMillis: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val compassHeadingDegrees: Float? = null,
    val markupJson: String = "[]",
)

@Entity(tableName = "punch_updates")
data class PunchUpdateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val punchItemId: Long,
    val kind: UpdateKind = UpdateKind.MANUAL,
    val body: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val authorName: String = "",
)

data class PunchUpdateWithPhotos(
    val update: PunchUpdateEntity,
    val photos: List<PhotoEntity>,
)

data class PunchItemWithPhotos(
    val item: PunchItemEntity,
    val photos: List<PhotoEntity>,
    val updates: List<PunchUpdateWithPhotos>,
)

data class StatusCounts(
    val draft: Int = 0,
    val open: Int = 0,
    val inProgress: Int = 0,
    val closed: Int = 0,
    val total: Int = 0,
    val completionFraction: Float = 0f,
)

data class ProjectWithCounts(
    val project: ProjectEntity,
    val counts: StatusCounts,
)

data class AppSettings(
    val companyName: String = "",
    val inspectorName: String = "",
    val logoPath: String = "",
    val theme: ThemeMode = ThemeMode.DARK,
)

data class SessionPhoto(
    val id: String,
    val originalPath: String,
    val displayPath: String,
    val tag: PhotoTag = PhotoTag.ISSUE,
    val caption: String = "",
    val metadata: PhotoMetadata = PhotoMetadata(),
    val markupJson: String = "[]",
)

data class CaptureSessionState(
    val projectId: Long,
    val attachToItemId: Long? = null,
    val rewalkItemId: Long? = null,
    val photos: List<SessionPhoto> = emptyList(),
)

data class RecentlyDeletedNotice(
    val projectId: Long,
    val itemIds: List<Long>,
    val itemNumbers: List<Int>,
)

data class PunchEditSnapshot(
    val title: String,
    val location: String,
    val trades: List<String>,
    val subcontractors: List<String>,
    val priority: PunchPriority,
    val status: PunchStatus,
    val dueDateIso: String?,
    val notes: String,
)

data class PunchItemFormDraft(
    val title: String = "",
    val location: String = "",
    val trades: List<String> = listOf("General"),
    val subcontractors: List<String> = emptyList(),
    val priority: PunchPriority = PunchPriority.MEDIUM,
    val status: PunchStatus = PunchStatus.OPEN,
    val dueDateIso: String? = null,
    val notes: String = "",
    val updateNote: String = "",
) {
    companion object {
        fun fromItem(item: PunchItemEntity): PunchItemFormDraft = PunchItemFormDraft(
            title = item.title,
            location = item.location,
            trades = item.trades.ifEmpty { listOf("General") },
            subcontractors = item.subcontractors.map { it.subcontractorName },
            priority = item.priority,
            status = item.status,
            dueDateIso = item.dueDateIso,
            notes = item.notes,
            updateNote = "",
        )
    }
}

fun encodeFormDraft(draft: PunchItemFormDraft): String {
    val obj = org.json.JSONObject()
    obj.put("title", draft.title)
    obj.put("location", draft.location)
    obj.put("trades", org.json.JSONArray(draft.trades))
    obj.put("subcontractors", org.json.JSONArray(draft.subcontractors))
    obj.put("priority", draft.priority.name)
    obj.put("status", draft.status.name)
    if (draft.dueDateIso != null) obj.put("dueDateIso", draft.dueDateIso) else obj.put("dueDateIso", org.json.JSONObject.NULL)
    obj.put("notes", draft.notes)
    obj.put("updateNote", draft.updateNote)
    return obj.toString()
}

fun decodeFormDraft(json: String?): PunchItemFormDraft? {
    if (json.isNullOrBlank()) return null
    return runCatching {
        val obj = org.json.JSONObject(json)
        val tradesArr = obj.optJSONArray("trades")
        val trades = if (tradesArr != null) {
            List(tradesArr.length()) { tradesArr.optString(it) }.filter { it.isNotBlank() }
        } else emptyList()
        val subsArr = obj.optJSONArray("subcontractors")
        val subs = if (subsArr != null) {
            List(subsArr.length()) { subsArr.optString(it) }.filter { it.isNotBlank() }
        } else emptyList()
        PunchItemFormDraft(
            title = obj.optString("title", ""),
            location = obj.optString("location", ""),
            trades = trades.ifEmpty { listOf("General") },
            subcontractors = subs,
            priority = PunchPriority.parse(obj.optString("priority", PunchPriority.MEDIUM.name)),
            status = PunchStatus.parse(obj.optString("status", PunchStatus.OPEN.name)),
            dueDateIso = if (obj.has("dueDateIso") && !obj.isNull("dueDateIso")) obj.optString("dueDateIso") else null,
            notes = obj.optString("notes", ""),
            updateNote = obj.optString("updateNote", ""),
        )
    }.getOrNull()
}

data class PunchListGroup(
    val header: String?,
    val items: List<PunchItemEntity>,
)

fun displayPunchTitle(title: String): String {
    val trimmed = title.trim()
    return trimmed.ifEmpty { "Untitled draft" }
}

fun countsForItems(items: List<PunchItemEntity>): StatusCounts {
    var draft = 0
    var open = 0
    var inProgress = 0
    var closed = 0
    for (item in items) {
        if (item.deletedAt != null) continue
        when (item.status) {
            PunchStatus.DRAFT -> draft++
            PunchStatus.OPEN -> open++
            PunchStatus.IN_PROGRESS -> inProgress++
            PunchStatus.CLOSED -> closed++
        }
    }
    val total = draft + open + inProgress + closed
    return StatusCounts(
        draft = draft,
        open = open,
        inProgress = inProgress,
        closed = closed,
        total = total,
        completionFraction = if (total == 0) 0f else closed.toFloat() / total.toFloat(),
    )
}

fun partialCompletionLabel(subs: List<PunchItemSubcontractor>): String {
    if (subs.isEmpty()) return "No subcontractors assigned"
    val done = subs.count { it.isCompleted }
    if (done == subs.size) return "${subs.size}/${subs.size} subs done"
    val remaining = subs.filter { !it.isCompleted }.joinToString(", ") { it.subcontractorName }
    return "$done/${subs.size} subs done — $remaining still open"
}

fun sanitizeTagName(value: String): String =
    value.replace(",", " ").replace(Regex("\\s+"), " ").trim()

fun normalizeTagNames(values: List<String>, fallback: String? = null): List<String> {
    val seen = LinkedHashSet<String>()
    for (raw in values) {
        val cleaned = sanitizeTagName(raw)
        if (cleaned.isNotEmpty()) seen.add(cleaned)
    }
    if (seen.isEmpty() && fallback != null) return listOf(fallback)
    return seen.toList()
}

fun deletedRemainingDays(deletedAt: Long, now: Long = System.currentTimeMillis()): Int {
    val elapsed = max(0L, now - deletedAt)
    val remaining = max(0L, RECENTLY_DELETED_RETENTION_MS - elapsed)
    return max(1, ceil(remaining.toDouble() / (24.0 * 60.0 * 60.0 * 1000.0)).toInt())
}

fun deletedRemainingLabel(deletedAt: Long, now: Long = System.currentTimeMillis()): String {
    val days = deletedRemainingDays(deletedAt, now)
    return if (days == 1) {
        "1 day remaining before permanent deletion"
    } else {
        "$days days remaining before permanent deletion"
    }
}

fun deletedCompactLabel(deletedAt: Long, now: Long = System.currentTimeMillis()): String =
    "${deletedRemainingDays(deletedAt, now)}d left"

fun projectAvatarLetter(name: String): String {
    val first = name.trim().firstOrNull()
    return first?.uppercaseChar()?.toString() ?: "P"
}

fun projectAvatarColor(projectId: Long, name: String): Color {
    val key = if (projectId != 0L) "id:$projectId" else "name:${name.trim()}"
    var hash = 0
    for (c in key) {
        hash = 31 * hash + c.code
    }
    val index = (hash and 0x7fffffff) % ProjectAvatarPalette.size
    return ProjectAvatarPalette[index]
}

fun normalizeCompassHeading(degrees: Float): Float {
    var value = degrees % 360f
    if (value < 0f) value += 360f
    return value
}

fun compassCardinal(degrees: Float): String {
    val labels = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val index = floor(((normalizeCompassHeading(degrees) + 22.5f) % 360f) / 45f).toInt()
    return labels.getOrElse(index) { "N" }
}

fun formatCompassHeading(degrees: Float): String {
    val norm = normalizeCompassHeading(degrees).toInt()
    return "${compassCardinal(degrees)} ($norm°)"
}

fun formatShortTimestamp(millis: Long): String {
    val fmt = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US)
    return fmt.format(Date(millis))
}

fun photoMetadataSummary(meta: PhotoMetadata): String {
    val parts = mutableListOf<String>()
    val ts = meta.capturedAtMillis
    if (ts != null && ts > NO_CAPTURE_TIME) {
        parts.add(formatShortTimestamp(ts))
    }
    if (meta.latitude != null && meta.longitude != null) {
        parts.add(String.format(Locale.US, "%.5f, %.5f", meta.latitude, meta.longitude))
    }
    if (meta.compassHeadingDegrees != null) {
        parts.add(formatCompassHeading(meta.compassHeadingDegrees))
    }
    return parts.joinToString(" · ")
}

fun formatNoticeMessage(notice: RecentlyDeletedNotice): String {
    if (notice.itemIds.size == 1) {
        val num = notice.itemNumbers.firstOrNull()
        return if (num != null) "Moved #$num to Recently Deleted" else "Moved item to Recently Deleted"
    }
    return "Moved ${notice.itemIds.size} items to Recently Deleted"
}

fun diffPunchEdit(before: PunchEditSnapshot, after: PunchEditSnapshot): List<String> {
    fun norm(vals: List<String>) = vals.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    val entries = mutableListOf<String>()
    if (before.title.trim() != after.title.trim()) entries.add("Title updated")
    if (before.location.trim() != after.location.trim()) entries.add("Location updated")
    if (norm(before.trades) != norm(after.trades)) entries.add("Trades updated")
    val beforeSubs = norm(before.subcontractors)
    val afterSubs = norm(after.subcontractors)
    if (beforeSubs != afterSubs) {
        val beforeSet = beforeSubs.toSet()
        val afterSet = afterSubs.toSet()
        val added = afterSubs.filter { it !in beforeSet }
        val removed = beforeSubs.filter { it !in afterSet }
        val parts = mutableListOf<String>()
        if (added.isNotEmpty()) parts.add("added ${added.joinToString(", ")}")
        if (removed.isNotEmpty()) parts.add("removed ${removed.joinToString(", ")}")
        entries.add(
            if (parts.isNotEmpty()) "Subcontractors updated: ${parts.joinToString("; ")}"
            else "Subcontractors updated"
        )
    }
    if (before.priority != after.priority) entries.add("Priority updated")
    if (before.status != after.status) {
        entries.add("Status changed: ${before.status.label} → ${after.status.label}")
    }
    if (before.dueDateIso != after.dueDateIso) entries.add("Due date updated")
    if (before.notes.trim() != after.notes.trim()) entries.add("Notes updated")
    return entries
}

fun groupPunchItems(items: List<PunchItemEntity>, groupBy: PunchGroupBy): List<PunchListGroup> {
    if (groupBy == PunchGroupBy.NONE) {
        return listOf(PunchListGroup(header = null, items = items))
    }
    if (groupBy == PunchGroupBy.LOCATION) {
        val buckets = LinkedHashMap<String, MutableList<PunchItemEntity>>()
        val headers = HashMap<String, String>()
        val recency = HashMap<String, Long>()
        for (item in items) {
            val trimmed = item.location.trim()
            val key = trimmed.lowercase(Locale.US)
            buckets.getOrPut(key) { mutableListOf() }.add(item)
            if (trimmed.isEmpty()) {
                headers[key] = "No location"
            } else {
                val usedAt = max(item.updatedAt, item.createdAt)
                val prev = recency[key]
                if (prev == null || usedAt >= prev) {
                    recency[key] = usedAt
                    headers[key] = trimmed
                }
            }
        }
        return buckets.entries
            .sortedWith { (kA, _), (kB, _) ->
                when {
                    kA.isEmpty() && kB.isNotEmpty() -> 1
                    kB.isEmpty() && kA.isNotEmpty() -> -1
                    else -> (headers[kA] ?: "").lowercase(Locale.US)
                        .compareTo((headers[kB] ?: "").lowercase(Locale.US))
                }
            }
            .map { (key, list) -> PunchListGroup(header = headers[key] ?: "No location", items = list) }
    }

    val buckets = LinkedHashMap<String, MutableList<PunchItemEntity>>()
    for (item in items) {
        val keys: List<String> = when (groupBy) {
            PunchGroupBy.TRADE -> item.trades.ifEmpty { listOf("General") }
            PunchGroupBy.SUBCONTRACTOR -> when {
                item.subcontractors.isNotEmpty() -> item.subcontractors.map { it.subcontractorName }
                item.assignee.isNotBlank() -> item.assignee.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                else -> listOf("Unassigned")
            }
            PunchGroupBy.PRIORITY -> listOf(item.priority.label)
            PunchGroupBy.STATUS -> listOf(item.status.label)
            PunchGroupBy.NONE, PunchGroupBy.LOCATION -> listOf("")
        }
        for (k in keys) {
            buckets.getOrPut(k) { mutableListOf() }.add(item)
        }
    }
    return buckets.entries
        .sortedBy { it.key.lowercase(Locale.US) }
        .map { (header, list) -> PunchListGroup(header = header, items = list) }
}

fun extractProjectLocations(items: List<PunchItemEntity>): List<String> {
    val best = LinkedHashMap<String, Pair<String, Long>>()
    for (item in items) {
        val trimmed = item.location.trim()
        if (trimmed.isEmpty()) continue
        val key = trimmed.lowercase(Locale.US)
        val usedAt = max(item.updatedAt, item.createdAt)
        val existing = best[key]
        if (existing == null || usedAt >= existing.second) {
            best[key] = trimmed to usedAt
        }
    }
    return best.values.sortedByDescending { it.second }.map { it.first }
}

fun historyMetaLine(timestamp: String, kindLabel: String, authorName: String): String {
    val author = authorName.trim()
    return if (author.isNotEmpty()) "$timestamp · $kindLabel · $author" else "$timestamp · $kindLabel"
}

fun summarizeCardTrades(trades: List<String>, fallbackTrade: String): Pair<String, Int> {
    val list = when {
        trades.isNotEmpty() -> trades
        fallbackTrade.isNotBlank() -> fallbackTrade.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        else -> listOf("General")
    }
    if (list.size <= 2) return list.joinToString(", ") to 0
    val maxChars = 46
    val shown = mutableListOf(list.first())
    var chars = list.first().length
    for (i in 1 until list.size) {
        val nextLen = chars + 2 + list[i].length
        if (nextLen <= maxChars && shown.size < 3) {
            shown.add(list[i])
            chars = nextLen
        } else {
            break
        }
    }
    return shown.joinToString(", ") to max(0, list.size - shown.size)
}

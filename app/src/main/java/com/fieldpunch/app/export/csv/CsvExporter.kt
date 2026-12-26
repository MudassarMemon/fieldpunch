package com.fieldpunch.app.export.csv

import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.db.PunchItemSubcontractorEntity
import com.fieldpunch.app.data.model.CompassHeading
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CsvExporter {
    val HEADERS: List<String> = listOf(
        "Project Name",
        "Item Number",
        "Title",
        "Location",
        "Trades",
        "Priority",
        "Status",
        "Subcontractors",
        "Due Date",
        "Notes",
        "Photo Count",
        "Photo Metadata",
        "Update Count",
        "Created At",
        "Updated At",
    )

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault())

    fun export(
        project: ProjectEntity,
        items: List<PunchItemEntity>,
        photosByItem: Map<Long, List<PhotoEntity>>,
        tradesByItem: Map<Long, List<String>> = emptyMap(),
        subsByItem: Map<Long, List<PunchItemSubcontractorEntity>> = emptyMap(),
        updateCounts: Map<Long, Int> = emptyMap(),
    ): String {
        val rows = mutableListOf<List<String>>()
        rows += HEADERS
        items.sortedBy { it.itemNumber }.forEach { item ->
            val photos = photosByItem[item.id].orEmpty()
            val trades = tradesByItem[item.id].orEmpty().ifEmpty {
                item.trade.split(",").map { it.trim() }.filter { it.isNotBlank() }
            }
            val subs = subsByItem[item.id].orEmpty()
            rows += listOf(
                project.name,
                item.itemNumber.toString(),
                com.fieldpunch.app.ui.PunchTitles.display(item.title),
                item.location,
                trades.joinToString("; "),
                PunchPriority.fromStorage(item.priority).label,
                PunchStatus.fromStorage(item.status).label,
                formatSubs(subs, item.assignee),
                item.dueDateEpochDay?.let { LocalDate.ofEpochDay(it).format(dateFormatter) }.orEmpty(),
                item.notes,
                photos.size.toString(),
                photoMetadataSummary(photos),
                (updateCounts[item.id] ?: 0).toString(),
                dateTimeFormatter.format(Instant.ofEpochMilli(item.createdAt)),
                dateTimeFormatter.format(Instant.ofEpochMilli(item.updatedAt)),
            )
        }
        return rows.joinToString(separator = "\r\n", postfix = "\r\n") { row ->
            row.joinToString(",") { escape(it) }
        }
    }

    fun formatSubs(subs: List<PunchItemSubcontractorEntity>, fallbackAssignee: String): String {
        if (subs.isEmpty()) return fallbackAssignee
        return subs.joinToString("; ") { sub ->
            val state = if (sub.isCompleted) "done" else "open"
            "${sub.subcontractorName} [$state]"
        }
    }

    fun photoMetadataSummary(photos: List<PhotoEntity>): String {
        if (photos.isEmpty()) return ""
        return photos.joinToString(" | ") { photo ->
            val parts = mutableListOf<String>()
            parts += dateTimeFormatter.format(Instant.ofEpochMilli(photo.capturedAtMillis))
            if (photo.latitude != null && photo.longitude != null) {
                parts += String.format(Locale.US, "%.5f, %.5f", photo.latitude, photo.longitude)
            }
            photo.compassHeadingDegrees?.let { parts += CompassHeading.format(it) }
            if (photo.markupJson.isNotBlank() && photo.markupJson != "[]") parts += "marked up"
            parts.joinToString(" · ")
        }
    }

    fun escape(value: String): String {
        val needsQuotes = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }
}

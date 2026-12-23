package com.fieldpunch.app.export.csv

import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object CsvExporter {
    val HEADERS: List<String> = listOf(
        "Project Name",
        "Item Number",
        "Title",
        "Location",
        "Trade",
        "Priority",
        "Status",
        "Assigned Subcontractor",
        "Due Date",
        "Notes",
        "Photo Count",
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
    ): String {
        val rows = mutableListOf<List<String>>()
        rows += HEADERS
        items.sortedBy { it.itemNumber }.forEach { item ->
            rows += listOf(
                project.name,
                item.itemNumber.toString(),
                item.title,
                item.location,
                item.trade,
                PunchPriority.fromStorage(item.priority).label,
                PunchStatus.fromStorage(item.status).label,
                item.assignee,
                item.dueDateEpochDay?.let { LocalDate.ofEpochDay(it).format(dateFormatter) }.orEmpty(),
                item.notes,
                (photosByItem[item.id]?.size ?: 0).toString(),
                dateTimeFormatter.format(Instant.ofEpochMilli(item.createdAt)),
                dateTimeFormatter.format(Instant.ofEpochMilli(item.updatedAt)),
            )
        }
        return rows.joinToString(separator = "\r\n", postfix = "\r\n") { row ->
            row.joinToString(",") { escape(it) }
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

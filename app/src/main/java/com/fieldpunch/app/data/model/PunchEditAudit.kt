package com.fieldpunch.app.data.model

data class PunchEditSnapshot(
    val title: String,
    val location: String,
    val trades: List<String>,
    val subcontractors: List<String>,
    val priority: String,
    val status: String,
    val dueDateEpochDay: Long?,
    val notes: String,
)

object PunchEditAudit {
    fun diff(before: PunchEditSnapshot, after: PunchEditSnapshot): List<String> {
        val entries = mutableListOf<String>()
        if (before.title.trim() != after.title.trim()) entries += "Title updated"
        if (before.location.trim() != after.location.trim()) entries += "Location updated"
        if (normalize(before.trades) != normalize(after.trades)) entries += "Trades updated"
        val beforeSubs = normalize(before.subcontractors)
        val afterSubs = normalize(after.subcontractors)
        if (beforeSubs != afterSubs) {
            val added = afterSubs - beforeSubs.toSet()
            val removed = beforeSubs - afterSubs.toSet()
            val detail = buildList {
                if (added.isNotEmpty()) add("added ${added.joinToString(", ")}")
                if (removed.isNotEmpty()) add("removed ${removed.joinToString(", ")}")
            }.joinToString("; ")
            entries += if (detail.isBlank()) "Subcontractors updated" else "Subcontractors updated: $detail"
        }
        if (before.priority != after.priority) entries += "Priority updated"
        if (before.status != after.status) {
            entries += "Status changed: ${PunchStatus.fromStorage(before.status).label} → ${PunchStatus.fromStorage(after.status).label}"
        }
        if (before.dueDateEpochDay != after.dueDateEpochDay) entries += "Due date updated"
        if (before.notes.trim() != after.notes.trim()) entries += "Notes updated"
        return entries
    }

    private fun normalize(values: List<String>): List<String> =
        values.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
}

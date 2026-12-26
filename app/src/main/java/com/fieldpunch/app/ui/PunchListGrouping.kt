package com.fieldpunch.app.ui

import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus

enum class PunchGroupBy(val label: String) {
    NONE("None"),
    TRADE("Trade"),
    SUBCONTRACTOR("Subcontractor"),
    LOCATION("Location / Room"),
    PRIORITY("Priority"),
    STATUS("Status"),
}

data class PunchListGroup(
    val header: String?,
    val items: List<PunchItemEntity>,
)

object PunchListGrouping {
    fun group(items: List<PunchItemEntity>, groupBy: PunchGroupBy): List<PunchListGroup> {
        if (groupBy == PunchGroupBy.NONE) {
            return listOf(PunchListGroup(header = null, items = items))
        }
        if (groupBy == PunchGroupBy.LOCATION) {
            return groupByLocation(items)
        }
        val buckets = linkedMapOf<String, MutableList<PunchItemEntity>>()
        items.forEach { item ->
            keysFor(item, groupBy).forEach { key ->
                buckets.getOrPut(key) { mutableListOf() }.add(item)
            }
        }
        return buckets.entries
            .sortedBy { it.key.lowercase() }
            .map { PunchListGroup(header = it.key, items = it.value) }
    }

    private fun groupByLocation(items: List<PunchItemEntity>): List<PunchListGroup> {
        val buckets = linkedMapOf<String, MutableList<PunchItemEntity>>()
        val headers = mutableMapOf<String, String>()
        val recency = mutableMapOf<String, Long>()
        items.forEach { item ->
            val trimmed = item.location.trim()
            val key = if (trimmed.isBlank()) BLANK_LOCATION_KEY else trimmed.lowercase()
            buckets.getOrPut(key) { mutableListOf() }.add(item)
            if (trimmed.isBlank()) {
                headers[key] = ProjectLocations.NO_LOCATION
            } else {
                val usedAt = maxOf(item.updatedAt, item.createdAt)
                val previous = recency[key]
                if (previous == null || usedAt >= previous) {
                    recency[key] = usedAt
                    headers[key] = trimmed
                }
            }
        }
        return buckets.entries
            .sortedWith(
                compareBy<Map.Entry<String, MutableList<PunchItemEntity>>> {
                    if (it.key == BLANK_LOCATION_KEY) 1 else 0
                }.thenBy { headers.getValue(it.key).lowercase() },
            )
            .map { PunchListGroup(header = headers.getValue(it.key), items = it.value) }
    }

    private fun keysFor(item: PunchItemEntity, groupBy: PunchGroupBy): List<String> = when (groupBy) {
        PunchGroupBy.NONE -> listOf("")
        PunchGroupBy.TRADE -> item.trade.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("General") }
        PunchGroupBy.SUBCONTRACTOR -> item.assignee.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Unassigned") }
        PunchGroupBy.LOCATION -> listOf(item.location.trim().ifBlank { ProjectLocations.NO_LOCATION })
        PunchGroupBy.PRIORITY -> listOf(PunchPriority.fromStorage(item.priority).label)
        PunchGroupBy.STATUS -> listOf(PunchStatus.fromStorage(item.status).label)
    }

    private const val BLANK_LOCATION_KEY = ""
}

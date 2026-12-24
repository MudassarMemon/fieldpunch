package com.fieldpunch.app.ui

import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus

enum class PunchGroupBy(val label: String) {
    NONE("None"),
    TRADE("Trade"),
    SUBCONTRACTOR("Subcontractor"),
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

    private fun keysFor(item: PunchItemEntity, groupBy: PunchGroupBy): List<String> = when (groupBy) {
        PunchGroupBy.NONE -> listOf("")
        PunchGroupBy.TRADE -> item.trade.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("General") }
        PunchGroupBy.SUBCONTRACTOR -> item.assignee.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Unassigned") }
        PunchGroupBy.PRIORITY -> listOf(PunchPriority.fromStorage(item.priority).label)
        PunchGroupBy.STATUS -> listOf(PunchStatus.fromStorage(item.status).label)
    }
}

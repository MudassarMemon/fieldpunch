// Builds the collapsed "#N · Deleted" rows from gaps in item numbering.
package com.fieldpunch.app.data

sealed interface PunchListRow {
    data class Item(val item: PunchItemEntity) : PunchListRow

    data class DeletedPlaceholder(
        val startNumber: Int,
        val endNumber: Int,
        val hasRestorable: Boolean,
    ) : PunchListRow {
        val numberPart: String
            get() = if (startNumber == endNumber) "#$startNumber" else "#$startNumber\u2013#$endNumber"

        val label: String
            get() = formatDeletedPlaceholderLabel(startNumber, endNumber)
    }
}

fun formatDeletedPlaceholderLabel(startNumber: Int, endNumber: Int): String =
    if (startNumber == endNumber) {
        "#$startNumber \u00B7 Deleted"
    } else {
        "#$startNumber\u2013#$endNumber \u00B7 Deleted"
    }

fun shouldShowDeletedPlaceholders(
    showDeleted: Boolean,
    groupBy: PunchGroupBy,
    query: String,
    statusFilter: PunchStatus?,
    priorityFilter: PunchPriority?,
    tradeFilter: String?,
): Boolean =
    !showDeleted &&
        groupBy == PunchGroupBy.NONE &&
        query.isBlank() &&
        statusFilter == null &&
        priorityFilter == null &&
        tradeFilter == null

/**
 * Builds the plain, number-sorted punch list with collapsed deleted-item placeholder rows
 * for every missing number in 1..lastAllocated, where
 * lastAllocated = max(nextItemNumber - 1, highest existing item number).
 *
 * Consecutive missing numbers collapse into one [PunchListRow.DeletedPlaceholder]. A collapsed
 * run has [PunchListRow.DeletedPlaceholder.hasRestorable] = true if any number in its range
 * still exists as a soft-deleted row in [items], and false if every number in the run was
 * purged or permanently deleted.
 */
fun buildPunchListRowsWithPlaceholders(
    items: List<PunchItemEntity>,
    nextItemNumber: Int,
): List<PunchListRow> {
    val highestExisting = items.maxOfOrNull { it.itemNumber } ?: 0
    val lastAllocated = maxOf(0, nextItemNumber - 1, highestExisting)

    val liveItems = items
        .filter { it.deletedAt == null }
        .sortedBy { it.itemNumber }

    if (lastAllocated <= 0) {
        return liveItems.map { PunchListRow.Item(it) }
    }

    val liveNumbers = liveItems.mapTo(HashSet()) { it.itemNumber }
    val restorableDeletedNumbers = items
        .asSequence()
        .filter { it.deletedAt != null && it.itemNumber !in liveNumbers }
        .map { it.itemNumber }
        .toHashSet()

    fun hasRestorableIn(start: Int, end: Int): Boolean =
        restorableDeletedNumbers.any { it in start..end }

    val rows = ArrayList<PunchListRow>(liveItems.size + 4)
    var expectedNumber = 1

    for (liveItem in liveItems) {
        if (liveItem.itemNumber > expectedNumber) {
            val gapStart = expectedNumber
            val gapEnd = liveItem.itemNumber - 1
            rows.add(
                PunchListRow.DeletedPlaceholder(
                    startNumber = gapStart,
                    endNumber = gapEnd,
                    hasRestorable = hasRestorableIn(gapStart, gapEnd),
                )
            )
        }
        rows.add(PunchListRow.Item(liveItem))
        if (liveItem.itemNumber >= expectedNumber) {
            expectedNumber = liveItem.itemNumber + 1
        }
    }

    if (expectedNumber <= lastAllocated) {
        rows.add(
            PunchListRow.DeletedPlaceholder(
                startNumber = expectedNumber,
                endNumber = lastAllocated,
                hasRestorable = hasRestorableIn(expectedNumber, lastAllocated),
            )
        )
    }

    return rows
}

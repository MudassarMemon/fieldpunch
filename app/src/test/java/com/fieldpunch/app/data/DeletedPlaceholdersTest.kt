// Tests for deleted-item gap detection, run collapsing, and visibility rules.
package com.fieldpunch.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeletedPlaceholdersTest {

    private fun item(
        number: Int,
        deletedAt: Long? = null,
        id: Long = number.toLong(),
    ): PunchItemEntity = PunchItemEntity(
        id = id,
        projectId = 1L,
        itemNumber = number,
        title = "Item $number",
        createdAt = 1_000L,
        updatedAt = 1_000L,
        deletedAt = deletedAt,
    )

    // --- Gap & run-collapsing logic ---

    @Test
    fun `brand new project with no items produces empty row list`() {
        val rows = buildPunchListRowsWithPlaceholders(items = emptyList(), nextItemNumber = 1)
        assertTrue(rows.isEmpty())
    }

    @Test
    fun `no gaps produces only live item rows in numeric order`() {
        val items = listOf(item(3), item(1), item(2))
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 4)

        assertEquals(
            listOf(
                PunchListRow.Item(item(1)),
                PunchListRow.Item(item(2)),
                PunchListRow.Item(item(3)),
            ),
            rows,
        )
    }

    @Test
    fun `single soft-deleted gap shows single-number restorable placeholder in numeric spot`() {
        val items = listOf(item(1), item(2, deletedAt = 1000L), item(3))
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 4)

        assertEquals(
            listOf(
                PunchListRow.Item(item(1)),
                PunchListRow.DeletedPlaceholder(startNumber = 2, endNumber = 2, hasRestorable = true),
                PunchListRow.Item(item(3)),
            ),
            rows,
        )
        val placeholder = rows[1] as PunchListRow.DeletedPlaceholder
        assertEquals("#2 \u00B7 Deleted", placeholder.label)
    }

    @Test
    fun `consecutive deleted items collapse into one range row with en dash`() {
        val items = listOf(
            item(1),
            item(2),
            item(3),
            item(4, deletedAt = 1000L),
            item(5, deletedAt = 1000L),
            item(6, deletedAt = 1000L),
            item(7, deletedAt = 1000L),
            item(8),
        )
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 9)

        assertEquals(5, rows.size)
        val placeholder = rows[3] as PunchListRow.DeletedPlaceholder
        assertEquals(PunchListRow.DeletedPlaceholder(4, 7, hasRestorable = true), placeholder)
        assertEquals("#4\u2013#7 \u00B7 Deleted", placeholder.label)
        assertEquals(PunchListRow.Item(item(8)), rows[4])
    }

    @Test
    fun `leading and multiple separated deleted runs render in numeric positions`() {
        val items = listOf(
            item(1, deletedAt = 1000L),
            item(2, deletedAt = 1000L),
            item(3),
            item(4, deletedAt = 1000L),
            item(5),
            item(6, deletedAt = 1000L),
            item(7, deletedAt = 1000L),
            item(8),
        )
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 9)

        assertEquals(
            listOf(
                PunchListRow.DeletedPlaceholder(1, 2, hasRestorable = true),
                PunchListRow.Item(item(3)),
                PunchListRow.DeletedPlaceholder(4, 4, hasRestorable = true),
                PunchListRow.Item(item(5)),
                PunchListRow.DeletedPlaceholder(6, 7, hasRestorable = true),
                PunchListRow.Item(item(8)),
            ),
            rows,
        )
    }

    @Test
    fun `trailing soft-deleted items produce trailing placeholder`() {
        val items = listOf(
            item(1),
            item(2),
            item(3, deletedAt = 2000L),
            item(4, deletedAt = 2000L),
        )
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 5)

        assertEquals(
            listOf(
                PunchListRow.Item(item(1)),
                PunchListRow.Item(item(2)),
                PunchListRow.DeletedPlaceholder(3, 4, hasRestorable = true),
            ),
            rows,
        )
    }

    @Test
    fun `purged middle and trailing items remain visible as non-restorable placeholders`() {
        // Items #2, #4, #5 were hard-deleted; only #1 and #3 remain, nextItemNumber is 6.
        val items = listOf(item(1), item(3))
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 6)

        assertEquals(
            listOf(
                PunchListRow.Item(item(1)),
                PunchListRow.DeletedPlaceholder(2, 2, hasRestorable = false),
                PunchListRow.Item(item(3)),
                PunchListRow.DeletedPlaceholder(4, 5, hasRestorable = false),
            ),
            rows,
        )
    }

    @Test
    fun `collapsed run mixing purged and restorable items is marked restorable`() {
        // #2 and #4 purged, #3 still in Recently Deleted
        val items = listOf(
            item(1),
            item(3, deletedAt = 5000L),
            item(5),
        )
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 6)

        assertEquals(
            listOf(
                PunchListRow.Item(item(1)),
                PunchListRow.DeletedPlaceholder(2, 4, hasRestorable = true),
                PunchListRow.Item(item(5)),
            ),
            rows,
        )
    }

    @Test
    fun `all items soft-deleted renders single restorable collapsed placeholder`() {
        val items = listOf(
            item(1, deletedAt = 1000L),
            item(2, deletedAt = 1000L),
            item(3, deletedAt = 1000L),
        )
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 4)

        assertEquals(
            listOf(PunchListRow.DeletedPlaceholder(1, 3, hasRestorable = true)),
            rows,
        )
    }

    @Test
    fun `all items purged renders single non-restorable collapsed placeholder`() {
        val rows = buildPunchListRowsWithPlaceholders(items = emptyList(), nextItemNumber = 4)

        assertEquals(
            listOf(PunchListRow.DeletedPlaceholder(1, 3, hasRestorable = false)),
            rows,
        )
        assertEquals("#1\u2013#3 \u00B7 Deleted", (rows.single() as PunchListRow.DeletedPlaceholder).label)
    }

    @Test
    fun `single item purged renders single-number placeholder`() {
        val rows = buildPunchListRowsWithPlaceholders(items = emptyList(), nextItemNumber = 2)

        assertEquals(
            listOf(PunchListRow.DeletedPlaceholder(1, 1, hasRestorable = false)),
            rows,
        )
        assertEquals("#1 \u00B7 Deleted", (rows.single() as PunchListRow.DeletedPlaceholder).label)
    }

    @Test
    fun `restoring an item splits collapsed placeholder run and eventually removes it`() {
        val before = listOf(
            item(1),
            item(2, deletedAt = 1000L),
            item(3, deletedAt = 1000L),
            item(4, deletedAt = 1000L),
            item(5),
        )
        assertEquals(
            listOf(
                PunchListRow.Item(item(1)),
                PunchListRow.DeletedPlaceholder(2, 4, hasRestorable = true),
                PunchListRow.Item(item(5)),
            ),
            buildPunchListRowsWithPlaceholders(before, nextItemNumber = 6),
        )

        // Restore #3 -> splits into #2 placeholder, live #3, #4 placeholder
        val afterRestore3 = before.map { if (it.itemNumber == 3) it.copy(deletedAt = null) else it }
        assertEquals(
            listOf(
                PunchListRow.Item(item(1)),
                PunchListRow.DeletedPlaceholder(2, 2, hasRestorable = true),
                PunchListRow.Item(item(3)),
                PunchListRow.DeletedPlaceholder(4, 4, hasRestorable = true),
                PunchListRow.Item(item(5)),
            ),
            buildPunchListRowsWithPlaceholders(afterRestore3, nextItemNumber = 6),
        )

        // Restore #2 and #4 -> no placeholders remain
        val afterRestoreAll = afterRestore3.map { it.copy(deletedAt = null) }
        assertEquals(
            (1..5).map { PunchListRow.Item(item(it)) },
            buildPunchListRowsWithPlaceholders(afterRestoreAll, nextItemNumber = 6),
        )
    }

    @Test
    fun `derives last allocated number from max of nextItemNumber minus 1 and highest existing item`() {
        // Even if nextItemNumber lagged behind existing items, gaps up to highest existing still appear
        val items = listOf(item(1), item(3, deletedAt = 1000L))
        val rows = buildPunchListRowsWithPlaceholders(items = items, nextItemNumber = 2)

        assertEquals(
            listOf(
                PunchListRow.Item(item(1)),
                PunchListRow.DeletedPlaceholder(2, 3, hasRestorable = true),
            ),
            rows,
        )
    }

    // --- Visibility rules ---

    @Test
    fun `placeholders are visible only in plain ungrouped unfiltered list with showDeleted off`() {
        assertTrue(
            shouldShowDeletedPlaceholders(
                showDeleted = false,
                groupBy = PunchGroupBy.NONE,
                query = "",
                statusFilter = null,
                priorityFilter = null,
                tradeFilter = null,
            )
        )
        assertTrue(
            shouldShowDeletedPlaceholders(
                showDeleted = false,
                groupBy = PunchGroupBy.NONE,
                query = "   ",
                statusFilter = null,
                priorityFilter = null,
                tradeFilter = null,
            )
        )
    }

    @Test
    fun `placeholders hide when showDeleted is on`() {
        assertFalse(
            shouldShowDeletedPlaceholders(
                showDeleted = true,
                groupBy = PunchGroupBy.NONE,
                query = "",
                statusFilter = null,
                priorityFilter = null,
                tradeFilter = null,
            )
        )
    }

    @Test
    fun `placeholders hide when any group by is active`() {
        for (groupBy in PunchGroupBy.entries.filter { it != PunchGroupBy.NONE }) {
            assertFalse(
                "Expected placeholders hidden for groupBy=$groupBy",
                shouldShowDeletedPlaceholders(
                    showDeleted = false,
                    groupBy = groupBy,
                    query = "",
                    statusFilter = null,
                    priorityFilter = null,
                    tradeFilter = null,
                ),
            )
        }
    }

    @Test
    fun `placeholders hide when search query is present`() {
        assertFalse(
            shouldShowDeletedPlaceholders(
                showDeleted = false,
                groupBy = PunchGroupBy.NONE,
                query = "door",
                statusFilter = null,
                priorityFilter = null,
                tradeFilter = null,
            )
        )
    }

    @Test
    fun `placeholders hide when status, priority, or trade filter is applied`() {
        for (status in PunchStatus.entries) {
            assertFalse(
                "Expected placeholders hidden for statusFilter=$status",
                shouldShowDeletedPlaceholders(
                    showDeleted = false,
                    groupBy = PunchGroupBy.NONE,
                    query = "",
                    statusFilter = status,
                    priorityFilter = null,
                    tradeFilter = null,
                ),
            )
        }
        for (priority in PunchPriority.entries) {
            assertFalse(
                "Expected placeholders hidden for priorityFilter=$priority",
                shouldShowDeletedPlaceholders(
                    showDeleted = false,
                    groupBy = PunchGroupBy.NONE,
                    query = "",
                    statusFilter = null,
                    priorityFilter = priority,
                    tradeFilter = null,
                ),
            )
        }
        assertFalse(
            shouldShowDeletedPlaceholders(
                showDeleted = false,
                groupBy = PunchGroupBy.NONE,
                query = "",
                statusFilter = null,
                priorityFilter = null,
                tradeFilter = "Electrical",
            )
        )
    }
}

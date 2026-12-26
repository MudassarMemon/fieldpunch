package com.fieldpunch.app.ui

import com.fieldpunch.app.data.db.PunchItemEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PunchListGroupingTest {
    private val items = listOf(
        item(1, "Door", "Doors & Hardware", "Pacific Door", "HIGH", "OPEN"),
        item(2, "Leak", "Plumbing", "ABC Plumbing, City Pipe", "URGENT", "IN_PROGRESS"),
        item(3, "Paint", "Drywall & Paint", "", "LOW", "DRAFT"),
    )

    @Test
    fun noneKeepsSingleUngroupedList() {
        val groups = PunchListGrouping.group(items, PunchGroupBy.NONE)
        assertThat(groups).hasSize(1)
        assertThat(groups.single().header).isNull()
        assertThat(groups.single().items).hasSize(3)
    }

    @Test
    fun groupsByTradeSubcontractorPriorityAndStatus() {
        val byTrade = PunchListGrouping.group(items, PunchGroupBy.TRADE)
        assertThat(byTrade.map { it.header }).containsExactly("Doors & Hardware", "Drywall & Paint", "Plumbing").inOrder()

        val bySub = PunchListGrouping.group(items, PunchGroupBy.SUBCONTRACTOR)
        assertThat(bySub.map { it.header }).containsExactly("ABC Plumbing", "City Pipe", "Pacific Door", "Unassigned").inOrder()
        assertThat(bySub.first { it.header == "ABC Plumbing" }.items.map { it.id }).containsExactly(2L)
        assertThat(bySub.first { it.header == "City Pipe" }.items.map { it.id }).containsExactly(2L)

        val commaSafe = PunchListGrouping.group(
            listOf(item(4, "RTU", "HVAC Mechanical", "ABC Plumbing Inc", "MEDIUM", "OPEN")),
            PunchGroupBy.TRADE,
        )
        assertThat(commaSafe.map { it.header }).containsExactly("HVAC Mechanical")

        val byPriority = PunchListGrouping.group(items, PunchGroupBy.PRIORITY)
        assertThat(byPriority.map { it.header }).containsExactly("High", "Low", "Urgent").inOrder()

        val byStatus = PunchListGrouping.group(items, PunchGroupBy.STATUS)
        assertThat(byStatus.map { it.header }).containsExactly("Draft", "In Progress", "Open").inOrder()
    }

    @Test
    fun groupsByLocationWithBlankRoomsLast() {
        val located = listOf(
            item(1, "Door", "Doors & Hardware", "Pacific Door", "HIGH", "OPEN", location = "Room 203"),
            item(2, "Leak", "Plumbing", "ABC Plumbing", "URGENT", "IN_PROGRESS", location = "  room 203 "),
            item(3, "Paint", "Drywall & Paint", "", "LOW", "DRAFT", location = ""),
            item(4, "Light", "Electrical", "", "MEDIUM", "OPEN", location = "Lobby"),
            item(5, "Tile", "Finishes", "", "MEDIUM", "OPEN", location = "   "),
        )

        val byLocation = PunchListGrouping.group(located, PunchGroupBy.LOCATION)
        assertThat(byLocation.map { it.header }).containsExactly("Lobby", "room 203", "No location").inOrder()
        assertThat(byLocation.first { it.header == "room 203" }.items.map { it.id }).containsExactly(1L, 2L)
        assertThat(byLocation.first { it.header == "No location" }.items.map { it.id }).containsExactly(3L, 5L)
        assertThat(PunchGroupBy.LOCATION.label).isEqualTo("Location / Room")
    }

    private fun item(
        id: Long,
        title: String,
        trade: String,
        assignee: String,
        priority: String,
        status: String,
        location: String = "",
    ) = PunchItemEntity(
        id = id,
        projectId = 1,
        itemNumber = id.toInt(),
        title = title,
        location = location,
        trade = trade,
        assignee = assignee,
        priority = priority,
        status = status,
        createdAt = 1,
        updatedAt = 1,
    )
}

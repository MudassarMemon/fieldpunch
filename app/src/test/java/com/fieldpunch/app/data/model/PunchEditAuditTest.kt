package com.fieldpunch.app.data.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PunchEditAuditTest {
    @Test
    fun diffsHumanReadableFieldChanges() {
        val before = PunchEditSnapshot(
            title = "Door binds",
            location = "Exam 214",
            trades = listOf("Doors & Hardware"),
            subcontractors = listOf("Pacific Door"),
            priority = "HIGH",
            status = "OPEN",
            dueDateEpochDay = 20_000,
            notes = "",
        )
        val after = before.copy(
            title = "Door still binds",
            location = "Exam 215",
            trades = listOf("Doors & Hardware", "Carpentry"),
            subcontractors = listOf("Pacific Door", "ABC Plumbing"),
            priority = "URGENT",
            status = "IN_PROGRESS",
            dueDateEpochDay = 20_010,
        )
        assertThat(PunchEditAudit.diff(before, after)).containsExactly(
            "Title updated",
            "Location updated",
            "Trades updated",
            "Subcontractors updated: added ABC Plumbing",
            "Priority updated",
            "Status changed: Open → In Progress",
            "Due date updated",
        ).inOrder()
    }

    @Test
    fun unchangedSnapshotsProduceNoEntries() {
        val snapshot = PunchEditSnapshot("A", "B", listOf("General"), emptyList(), "MEDIUM", "OPEN", null, "")
        assertThat(PunchEditAudit.diff(snapshot, snapshot)).isEmpty()
    }
}

package com.fieldpunch.app.ui

import com.fieldpunch.app.data.db.PunchItemEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PunchListSelectionTest {
    @Test
    fun longPressSelectsActiveItemsAndIgnoresDeletedOnes() {
        val active = item(1, deletedAt = null)
        val deleted = item(2, deletedAt = 10L)
        assertThat(PunchListSelection.enter(active)).containsExactly(1L)
        assertThat(PunchListSelection.enter(deleted)).isEmpty()
        assertThat(PunchListSelection.toggle(setOf(1L), deleted)).containsExactly(1L)
        assertThat(PunchListSelection.toggle(setOf(1L), active)).isEmpty()
        assertThat(PunchListSelection.toggle(emptySet(), active)).containsExactly(1L)
    }

    @Test
    fun selectAllUsesVisibleActiveItemsOnly() {
        val visible = listOf(
            item(1, deletedAt = null),
            item(2, deletedAt = 5L),
            item(3, deletedAt = null),
        )
        assertThat(PunchListSelection.selectVisible(visible)).containsExactly(1L, 3L)
        assertThat(PunchListSelection.prune(setOf(1L, 2L, 9L), visible)).containsExactly(1L)
    }

    private fun item(id: Long, deletedAt: Long?) = PunchItemEntity(
        id = id,
        projectId = 1,
        itemNumber = id.toInt(),
        title = "Item $id",
        createdAt = 1,
        updatedAt = 1,
        deletedAt = deletedAt,
    )
}

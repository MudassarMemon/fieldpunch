package com.fieldpunch.app.ui

import com.fieldpunch.app.data.db.PunchItemEntity
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProjectLocationsTest {
    @Test
    fun recentLocationsAreDistinctNewestFirstAndKeepLatestCasing() {
        val items = listOf(
            item(1, "  Room 203  ", createdAt = 10, updatedAt = 10),
            item(2, "Lobby", createdAt = 20, updatedAt = 20),
            item(3, "room 203", createdAt = 30, updatedAt = 40),
            item(4, "   ", createdAt = 50, updatedAt = 50),
            item(5, "Corridor", createdAt = 25, updatedAt = 25),
        )

        assertThat(ProjectLocations.recent(items))
            .containsExactly("room 203", "Corridor", "Lobby")
            .inOrder()
        assertThat(ProjectLocations.recentChips(ProjectLocations.recent(items)))
            .containsExactly("room 203", "Corridor", "Lobby")
            .inOrder()
    }

    @Test
    fun typingARoomFragmentSuggestsMatchingProjectLocations() {
        val locations = listOf("room 203", "Corridor", "Lobby", "Exam Room 214")

        assertThat(ProjectLocations.matching(locations, "203"))
            .containsExactly("room 203")
        assertThat(ProjectLocations.matching(locations, "ROOM"))
            .containsExactly("room 203", "Exam Room 214")
            .inOrder()
        assertThat(ProjectLocations.matching(locations, "Rm 203")).isEmpty()
        assertThat(ProjectLocations.matching(locations, "  ")).isEmpty()
        assertThat(ProjectLocations.matching(locations, "Penthouse")).isEmpty()
    }

    @Test
    fun recentChipsCapAtThreeMostRecentRooms() {
        val locations = listOf("Roof", "Lobby", "Corridor", "Room 203")
        assertThat(ProjectLocations.recentChips(locations))
            .containsExactly("Roof", "Lobby", "Corridor")
            .inOrder()
    }

    private fun item(
        id: Long,
        location: String,
        createdAt: Long,
        updatedAt: Long,
    ) = PunchItemEntity(
        id = id,
        projectId = 1,
        itemNumber = id.toInt(),
        title = "Item $id",
        location = location,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

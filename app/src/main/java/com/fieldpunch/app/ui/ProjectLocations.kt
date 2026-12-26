package com.fieldpunch.app.ui

import com.fieldpunch.app.data.db.PunchItemEntity

object ProjectLocations {
    const val RECENT_CHIP_LIMIT = 3
    const val NO_LOCATION = "No location"

    fun recent(items: List<PunchItemEntity>): List<String> {
        val seen = linkedSetOf<String>()
        val ordered = items.sortedWith(
            compareByDescending<PunchItemEntity> { it.updatedAt }
                .thenByDescending { it.createdAt }
                .thenByDescending { it.id },
        )
        val locations = mutableListOf<String>()
        ordered.forEach { item ->
            val location = item.location.trim()
            if (location.isBlank()) return@forEach
            if (seen.add(location.lowercase())) {
                locations += location
            }
        }
        return locations
    }

    fun matching(locations: List<String>, query: String): List<String> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        return locations.filter { it.contains(needle, ignoreCase = true) }
    }

    fun recentChips(locations: List<String>, limit: Int = RECENT_CHIP_LIMIT): List<String> =
        locations.take(limit)

    fun matchesCurrent(location: String, candidate: String): Boolean =
        location.trim().equals(candidate.trim(), ignoreCase = true)
}

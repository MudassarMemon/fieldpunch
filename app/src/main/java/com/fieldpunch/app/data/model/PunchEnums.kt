package com.fieldpunch.app.data.model

enum class PunchStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    CLOSED("Closed");

    fun next(): PunchStatus = when (this) {
        OPEN -> IN_PROGRESS
        IN_PROGRESS -> CLOSED
        CLOSED -> OPEN
    }

    companion object {
        fun fromStorage(value: String): PunchStatus =
            entries.firstOrNull { it.name == value } ?: OPEN
    }
}

enum class PunchPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun fromStorage(value: String): PunchPriority =
            entries.firstOrNull { it.name == value } ?: MEDIUM
    }
}

enum class PhotoTag(val label: String) {
    ISSUE("Issue"),
    BEFORE("Before"),
    AFTER("After");

    companion object {
        fun fromStorage(value: String): PhotoTag =
            entries.firstOrNull { it.name == value } ?: ISSUE
    }
}

object ConstructionTrades {
    val seeded: List<String> = listOf(
        "General",
        "Electrical",
        "Plumbing",
        "HVAC",
        "Drywall & Paint",
        "Flooring",
        "Carpentry",
        "Doors & Hardware",
        "Exterior & Roofing",
        "Concrete & Masonry",
        "Fire & Life Safety",
        "Landscaping",
    )
}

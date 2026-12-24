package com.fieldpunch.app.data.model

enum class PunchStatus(val label: String) {
    DRAFT("Draft"),
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    CLOSED("Closed");

    fun next(): PunchStatus = when (this) {
        DRAFT -> OPEN
        OPEN -> IN_PROGRESS
        IN_PROGRESS -> CLOSED
        CLOSED -> OPEN
    }

    companion object {
        fun fromStorage(value: String): PunchStatus = when (value) {
            "PARTIALLY_COMPLETED" -> IN_PROGRESS
            else -> entries.firstOrNull { it.name == value } ?: OPEN
        }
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

enum class UpdateKind(val label: String) {
    MANUAL("Note"),
    STATUS_CHANGE("Status"),
    SUB_CHECKOFF("Subcontractor completed"),
    SUB_REOPEN("Subcontractor reopened"),
    REWALK("Re-walk"),
    EDIT("Edit");

    companion object {
        fun fromStorage(value: String): UpdateKind =
            entries.firstOrNull { it.name == value } ?: MANUAL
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

object CompassHeading {
    fun normalize(degrees: Float): Float {
        var value = degrees % 360f
        if (value < 0f) value += 360f
        return value
    }

    fun cardinal(degrees: Float): String {
        val labels = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = (((normalize(degrees) + 22.5f) % 360f) / 45f).toInt()
        return labels[index]
    }

    fun format(degrees: Float?): String {
        if (degrees == null) return "Heading unavailable"
        val normalized = normalize(degrees)
        return "${cardinal(normalized)} ${normalized.toInt()}°"
    }
}

data class PhotoMetadata(
    val capturedAtMillis: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val compassHeadingDegrees: Float? = null,
) {
    fun summary(): String = PhotoStamp.lines(this).joinToString(" · ")
}

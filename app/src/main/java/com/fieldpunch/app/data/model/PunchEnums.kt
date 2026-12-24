package com.fieldpunch.app.data.model

enum class PunchStatus(val label: String) {
    DRAFT("Draft"),
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    PARTIALLY_COMPLETED("Partially Completed"),
    CLOSED("Closed");

    fun next(): PunchStatus = when (this) {
        DRAFT -> OPEN
        OPEN -> IN_PROGRESS
        IN_PROGRESS -> CLOSED
        PARTIALLY_COMPLETED -> CLOSED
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

enum class UpdateKind(val label: String) {
    MANUAL("Note"),
    STATUS_CHANGE("Status"),
    SUB_CHECKOFF("Subcontractor completed"),
    SUB_REOPEN("Subcontractor reopened"),
    REWALK("Re-walk");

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
    fun summary(): String {
        val parts = mutableListOf<String>()
        parts += java.time.Instant.ofEpochMilli(capturedAtMillis)
            .atZone(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        if (latitude != null && longitude != null) {
            parts += String.format(java.util.Locale.US, "%.5f, %.5f", latitude, longitude)
        }
        if (compassHeadingDegrees != null) {
            parts += CompassHeading.format(compassHeadingDegrees)
        }
        return parts.joinToString(" · ")
    }
}

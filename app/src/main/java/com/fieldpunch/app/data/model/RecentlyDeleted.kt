package com.fieldpunch.app.data.model

object RecentlyDeleted {
    const val RECENTLY_DELETED_RETENTION_DAYS = 30L
    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val RETENTION_MS = RECENTLY_DELETED_RETENTION_DAYS * DAY_MS

    fun isExpired(deletedAt: Long, now: Long = System.currentTimeMillis()): Boolean =
        now - deletedAt >= RETENTION_MS

    fun daysLeft(deletedAt: Long, now: Long = System.currentTimeMillis()): Int {
        val remaining = RETENTION_MS - (now - deletedAt)
        if (remaining <= 0L) return 0
        return (remaining / DAY_MS).toInt()
    }

    fun remainingLabel(deletedAt: Long, now: Long = System.currentTimeMillis()): String {
        val days = daysLeft(deletedAt, now)
        return when {
            days <= 0 -> "Expires today"
            days == 1 -> "1 day left"
            else -> "$days days left"
        }
    }

    fun compactRemainingLabel(deletedAt: Long, now: Long = System.currentTimeMillis()): String {
        val days = daysLeft(deletedAt, now)
        return if (days <= 0) "Expires today" else "${days}d left"
    }
}

package com.fieldpunch.app.data.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RecentlyDeletedTest {
    @Test
    fun remainingLabelsAndExpiryUseThirtyDayWindow() {
        val deletedAt = 1_000_000L
        val day = RecentlyDeleted.DAY_MS
        assertThat(RecentlyDeleted.RECENTLY_DELETED_RETENTION_DAYS).isEqualTo(30L)
        assertThat(RecentlyDeleted.isExpired(deletedAt, deletedAt + 29 * day)).isFalse()
        assertThat(RecentlyDeleted.isExpired(deletedAt, deletedAt + 30 * day)).isTrue()
        assertThat(RecentlyDeleted.remainingLabel(deletedAt, deletedAt)).isEqualTo("30 days left")
        assertThat(RecentlyDeleted.remainingLabel(deletedAt, deletedAt + 1 * day)).isEqualTo("29 days left")
        assertThat(RecentlyDeleted.remainingLabel(deletedAt, deletedAt + 29 * day)).isEqualTo("1 day left")
        assertThat(RecentlyDeleted.remainingLabel(deletedAt, deletedAt + 29 * day + 1)).isEqualTo("Expires today")
        assertThat(RecentlyDeleted.compactRemainingLabel(deletedAt, deletedAt + 1 * day)).isEqualTo("29d left")
    }
}

package com.fieldpunch.app.data.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RecentlyDeletedNotice(
    val projectId: Long,
    val itemId: Long,
    val itemNumber: Int,
    val itemIds: List<Long> = listOf(itemId),
    val itemNumbers: List<Int> = listOf(itemNumber),
) {
    val count: Int get() = itemIds.size.coerceAtLeast(1)

    fun message(): String = if (count == 1) {
        "Item #${itemNumbers.firstOrNull() ?: itemNumber} moved to Recently Deleted"
    } else {
        "$count items moved to Recently Deleted"
    }
}

class RecentlyDeletedNotices {
    private val _notice = MutableStateFlow<RecentlyDeletedNotice?>(null)
    val notice: StateFlow<RecentlyDeletedNotice?> = _notice.asStateFlow()

    fun publish(projectId: Long, itemId: Long, itemNumber: Int) {
        publish(projectId, listOf(itemId), listOf(itemNumber))
    }

    fun publish(projectId: Long, itemIds: List<Long>, itemNumbers: List<Int>) {
        if (itemIds.isEmpty()) return
        _notice.value = RecentlyDeletedNotice(
            projectId = projectId,
            itemId = itemIds.first(),
            itemNumber = itemNumbers.firstOrNull() ?: 0,
            itemIds = itemIds,
            itemNumbers = itemNumbers,
        )
    }

    fun clear() {
        _notice.value = null
    }
}

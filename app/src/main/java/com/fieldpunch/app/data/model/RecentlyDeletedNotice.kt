package com.fieldpunch.app.data.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RecentlyDeletedNotice(
    val projectId: Long,
    val itemId: Long,
    val itemNumber: Int,
)

class RecentlyDeletedNotices {
    private val _notice = MutableStateFlow<RecentlyDeletedNotice?>(null)
    val notice: StateFlow<RecentlyDeletedNotice?> = _notice.asStateFlow()

    fun publish(projectId: Long, itemId: Long, itemNumber: Int) {
        _notice.value = RecentlyDeletedNotice(projectId, itemId, itemNumber)
    }

    fun clear() {
        _notice.value = null
    }
}

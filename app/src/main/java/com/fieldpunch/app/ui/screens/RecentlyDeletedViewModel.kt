package com.fieldpunch.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.model.RecentlyDeleted
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.ui.PunchTitles
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecentlyDeletedRow(
    val item: PunchItemEntity,
    val title: String,
    val subtitle: String,
    val remainingLabel: String,
)

data class RecentlyDeletedUi(
    val project: ProjectEntity? = null,
    val rows: List<RecentlyDeletedRow> = emptyList(),
    val now: Long = System.currentTimeMillis(),
)

class RecentlyDeletedViewModel(
    private val repository: FieldPunchRepository,
    private val projectId: Long,
) : ViewModel() {
    val ui: StateFlow<RecentlyDeletedUi> = combine(
        repository.observeProject(projectId),
        repository.observeDeletedItems(projectId),
    ) { project, items ->
        val now = System.currentTimeMillis()
        RecentlyDeletedUi(
            project = project,
            now = now,
            rows = items.map { item ->
                val subtitle = listOf(item.location.trim(), item.trade.trim())
                    .filter { it.isNotBlank() }
                    .joinToString("  ·  ")
                RecentlyDeletedRow(
                    item = item,
                    title = PunchTitles.display(item.title),
                    subtitle = subtitle,
                    remainingLabel = RecentlyDeleted.remainingLabel(item.deletedAt ?: now, now),
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecentlyDeletedUi())

    init {
        viewModelScope.launch { repository.purgeExpiredDeletedItems() }
    }

    fun restore(itemId: Long) {
        viewModelScope.launch { repository.restoreItem(itemId) }
    }

    fun deletePermanently(itemId: Long) {
        viewModelScope.launch { repository.permanentlyDeleteItem(itemId) }
    }

    fun emptyRecentlyDeleted() {
        viewModelScope.launch { repository.emptyRecentlyDeleted(projectId) }
    }
}

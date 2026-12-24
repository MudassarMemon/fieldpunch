package com.fieldpunch.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.db.ProjectEntity
import com.fieldpunch.app.data.db.ProjectWithCounts
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.data.sample.SampleProjectSeeder
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class ProjectListViewModel(
    private val repository: FieldPunchRepository,
    private val seeder: SampleProjectSeeder,
) : ViewModel() {
    val projects: StateFlow<List<ProjectWithCounts>?> =
        repository.observeProjectsWithCounts()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun coverFile(project: ProjectEntity): File? = repository.coverFile(project)

    fun loadSample(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = seeder.loadSampleProject()
            onCreated(id)
        }
    }
}

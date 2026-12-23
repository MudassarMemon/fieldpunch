package com.fieldpunch.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProjectFormState(
    val id: Long = 0,
    val name: String = "",
    val siteAddress: String = "",
    val clientName: String = "",
    val projectCode: String = "",
    val notes: String = "",
    val loaded: Boolean = false,
    val error: String? = null,
    val saving: Boolean = false,
)

class ProjectEditViewModel(
    private val repository: FieldPunchRepository,
    private val projectId: Long,
) : ViewModel() {
    private val _state = MutableStateFlow(ProjectFormState(loaded = projectId == 0L))
    val state: StateFlow<ProjectFormState> = _state

    init {
        if (projectId != 0L) {
            viewModelScope.launch {
                val project = repository.getProject(projectId)
                if (project == null) {
                    _state.update { it.copy(loaded = true, error = "Project not found") }
                } else {
                    _state.value = ProjectFormState(
                        id = project.id,
                        name = project.name,
                        siteAddress = project.siteAddress,
                        clientName = project.clientName,
                        projectCode = project.projectCode,
                        notes = project.notes,
                        loaded = true,
                    )
                }
            }
        }
    }

    fun update(transform: (ProjectFormState) -> ProjectFormState) {
        _state.update(transform)
    }

    fun save(onSaved: (Long) -> Unit) {
        val current = _state.value
        if (current.name.isBlank()) {
            _state.update { it.copy(error = "Project name is required") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null) }
            try {
                val id = if (current.id == 0L) {
                    repository.createProject(
                        name = current.name,
                        siteAddress = current.siteAddress,
                        clientName = current.clientName,
                        projectCode = current.projectCode,
                        notes = current.notes,
                    )
                } else {
                    val existing = repository.getProject(current.id) ?: error("Project not found")
                    repository.updateProject(
                        existing.copy(
                            name = current.name,
                            siteAddress = current.siteAddress,
                            clientName = current.clientName,
                            projectCode = current.projectCode,
                            notes = current.notes,
                        ),
                    )
                    current.id
                }
                _state.update { it.copy(id = id, saving = false) }
                onSaved(id)
            } catch (t: Throwable) {
                _state.update { it.copy(saving = false, error = t.message ?: "Unable to save project") }
            }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        val id = _state.value.id
        if (id == 0L) return
        viewModelScope.launch {
            repository.deleteProject(id)
            onDeleted()
        }
    }
}

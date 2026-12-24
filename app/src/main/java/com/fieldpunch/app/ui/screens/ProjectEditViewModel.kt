package com.fieldpunch.app.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fieldpunch.app.data.files.PhotoStorage
import com.fieldpunch.app.data.model.ConstructionTrades
import com.fieldpunch.app.data.repo.FieldPunchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ProjectFormState(
    val id: Long = 0,
    val name: String = "",
    val siteAddress: String = "",
    val clientName: String = "",
    val projectCode: String = "",
    val notes: String = "",
    val coverFileName: String = "",
    val trades: List<String> = ConstructionTrades.seeded,
    val subcontractors: List<String> = emptyList(),
    val loaded: Boolean = false,
    val error: String? = null,
    val saving: Boolean = false,
)

class ProjectEditViewModel(
    private val repository: FieldPunchRepository,
    private val photoStorage: PhotoStorage,
    private val projectId: Long,
) : ViewModel() {
    private val _state = MutableStateFlow(ProjectFormState(loaded = projectId == 0L))
    val state: StateFlow<ProjectFormState> = _state

    init {
        if (projectId != 0L) {
            viewModelScope.launch { reload(projectId) }
        }
    }

    fun coverFile(): File? {
        val current = _state.value
        if (current.id == 0L || current.coverFileName.isBlank()) return null
        return photoStorage.coverFile(current.id, current.coverFileName).takeIf { it.exists() }
    }

    fun cameraCaptureFile(): File = photoStorage.newCameraCaptureFile()

    fun update(transform: (ProjectFormState) -> ProjectFormState) {
        _state.update(transform)
    }

    fun setCoverFromUri(uri: Uri) {
        val id = _state.value.id
        if (id == 0L) {
            _state.update { it.copy(error = "Save the project before adding a cover photo") }
            return
        }
        viewModelScope.launch {
            try {
                repository.setProjectCoverFromUri(id, uri)
                reload(id)
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: "Unable to save cover photo") }
            }
        }
    }

    fun setCoverFromFile(file: File) {
        val id = _state.value.id
        if (id == 0L) {
            _state.update { it.copy(error = "Save the project before adding a cover photo") }
            return
        }
        viewModelScope.launch {
            try {
                repository.setProjectCoverFromFile(id, file)
                file.delete()
                reload(id)
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: "Unable to save cover photo") }
            }
        }
    }

    fun addTrade(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val id = _state.value.id
        if (id == 0L) {
            _state.update { it.copy(trades = (it.trades + trimmed).distinct()) }
        } else {
            viewModelScope.launch {
                repository.addProjectTrade(id, trimmed)
                _state.update { it.copy(trades = repository.getProjectTrades(id)) }
            }
        }
    }

    fun addSubcontractor(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val id = _state.value.id
        if (id == 0L) {
            _state.update { it.copy(subcontractors = (it.subcontractors + trimmed).distinct()) }
        } else {
            viewModelScope.launch {
                repository.addProjectSubcontractor(id, trimmed)
                _state.update { it.copy(subcontractors = repository.getProjectSubcontractors(id)) }
            }
        }
    }

    fun removeTrade(name: String) {
        val id = _state.value.id
        if (id == 0L) {
            _state.update { it.copy(trades = it.trades - name) }
        } else {
            viewModelScope.launch {
                repository.removeProjectTrade(id, name)
                _state.update { it.copy(trades = repository.getProjectTrades(id)) }
            }
        }
    }

    fun removeSubcontractor(name: String) {
        val id = _state.value.id
        if (id == 0L) {
            _state.update { it.copy(subcontractors = it.subcontractors - name) }
        } else {
            viewModelScope.launch {
                repository.removeProjectSubcontractor(id, name)
                _state.update { it.copy(subcontractors = repository.getProjectSubcontractors(id)) }
            }
        }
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
                        trades = current.trades,
                        subcontractors = current.subcontractors,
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

    private suspend fun reload(id: Long) {
        val project = repository.getProject(id)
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
                coverFileName = project.coverFileName,
                trades = repository.getProjectTrades(project.id),
                subcontractors = repository.getProjectSubcontractors(project.id),
                loaded = true,
            )
        }
    }
}

package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.CloudCircuitRepository
import com.example.data.firebase.CloudPresetRecord
import com.example.data.firebase.CloudProjectRecord
import com.example.data.storage.ProjectSerialization
import com.example.domain.model.CircuitProject
import com.example.domain.model.CustomComponentPreset
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CloudProjectsUiState {
    data object Loading : CloudProjectsUiState
    data class Ready(
        val projects: List<CircuitProject>,
        val projectIds: Set<String>
    ) : CloudProjectsUiState
    data class Error(val message: String) : CloudProjectsUiState
}

data class CloudSyncState(
    val projectsState: CloudProjectsUiState = CloudProjectsUiState.Loading,
    val cloudPresets: List<CustomComponentPreset> = emptyList(),
    val isSyncing: Boolean = false,
    val lastSyncTimeMs: Long? = null,
    val syncNotice: String? = null
)

class CloudSyncViewModel(
    private val userId: String,
    private val cloudRepository: CloudCircuitRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CloudSyncState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    init {
        observeCloudProjects()
        observeCloudPresets()
    }

    private fun observeCloudProjects() {
        viewModelScope.launch {
            cloudRepository.observeProjects(userId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    _state.update {
                        it.copy(
                            projectsState = CloudProjectsUiState.Error(
                                error.message ?: "Unable to sync cloud projects."
                            )
                        )
                    }
                }
                .collect { records: List<CloudProjectRecord> ->
                    val parsed = records.mapNotNull { rec ->
                        runCatching { ProjectSerialization.fromJson(rec.payloadJson) }.getOrNull()
                            ?.copy(isTemplate = false)
                    }
                    val ids = records.map { it.id }.toSet()
                    _state.update {
                        it.copy(
                            projectsState = CloudProjectsUiState.Ready(parsed, ids),
                            lastSyncTimeMs = System.currentTimeMillis()
                        )
                    }
                }
        }
    }

    private fun observeCloudPresets() {
        viewModelScope.launch {
            cloudRepository.observePresets(userId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    _state.update { it.copy(syncNotice = "Preset sync paused: offline or unauthorized.") }
                }
                .collect { records: List<CloudPresetRecord> ->
                    val parsed = records.mapNotNull { rec ->
                        runCatching { ProjectSerialization.presetFromJson(rec.payloadJson) }.getOrNull()
                    }
                    _state.update { it.copy(cloudPresets = parsed) }
                }
        }
    }

    fun ensureUserProfile(user: FirebaseUser) {
        viewModelScope.launch {
            cloudRepository.ensureUserProfile(user)
                .onFailure { err ->
                    _state.update { it.copy(syncNotice = err.message ?: "Profile sync issue") }
                }
        }
    }

    fun syncProject(project: CircuitProject, announce: Boolean = false) {
        if (project.isTemplate) return
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true) }
            cloudRepository.saveProject(userId, project)
                .onSuccess {
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            lastSyncTimeMs = System.currentTimeMillis(),
                            syncNotice = if (announce) "Synced '${project.name}' to Firebase Cloud" else it.syncNotice
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isSyncing = false,
                            syncNotice = "Cloud sync failed: ${err.message ?: "error"}"
                        )
                    }
                }
        }
    }

    fun deleteCloudProject(projectId: String) {
        viewModelScope.launch {
            cloudRepository.deleteProject(userId, projectId)
                .onFailure { err ->
                    _state.update { it.copy(syncNotice = "Cloud delete failed: ${err.message ?: "error"}") }
                }
        }
    }

    fun syncPreset(preset: CustomComponentPreset) {
        viewModelScope.launch {
            cloudRepository.savePreset(userId, preset)
                .onFailure { err ->
                    _state.update { it.copy(syncNotice = "Cloud preset sync failed: ${err.message ?: "error"}") }
                }
        }
    }

    fun clearSyncNotice() {
        _state.update { it.copy(syncNotice = null) }
    }
}

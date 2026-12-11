package com.example.data.repository

import com.example.data.db.*
import com.example.data.storage.ProjectSerialization
import com.example.domain.model.CircuitProject
import com.example.domain.model.CustomComponentPreset
import com.example.domain.registry.CircuitTemplates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class ProjectRepository(private val dao: ProjectDao) {

    val allProjects: Flow<List<CircuitProject>> = dao.observeAllProjects().map { list ->
        list.mapNotNull { runCatching { ProjectSerialization.fromJson(it.payloadJson) }.getOrNull() }
    }

    val simHistory: Flow<List<SimHistoryEntity>> = dao.observeSimHistory()

    val customPresets: Flow<List<CustomComponentPreset>> = dao.observeCustomPresets().map { list ->
        list.mapNotNull { runCatching { ProjectSerialization.presetFromJson(it.payloadJson) }.getOrNull() }
    }

    suspend fun seedTemplatesIfEmpty() {
        val current = dao.observeAllProjects().first()
        val existingIds = current.map { it.id }.toSet()
        CircuitTemplates.getAllTemplates().forEach { tpl ->
            if (tpl.id !in existingIds) {
                saveProject(tpl.copy(isTemplate = false))
            }
        }
    }

    suspend fun saveProject(project: CircuitProject) {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        dao.upsertProject(
            ProjectEntity(
                id = updated.id,
                name = updated.name,
                description = updated.description,
                folder = updated.folder,
                isTemplate = updated.isTemplate,
                componentCount = updated.components.size,
                createdAt = updated.createdAt,
                updatedAt = updated.updatedAt,
                payloadJson = ProjectSerialization.toJson(updated)
            )
        )
    }

    suspend fun saveSyncedProject(project: CircuitProject) {
        dao.upsertProject(
            ProjectEntity(
                id = project.id,
                name = project.name,
                description = project.description,
                folder = project.folder,
                isTemplate = project.isTemplate,
                componentCount = project.components.size,
                createdAt = project.createdAt,
                updatedAt = project.updatedAt,
                payloadJson = ProjectSerialization.toJson(project)
            )
        )
    }

    suspend fun getProject(id: String): CircuitProject? {
        val entity = dao.getProjectById(id) ?: return null
        return runCatching { ProjectSerialization.fromJson(entity.payloadJson) }.getOrNull()
    }

    suspend fun deleteProject(id: String) {
        dao.deleteProjectById(id)
    }

    suspend fun logSimulation(project: CircuitProject, mode: String, converged: Boolean, elapsedMs: Long, summary: String) {
        dao.insertSimHistory(
            SimHistoryEntity(
                projectId = project.id,
                projectName = project.name,
                mode = mode,
                converged = converged,
                elapsedMs = elapsedMs,
                summary = summary
            )
        )
    }

    suspend fun saveCustomPreset(preset: CustomComponentPreset) {
        dao.upsertCustomPreset(
            CustomPresetEntity(
                id = preset.id,
                name = preset.name,
                baseTypeId = preset.baseTypeId,
                categoryName = preset.category.name,
                payloadJson = ProjectSerialization.presetToJson(preset)
            )
        )
    }
}

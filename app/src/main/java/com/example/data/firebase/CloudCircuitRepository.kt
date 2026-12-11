package com.example.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.storage.ProjectSerialization
import com.example.domain.model.CircuitProject
import com.example.domain.model.CustomComponentPreset
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudProjectRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val folder: String = "General",
    val componentCount: Int = 0,
    val payloadJson: String = "",
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudPresetRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val baseTypeId: String = "",
    val categoryName: String = "",
    val payloadJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudCircuitRepository(private val db: FirebaseFirestore) {

    companion object {
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9._-]{1,128}$")
        private const val MAX_JSON_CHARS = 900_000
        private const val MAX_PRESET_JSON_CHARS = 100_000

        fun create(context: Context): CloudCircuitRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            return CloudCircuitRepository(FirebaseFirestore.getInstance(databaseId))
        }

        fun isValidDocId(id: String): Boolean = VALID_ID_REGEX.matches(id)
    }

    private fun userDocRef(userId: String) =
        db.collection("users").document(userId)

    private fun projectsCollection(userId: String) =
        userDocRef(userId).collection("projects")

    private fun presetsCollection(userId: String) =
        userDocRef(userId).collection("presets")

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        if (!isValidDocId(uid)) {
            return Result.failure(IllegalArgumentException("Invalid user ID format"))
        }
        val path = "users/$uid"
        val safeName = (user.displayName ?: "Engineer").trim().take(120)
        val safeEmail = (user.email ?: "").trim().take(254)
        return try {
            val docRef = userDocRef(uid)
            try {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "email" to safeEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            } catch (notFound: FirebaseFirestoreException) {
                if (notFound.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "email" to safeEmail,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitResult()
                } else {
                    throw notFound
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                runCatching { handleFirestoreError(e, OperationType.WRITE, path) }
                    .exceptionOrNull() ?: e
            )
        }
    }

    fun observeProjects(userId: String): Flow<List<CloudProjectRecord>> {
        val path = "users/$userId/projects"
        return projectsCollection(userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudProjectRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
            .catch { error ->
                if (error is CancellationException || error.cause is CancellationException) {
                    throw error
                }
                handleFirestoreError(error, OperationType.LIST, path)
            }
    }

    suspend fun saveProject(userId: String, project: CircuitProject): Result<Unit> {
        val safeId = project.id.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(128)
        if (!isValidDocId(userId) || !isValidDocId(safeId)) {
            return Result.failure(IllegalArgumentException("Invalid document identifier"))
        }
        val path = "users/$userId/projects/$safeId"
        val normalized = if (safeId == project.id) project else project.copy(id = safeId)
        val payloadJson = ProjectSerialization.toJson(normalized)
        if (payloadJson.length < 2 || payloadJson.length > MAX_JSON_CHARS) {
            return Result.failure(IllegalArgumentException("Circuit project exceeds 900 KB cloud sync limit"))
        }

        val safeName = normalized.name.trim().ifBlank { "Untitled Circuit" }.take(160)
        val safeDesc = normalized.description.trim().take(1000)
        val safeFolder = normalized.folder.trim().ifBlank { "General" }.take(80)
        val safeCount = normalized.components.size.coerceIn(0, 5000)
        val safeClientUpdatedAt = normalized.updatedAt.coerceAtLeast(0L)

        return try {
            val docRef = projectsCollection(userId).document(safeId)
            try {
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "description" to safeDesc,
                        "folder" to safeFolder,
                        "componentCount" to safeCount,
                        "payloadJson" to payloadJson,
                        "clientUpdatedAt" to safeClientUpdatedAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            } catch (notFound: FirebaseFirestoreException) {
                if (notFound.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    docRef.set(
                        mapOf(
                            "userId" to userId,
                            "name" to safeName,
                            "description" to safeDesc,
                            "folder" to safeFolder,
                            "componentCount" to safeCount,
                            "payloadJson" to payloadJson,
                            "clientUpdatedAt" to safeClientUpdatedAt,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitResult()
                } else {
                    throw notFound
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                runCatching { handleFirestoreError(e, OperationType.WRITE, path) }
                    .exceptionOrNull() ?: e
            )
        }
    }

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val safeId = projectId.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(128)
        if (!isValidDocId(userId) || !isValidDocId(safeId)) {
            return Result.failure(IllegalArgumentException("Invalid project identifier"))
        }
        val path = "users/$userId/projects/$safeId"
        return try {
            projectsCollection(userId).document(safeId).delete().awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                runCatching { handleFirestoreError(e, OperationType.DELETE, path) }
                    .exceptionOrNull() ?: e
            )
        }
    }

    fun observePresets(userId: String): Flow<List<CloudPresetRecord>> {
        val path = "users/$userId/presets"
        return presetsCollection(userId)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CloudPresetRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
            .catch { error ->
                if (error is CancellationException || error.cause is CancellationException) {
                    throw error
                }
                handleFirestoreError(error, OperationType.LIST, path)
            }
    }

    suspend fun savePreset(userId: String, preset: CustomComponentPreset): Result<Unit> {
        val safeId = preset.id.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(128)
        if (!isValidDocId(userId) || !isValidDocId(safeId)) {
            return Result.failure(IllegalArgumentException("Invalid preset identifier"))
        }
        val path = "users/$userId/presets/$safeId"
        val normalized = if (safeId == preset.id) preset else preset.copy(id = safeId)
        val payloadJson = ProjectSerialization.presetToJson(normalized)
        if (payloadJson.length < 2 || payloadJson.length > MAX_PRESET_JSON_CHARS) {
            return Result.failure(IllegalArgumentException("Preset exceeds size limit"))
        }

        val safeName = normalized.name.trim().ifBlank { "Custom Preset" }.take(120)
        val safeBaseTypeId = normalized.baseTypeId.trim().ifBlank { "resistor" }.take(80)
        val safeCategory = normalized.category.name.take(64)

        return try {
            val docRef = presetsCollection(userId).document(safeId)
            try {
                docRef.update(
                    mapOf(
                        "name" to safeName,
                        "baseTypeId" to safeBaseTypeId,
                        "categoryName" to safeCategory,
                        "payloadJson" to payloadJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitResult()
            } catch (notFound: FirebaseFirestoreException) {
                if (notFound.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    docRef.set(
                        mapOf(
                            "userId" to userId,
                            "name" to safeName,
                            "baseTypeId" to safeBaseTypeId,
                            "categoryName" to safeCategory,
                            "payloadJson" to payloadJson,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitResult()
                } else {
                    throw notFound
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                runCatching { handleFirestoreError(e, OperationType.WRITE, path) }
                    .exceptionOrNull() ?: e
            )
        }
    }
}

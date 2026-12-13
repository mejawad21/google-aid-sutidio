package com.example.data

import kotlinx.coroutines.flow.Flow
import java.io.File

class ObservationRepository(
    private val dao: ObservationDao
) {
    val allObservations: Flow<List<ObservationEntity>> = dao.observeAll()

    fun observeById(id: Long): Flow<ObservationEntity?> = dao.observeById(id)

    suspend fun getById(id: Long): ObservationEntity? = dao.getById(id)

    suspend fun saveNewObservation(
        title: String,
        location: String,
        description: String,
        beforePhotoPath: String?,
        afterPhotoPath: String?,
        category: String,
        priority: String,
        isResolved: Boolean
    ): Long {
        val now = System.currentTimeMillis()
        val tempEntity = ObservationEntity(
            caseCode = "",
            title = title.trim(),
            location = location.trim(),
            description = description.trim(),
            beforePhotoPath = beforePhotoPath,
            afterPhotoPath = afterPhotoPath,
            category = category,
            priority = priority,
            isResolved = isResolved,
            createdAtMillis = now,
            updatedAtMillis = now,
            resolvedAtMillis = if (isResolved) now else null
        )
        val insertedId = dao.insert(tempEntity)
        val formattedCode = "OBS-%03d".format(insertedId)
        val fallbackTitle = tempEntity.title.ifBlank { "Observation $formattedCode" }
        dao.update(tempEntity.copy(id = insertedId, caseCode = formattedCode, title = fallbackTitle))
        return insertedId
    }

    suspend fun updateObservation(
        existing: ObservationEntity,
        title: String,
        location: String,
        description: String,
        beforePhotoPath: String?,
        afterPhotoPath: String?,
        category: String,
        priority: String,
        isResolved: Boolean
    ) {
        val now = System.currentTimeMillis()
        if (existing.beforePhotoPath != null && existing.beforePhotoPath != beforePhotoPath) {
            deleteFileIfExists(existing.beforePhotoPath)
        }
        if (existing.afterPhotoPath != null && existing.afterPhotoPath != afterPhotoPath) {
            deleteFileIfExists(existing.afterPhotoPath)
        }

        val finalTitle = title.trim().ifBlank { existing.caseCode.ifBlank { "Observation" } }
        val resolvedAt = when {
            isResolved && existing.resolvedAtMillis != null -> existing.resolvedAtMillis
            isResolved -> now
            else -> null
        }

        dao.update(
            existing.copy(
                title = finalTitle,
                location = location.trim(),
                description = description.trim(),
                beforePhotoPath = beforePhotoPath,
                afterPhotoPath = afterPhotoPath,
                category = category,
                priority = priority,
                isResolved = isResolved,
                updatedAtMillis = now,
                resolvedAtMillis = resolvedAt
            )
        )
    }

    suspend fun attachAfterPhoto(observation: ObservationEntity, afterPhotoPath: String) {
        if (observation.afterPhotoPath != null && observation.afterPhotoPath != afterPhotoPath) {
            deleteFileIfExists(observation.afterPhotoPath)
        }
        val now = System.currentTimeMillis()
        dao.update(
            observation.copy(
                afterPhotoPath = afterPhotoPath,
                isResolved = true,
                updatedAtMillis = now,
                resolvedAtMillis = observation.resolvedAtMillis ?: now
            )
        )
    }

    suspend fun toggleResolved(observation: ObservationEntity) {
        val now = System.currentTimeMillis()
        val nextResolved = !observation.isResolved
        dao.update(
            observation.copy(
                isResolved = nextResolved,
                updatedAtMillis = now,
                resolvedAtMillis = if (nextResolved) now else null
            )
        )
    }

    suspend fun deleteObservation(observation: ObservationEntity) {
        deleteFileIfExists(observation.beforePhotoPath)
        deleteFileIfExists(observation.afterPhotoPath)
        dao.deleteById(observation.id)
    }

    private fun deleteFileIfExists(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}

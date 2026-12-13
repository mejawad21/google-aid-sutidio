package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ObservationEntity
import com.example.data.ObservationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ObservationFilter {
    ALL,
    OPEN,
    RESOLVED
}

data class HomeUiState(
    val observations: List<ObservationEntity> = emptyList(),
    val totalCount: Int = 0,
    val openCount: Int = 0,
    val resolvedCount: Int = 0,
    val filter: ObservationFilter = ObservationFilter.ALL,
    val searchQuery: String = "",
    val isLoaded: Boolean = false
)

class ObservationViewModel(
    private val repository: ObservationRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(ObservationFilter.ALL)
    private val searchQueryFlow = MutableStateFlow("")

    val homeUiState: StateFlow<HomeUiState> = combine(
        repository.allObservations,
        filterFlow,
        searchQueryFlow
    ) { allItems, filter, query ->
        val trimmed = query.trim()
        val filtered = allItems.filter { item ->
            val matchesFilter = when (filter) {
                ObservationFilter.ALL -> true
                ObservationFilter.OPEN -> !item.isResolved
                ObservationFilter.RESOLVED -> item.isResolved
            }
            val matchesQuery = if (trimmed.isBlank()) {
                true
            } else {
                item.title.contains(trimmed, ignoreCase = true) ||
                    item.location.contains(trimmed, ignoreCase = true) ||
                    item.caseCode.contains(trimmed, ignoreCase = true) ||
                    item.category.contains(trimmed, ignoreCase = true)
            }
            matchesFilter && matchesQuery
        }

        val resolved = allItems.count { it.isResolved }
        HomeUiState(
            observations = filtered,
            totalCount = allItems.size,
            openCount = allItems.size - resolved,
            resolvedCount = resolved,
            filter = filter,
            searchQuery = query,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeUiState()
    )

    fun setFilter(filter: ObservationFilter) {
        filterFlow.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun observeObservation(id: Long): Flow<ObservationEntity?> = repository.observeById(id)

    suspend fun getObservation(id: Long): ObservationEntity? = repository.getById(id)

    suspend fun createObservation(
        title: String,
        location: String,
        description: String,
        beforePhotoPath: String?,
        afterPhotoPath: String?,
        category: String,
        priority: String,
        isResolved: Boolean
    ): Long {
        return repository.saveNewObservation(
            title = title,
            location = location,
            description = description,
            beforePhotoPath = beforePhotoPath,
            afterPhotoPath = afterPhotoPath,
            category = category,
            priority = priority,
            isResolved = isResolved
        )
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
        repository.updateObservation(
            existing = existing,
            title = title,
            location = location,
            description = description,
            beforePhotoPath = beforePhotoPath,
            afterPhotoPath = afterPhotoPath,
            category = category,
            priority = priority,
            isResolved = isResolved
        )
    }

    fun attachAfterPhoto(observation: ObservationEntity, afterPhotoPath: String) {
        viewModelScope.launch {
            repository.attachAfterPhoto(observation, afterPhotoPath)
        }
    }

    fun toggleResolved(observation: ObservationEntity) {
        viewModelScope.launch {
            repository.toggleResolved(observation)
        }
    }

    fun deleteObservation(observation: ObservationEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteObservation(observation)
            onDeleted()
        }
    }
}

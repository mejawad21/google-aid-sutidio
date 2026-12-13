package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "observations")
data class ObservationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val caseCode: String = "",
    val title: String = "",
    val location: String = "",
    val description: String = "",
    val beforePhotoPath: String? = null,
    val afterPhotoPath: String? = null,
    val category: String = "General",
    val priority: String = "P2",
    val isResolved: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val resolvedAtMillis: Long? = null
)

enum class ObservationCategory(val label: String) {
    GENERAL("General"),
    PLUMBING("Plumbing"),
    ELECTRICAL("Electrical"),
    STRUCTURAL("Structural"),
    SAFETY("Safety"),
    EXTERIOR("Exterior"),
    CLEANING("Cleaning")
}

enum class ObservationPriority(val label: String) {
    P1("P1"),
    P2("P2"),
    P3("P3");

    companion object {
        fun fromRaw(raw: String): ObservationPriority = when (raw.trim().uppercase()) {
            "P1", "URGENT" -> P1
            "P2", "STANDARD" -> P2
            "P3" -> P3
            else -> P2
        }
    }
}

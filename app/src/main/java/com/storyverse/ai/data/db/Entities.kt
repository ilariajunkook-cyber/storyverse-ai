package com.storyverse.ai.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String,
    val premise: String = "",
    val language: String = "ar",
    val style: String = "",
    val script: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "characters",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class StoryCharacter(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val description: String = "",
    val appearance: String = "",
    val notes: String = "",
    @ColumnInfo(defaultValue = "''") val voice: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "story_notes",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class StoryNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val kind: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "scenes",
    foreignKeys = [
        ForeignKey(
            entity = Project::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class Scene(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val orderIndex: Int,
    val title: String,
    val description: String = "",
    val status: String = "draft",
    @ColumnInfo(defaultValue = "''") val visualPrompt: String = "",
    @ColumnInfo(defaultValue = "''") val dialogue: String = "",
    @ColumnInfo(defaultValue = "''") val imagePath: String = "",
    @ColumnInfo(defaultValue = "''") val audioPath: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "provider_profiles")
data class ProviderProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val baseUrl: String,
    val model: String,
    @ColumnInfo(defaultValue = "''") val voice: String = "",
    val apiKeyEnc: String = "",
    val kind: String = "text",
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

package com.storyverse.ai.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<Project>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun listAll(): List<Project>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeById(id: Long): Flow<Project?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun getById(id: Long): Project?

    @Insert
    suspend fun insert(project: Project): Long

    @Update
    suspend fun update(project: Project)

    @Delete
    suspend fun delete(project: Project)

    @Query("UPDATE projects SET script = :script, updatedAt = :now WHERE id = :id")
    suspend fun updateScript(id: Long, script: String, now: Long)
}

@Dao
interface CharacterDao {
    @Query("SELECT * FROM characters WHERE projectId = :projectId ORDER BY createdAt ASC")
    fun observeForProject(projectId: Long): Flow<List<StoryCharacter>>

    @Query("SELECT * FROM characters WHERE projectId = :projectId ORDER BY createdAt ASC")
    suspend fun listForProject(projectId: Long): List<StoryCharacter>

    @Insert
    suspend fun insert(item: StoryCharacter): Long

    @Update
    suspend fun update(item: StoryCharacter)

    @Delete
    suspend fun delete(item: StoryCharacter)
}

@Dao
interface StoryNoteDao {
    @Query("SELECT * FROM story_notes WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeForProject(projectId: Long): Flow<List<StoryNote>>

    @Query("SELECT * FROM story_notes WHERE projectId = :projectId ORDER BY createdAt ASC")
    suspend fun listForProject(projectId: Long): List<StoryNote>

    @Insert
    suspend fun insert(item: StoryNote): Long

    @Delete
    suspend fun delete(item: StoryNote)
}

@Dao
interface SceneDao {
    @Query("SELECT * FROM scenes WHERE projectId = :projectId ORDER BY orderIndex ASC")
    fun observeForProject(projectId: Long): Flow<List<Scene>>

    @Query("SELECT * FROM scenes WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun listForProject(projectId: Long): List<Scene>

    @Query("SELECT * FROM scenes WHERE id = :id")
    suspend fun getById(id: Long): Scene?

    @Query("SELECT COALESCE(MAX(orderIndex), 0) FROM scenes WHERE projectId = :projectId")
    suspend fun maxOrder(projectId: Long): Int

    @Insert
    suspend fun insert(item: Scene): Long

    @Update
    suspend fun update(item: Scene)

    @Delete
    suspend fun delete(item: Scene)

    @Query("UPDATE scenes SET imagePath = '' WHERE imagePath = :path")
    suspend fun clearImagePath(path: String)

    @Query("UPDATE scenes SET audioPath = '' WHERE audioPath = :path")
    suspend fun clearAudioPath(path: String)
}

@Dao
interface ProviderDao {
    @Query("SELECT * FROM provider_profiles ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<ProviderProfile>>

    @Query("SELECT * FROM provider_profiles WHERE kind = :kind ORDER BY createdAt ASC")
    suspend fun listByKind(kind: String): List<ProviderProfile>

    @Query("SELECT * FROM provider_profiles WHERE id = :id")
    suspend fun getById(id: Long): ProviderProfile?

    @Query("SELECT * FROM provider_profiles WHERE kind = :kind AND isActive = 1 LIMIT 1")
    suspend fun getActive(kind: String): ProviderProfile?

    @Query("SELECT COUNT(*) FROM provider_profiles")
    suspend fun count(): Int

    @Query("UPDATE provider_profiles SET isActive = 0 WHERE kind = :kind")
    suspend fun clearActive(kind: String)

    @Query("UPDATE provider_profiles SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: Long)

    @Insert
    suspend fun insert(item: ProviderProfile): Long

    @Update
    suspend fun update(item: ProviderProfile)

    @Delete
    suspend fun delete(item: ProviderProfile)
}

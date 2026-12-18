package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.FlowchartDiagram
import com.example.model.FlowchartProject
import com.example.model.StarterDiagrams
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

@Entity(tableName = "flowchart_projects")
data class FlowchartProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val diagramJson: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Dao
interface FlowchartProjectDao {
    @Query("SELECT * FROM flowchart_projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<FlowchartProjectEntity>>

    @Query("SELECT * FROM flowchart_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): FlowchartProjectEntity?

    @Query("SELECT COUNT(*) FROM flowchart_projects")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: FlowchartProjectEntity)

    @Query("UPDATE flowchart_projects SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameProject(id: String, title: String, updatedAt: Long)

    @Query("DELETE FROM flowchart_projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Database(entities = [FlowchartProjectEntity::class], version = 1, exportSchema = false)
abstract class FlowchartDatabase : RoomDatabase() {
    abstract fun projectDao(): FlowchartProjectDao

    companion object {
        @Volatile
        private var INSTANCE: FlowchartDatabase? = null

        fun getInstance(context: Context): FlowchartDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FlowchartDatabase::class.java,
                    "flowchart_maker.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class FlowchartJsonSerializer {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val diagramAdapter = moshi.adapter(FlowchartDiagram::class.java)

    fun toJson(diagram: FlowchartDiagram): String = diagramAdapter.toJson(diagram)

    fun fromJson(json: String): FlowchartDiagram {
        return runCatching { diagramAdapter.fromJson(json) }.getOrNull() ?: FlowchartDiagram()
    }
}

class FlowchartRepository(
    private val dao: FlowchartProjectDao,
    private val serializer: FlowchartJsonSerializer = FlowchartJsonSerializer(),
) {
    val allProjects: Flow<List<FlowchartProject>> = dao.observeAllProjects().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun ensureStarterProject(): FlowchartProject {
        val existingCount = dao.getCount()
        if (existingCount == 0) {
            val now = System.currentTimeMillis()
            val starter = FlowchartProject(
                id = UUID.randomUUID().toString(),
                title = "Exam Pass Check (Example)",
                diagram = StarterDiagrams.createSampleExamCheckDiagram(),
                createdAt = now,
                updatedAt = now,
            )
            dao.upsertProject(starter.toEntity())
            return starter
        }
        val firstList = allProjects.first()
        return firstList.first()
    }

    suspend fun getProject(id: String): FlowchartProject? {
        return dao.getProjectById(id)?.toDomain()
    }

    suspend fun saveProject(project: FlowchartProject) {
        dao.upsertProject(project.toEntity())
    }

    suspend fun createProject(title: String, withStarterSample: Boolean): FlowchartProject {
        val now = System.currentTimeMillis()
        val diagram = if (withStarterSample) {
            StarterDiagrams.createSampleExamCheckDiagram()
        } else {
            StarterDiagrams.createBlankDiagram()
        }
        val project = FlowchartProject(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "Untitled Flowchart" },
            diagram = diagram,
            createdAt = now,
            updatedAt = now,
        )
        dao.upsertProject(project.toEntity())
        return project
    }

    suspend fun renameProject(id: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            dao.renameProject(id, clean, System.currentTimeMillis())
        }
    }

    suspend fun duplicateProject(source: FlowchartProject): FlowchartProject {
        val now = System.currentTimeMillis()
        val copy = FlowchartProject(
            id = UUID.randomUUID().toString(),
            title = "${source.title} (Copy)",
            diagram = source.diagram,
            createdAt = now,
            updatedAt = now,
        )
        dao.upsertProject(copy.toEntity())
        return copy
    }

    suspend fun deleteProject(id: String) {
        dao.deleteProjectById(id)
    }

    private fun FlowchartProjectEntity.toDomain(): FlowchartProject = FlowchartProject(
        id = id,
        title = title,
        diagram = serializer.fromJson(diagramJson),
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun FlowchartProject.toEntity(): FlowchartProjectEntity = FlowchartProjectEntity(
        id = id,
        title = title,
        diagramJson = serializer.toJson(diagram),
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "flowchart_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val LAST_PROJECT_ID = stringPreferencesKey("last_project_id")
    }

    val isDarkMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.IS_DARK_MODE] ?: false
    }

    val lastProjectId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_PROJECT_ID]
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_DARK_MODE] = enabled
        }
    }

    suspend fun setLastProjectId(projectId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_PROJECT_ID] = projectId
        }
    }
}

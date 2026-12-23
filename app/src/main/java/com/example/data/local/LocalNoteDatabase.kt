package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ConvertedNote
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Date
import java.util.UUID

@Entity(tableName = "local_notes")
data class LocalNoteEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subject: String,
    val noteType: String,
    val markdownContent: String,
    val sourceSummary: String,
    val pageCount: Long,
    val tokenEstimate: Long,
    val tagsSerialized: String,
    val activeChipsSerialized: String,
    val favorite: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(): ConvertedNote = ConvertedNote(
        id = id,
        userId = "local",
        title = title,
        subject = subject,
        noteType = noteType,
        markdownContent = markdownContent,
        sourceSummary = sourceSummary,
        pageCount = pageCount,
        tokenEstimate = tokenEstimate,
        tags = tagsSerialized.split("\u001F").filter { it.isNotBlank() },
        activeChips = activeChipsSerialized.split("\u001F").filter { it.isNotBlank() },
        favorite = favorite,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Dao
interface LocalNoteDao {
    @Query("SELECT * FROM local_notes ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<LocalNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: LocalNoteEntity)

    @Query("UPDATE local_notes SET title = :title, subject = :subject, noteType = :noteType, markdownContent = :markdownContent, tagsSerialized = :tagsSerialized, activeChipsSerialized = :activeChipsSerialized, tokenEstimate = :tokenEstimate, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateContent(
        id: String,
        title: String,
        subject: String,
        noteType: String,
        markdownContent: String,
        tagsSerialized: String,
        activeChipsSerialized: String,
        tokenEstimate: Long,
        updatedAtMillis: Long
    )

    @Query("UPDATE local_notes SET favorite = :favorite, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateFavorite(id: String, favorite: Boolean, updatedAtMillis: Long)

    @Query("DELETE FROM local_notes WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [LocalNoteEntity::class], version = 1, exportSchema = false)
abstract class PapyrionDatabase : RoomDatabase() {
    abstract fun localNoteDao(): LocalNoteDao

    companion object {
        @Volatile
        private var INSTANCE: PapyrionDatabase? = null

        fun getInstance(context: Context): PapyrionDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PapyrionDatabase::class.java,
                    "papyrion_local_notes.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class LocalNoteRepository(private val dao: LocalNoteDao) {
    private companion object {
        const val MAX_LOCAL_MARKDOWN_CHARS = 500_000
        const val MAX_LOCAL_PAGE_COUNT = 500L
        const val MAX_LOCAL_TOKEN_ESTIMATE = 500_000L
    }

    fun observeNotes(): Flow<List<ConvertedNote>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun createNote(
        title: String,
        subject: String,
        noteType: String,
        markdownContent: String,
        sourceSummary: String,
        pageCount: Long,
        tokenEstimate: Long,
        tags: List<String>,
        activeChips: List<String>
    ): Result<String> = runCatching {
        val id = "local_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        dao.upsert(
            LocalNoteEntity(
                id = id,
                title = title.trim().take(160),
                subject = subject.trim().take(80),
                noteType = noteType.trim().ifBlank { "lecture" }.take(40),
                markdownContent = markdownContent.trim().take(MAX_LOCAL_MARKDOWN_CHARS),
                sourceSummary = sourceSummary.trim().take(500),
                pageCount = pageCount.coerceIn(0L, MAX_LOCAL_PAGE_COUNT),
                tokenEstimate = tokenEstimate.coerceIn(0L, MAX_LOCAL_TOKEN_ESTIMATE),
                tagsSerialized = tags.distinct().take(10).joinToString("\u001F"),
                activeChipsSerialized = activeChips.distinct().take(10).joinToString("\u001F"),
                favorite = false,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )
        id
    }

    suspend fun updateNote(
        noteId: String,
        title: String,
        subject: String,
        noteType: String,
        markdownContent: String,
        tags: List<String>,
        activeChips: List<String>,
        tokenEstimate: Long
    ): Result<Unit> = runCatching {
        dao.updateContent(
            id = noteId,
            title = title.trim().take(160),
            subject = subject.trim().take(80),
            noteType = noteType.trim().ifBlank { "lecture" }.take(40),
            markdownContent = markdownContent.trim().take(MAX_LOCAL_MARKDOWN_CHARS),
            tagsSerialized = tags.distinct().take(10).joinToString("\u001F"),
            activeChipsSerialized = activeChips.distinct().take(10).joinToString("\u001F"),
            tokenEstimate = tokenEstimate.coerceIn(0L, MAX_LOCAL_TOKEN_ESTIMATE),
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    suspend fun toggleFavorite(noteId: String, favorite: Boolean): Result<Unit> = runCatching {
        dao.updateFavorite(noteId, favorite, System.currentTimeMillis())
    }

    suspend fun deleteNote(noteId: String): Result<Unit> = runCatching {
        dao.deleteById(noteId)
    }
}

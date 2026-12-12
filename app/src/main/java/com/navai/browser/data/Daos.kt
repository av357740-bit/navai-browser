package com.navai.browser.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.navai.browser.plugins.UserscriptEntity
import com.navai.browser.recipes.FormRecipeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE isPrivate = 0 ORDER BY createdAt DESC")
    fun observePublic(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE isPrivate = 1 ORDER BY createdAt DESC")
    fun observePrivate(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    fun observeIsBookmarked(url: String): Flow<Boolean>

    @Query("SELECT * FROM bookmarks WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BookmarkEntity): Long

    @Update
    suspend fun update(item: BookmarkEntity)

    @Delete
    suspend fun delete(item: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM bookmarks WHERE isPrivate = 0")
    suspend fun clearPublic()

    @Query("DELETE FROM bookmarks WHERE isPrivate = 1")
    suspend fun clearPrivate()
}

@Dao
interface SpeedDialDao {
    @Query("SELECT * FROM speed_dial ORDER BY position ASC, id ASC")
    fun observeAll(): Flow<List<SpeedDialEntity>>

    @Query("SELECT COUNT(*) FROM speed_dial")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SpeedDialEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SpeedDialEntity): Long

    @Update
    suspend fun update(item: SpeedDialEntity)

    @Delete
    suspend fun delete(item: SpeedDialEntity)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT 500")
    fun observeRecent(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' ORDER BY visitedAt DESC LIMIT 200")
    fun search(query: String): Flow<List<HistoryEntity>>

    @Insert
    suspend fun insert(item: HistoryEntity): Long

    @Delete
    suspend fun delete(item: HistoryEntity)

    @Query("DELETE FROM history WHERE visitedAt >= :cutoffMillis")
    suspend fun deleteSince(cutoffMillis: Long)

    @Query("DELETE FROM history")
    suspend fun clearAll()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE isPrivate = 0 ORDER BY createdAt DESC")
    fun observePublic(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE isPrivate = 1 ORDER BY createdAt DESC")
    fun observePrivate(): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DownloadEntity): Long

    @Query("UPDATE downloads SET status = :status WHERE systemDownloadId = :systemId")
    suspend fun updateStatus(systemId: Long, status: String)

    @Delete
    suspend fun delete(item: DownloadEntity)

    @Query("DELETE FROM downloads WHERE isPrivate = 0")
    suspend fun clearPublic()

    @Query("DELETE FROM downloads WHERE isPrivate = 1")
    suspend fun clearPrivate()

    @Query("DELETE FROM downloads")
    suspend fun clearAll()
}

@Dao
interface SavedPageDao {
    @Query("SELECT * FROM saved_pages ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<SavedPageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SavedPageEntity): Long

    @Delete
    suspend fun delete(item: SavedPageEntity)
}

@Dao
interface UserscriptDao {
    @Query("SELECT * FROM userscripts ORDER BY isBuiltIn DESC, createdAt DESC")
    fun observeAll(): Flow<List<UserscriptEntity>>

    @Query("SELECT * FROM userscripts WHERE enabled = 1 ORDER BY id ASC")
    fun observeEnabled(): Flow<List<UserscriptEntity>>

    @Query("SELECT COUNT(*) FROM userscripts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<UserscriptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: UserscriptEntity): Long

    @Update
    suspend fun update(item: UserscriptEntity)

    @Delete
    suspend fun delete(item: UserscriptEntity)
}

@Dao
interface FormRecipeDao {
    @Query("SELECT * FROM form_recipes ORDER BY lastUsedAtMillis DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<FormRecipeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FormRecipeEntity): Long

    @Query("UPDATE form_recipes SET lastUsedAtMillis = :timestamp WHERE id = :id")
    suspend fun markUsed(id: Long, timestamp: Long)

    @Delete
    suspend fun delete(item: FormRecipeEntity)
}

package app.marlboroadvance.mpvex.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.marlboroadvance.mpvex.database.entities.SavedStreamEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedStreamDao {
  @Query("SELECT * FROM saved_streams ORDER BY addedAt DESC")
  fun observeAll(): Flow<List<SavedStreamEntity>>

  /** Saving a URL that's already saved replaces it (one row per URL). */
  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(stream: SavedStreamEntity): Long

  /** Editing a link into one that's already saved replaces the other row. */
  @Update(onConflict = OnConflictStrategy.REPLACE)
  suspend fun update(stream: SavedStreamEntity)

  @Delete
  suspend fun delete(stream: SavedStreamEntity)
}

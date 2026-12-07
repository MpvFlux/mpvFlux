package app.marlboroadvance.mpvex.database.entities

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A stream link the user saved in the Network tab. One row per URL. */
@Immutable
@Entity(
  tableName = "saved_streams",
  indices = [Index(value = ["url"], unique = true)],
)
data class SavedStreamEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val url: String,
  val addedAt: Long,
)

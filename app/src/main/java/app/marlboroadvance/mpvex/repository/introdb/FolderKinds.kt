package app.marlboroadvance.mpvex.repository.introdb

import java.io.File

/** Folders that collect all sorts of videos, so their names say nothing about the show. */
private val GENERAL_NAMES = setOf(
  "download", "downloads", "movies", "video", "videos", "anime", "tv", "tv shows", "shows", "series",
  "telegram", "telegram video", "telegram documents", "bluetooth", "quick share", "nearby share", "shareit", "xender",
)

/** Folders of the user's own clips and what chat and social apps save. */
private val PERSONAL_NAMES = setOf(
  "dcim", "camera", "screenshots", "screenrecorder", "screen recorder", "screenrecord", "screen recordings",
  "instagram", "facebook", "messenger", "snapchat", "tiktok", "twitter", "viber", "signal",
)

/** True inside such a folder at any depth: "WhatsApp Video/Sent" is as personal as its parent. */
internal fun isPersonalFolder(path: String): Boolean =
  path.split('/').any { name ->
    val lower = name.lowercase()
    lower in PERSONAL_NAMES || lower.startsWith("whatsapp") || lower.startsWith("com.whatsapp")
  }

/** Only the folder itself counts: "Download/Naruto" still names a show. */
internal fun isGeneralFolder(path: String): Boolean {
  val folder = File(path)
  // The top of internal storage or an SD card.
  val isStorageRoot = folder.parent == "/storage" || folder.parent == "/storage/emulated"
  return isStorageRoot || folder.name.lowercase() in GENERAL_NAMES
}

/** Whether linking the folder at [path] to one show makes sense. */
fun canLinkFolder(path: String): Boolean = !isPersonalFolder(path) && !isGeneralFolder(path)

/** Whether linking the video at [path] makes sense. A general folder can hold an episode; a personal one doesn't. */
fun canLinkVideo(path: String): Boolean = !isPersonalFolder(File(path).parent.orEmpty())

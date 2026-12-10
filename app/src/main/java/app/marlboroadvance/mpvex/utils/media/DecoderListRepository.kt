package app.marlboroadvance.mpvex.utils.media

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import app.marlboroadvance.mpvex.BuildConfig
import app.marlboroadvance.mpvex.ui.player.MpvSession
import `is`.xyz.mpv.MPVLib
import `is`.xyz.mpv.MPVNode
import `is`.xyz.mpv.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/** One entry of mpv's `decoder-list`: an FFmpeg decoder compiled into this build. */
@Immutable
@Serializable
data class DecoderEntry(
  /** FFmpeg codec name, e.g. "hevc". */
  val codec: String,
  /** Decoder implementation, e.g. "hevc" or "hevc_mediacodec". */
  val driver: String,
  val description: String,
)

/**
 * The video and audio decoders compiled into the bundled mpv/FFmpeg, as mpv reports them.
 *
 * The list only changes with the app, so it is read once and cached on disk. It comes from
 * the player's mpv instance when one is running, otherwise from a short-lived one.
 */
object DecoderListRepository {
  private const val TAG = "DecoderList"
  private const val CACHE_FILE = "decoder-list.json"
  private const val QUERY_TIMEOUT_SECONDS = 10L

  @Serializable
  private data class Cache(val key: String, val entries: List<DecoderEntry>)

  @Volatile private var memory: List<DecoderEntry>? = null

  /** The decoder list in mpv's order (video first, then audio), or null if it can't be read. */
  suspend fun load(context: Context): List<DecoderEntry>? {
    val appContext = context.applicationContext
    memory?.let { return it }
    withContext(Dispatchers.IO) { readCache(appContext) }?.let { return it }

    // MpvSession must be asked from the main thread, so it can't race a player starting up.
    val query = withContext(Dispatchers.Main.immediate) { query(appContext) } ?: return null
    return withContext(Dispatchers.IO) {
      runCatching { query.get(QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS) }
        .onFailure { e -> Log.e(TAG, "Could not read decoder-list", e) }
        .getOrNull()
        ?.ifEmpty { null }
    }
  }

  /**
   * Caches the list from the player's freshly created mpv instance, so [load] rarely needs
   * a temporary one. Main thread only.
   */
  fun cacheFromPlayer(context: Context) {
    query(context.applicationContext)
  }

  private fun query(context: Context): Future<List<DecoderEntry>>? =
    MpvSession.submitQuery { hasPlayer ->
      readCache(context) ?: run {
        val entries = if (hasPlayer) readFromMpv() else readFromTemporaryInstance(context)
        if (entries.isNotEmpty()) writeCache(context, entries)
        entries
      }
    }

  /** Only call from [MpvSession.submitQuery] when no player instance exists. */
  private fun readFromTemporaryInstance(context: Context): List<DecoderEntry> {
    MPVLib.create(context)
    MPVLib.setOptionString("vo", "null")
    MPVLib.setOptionString("ao", "null")
    MPVLib.setOptionString("load-scripts", "no")
    MPVLib.init()
    return try {
      readFromMpv()
    } finally {
      MPVLib.destroy()
    }
  }

  private fun readFromMpv(): List<DecoderEntry> {
    val node: MPVNode? = MPVLib.getPropertyNode("decoder-list")
    return node?.asArray().orEmpty().mapNotNull { item ->
      val codec = item.get("codec")?.asString() ?: return@mapNotNull null
      val driver = item.get("driver")?.asString() ?: return@mapNotNull null
      DecoderEntry(codec, driver, item.get("description")?.asString().orEmpty())
    }
  }

  private fun cacheKey(): String =
    "${BuildConfig.VERSION_CODE}|${Utils.VERSIONS.mpv}|${Utils.VERSIONS.ffmpeg}"

  private fun readCache(context: Context): List<DecoderEntry>? =
    runCatching {
      // A missing file throws and is treated like a stale cache.
      Json.decodeFromString<Cache>(File(context.filesDir, CACHE_FILE).readText())
        .takeIf { it.key == cacheKey() && it.entries.isNotEmpty() }
        ?.entries
        ?.also { memory = it }
    }.getOrNull()

  private fun writeCache(context: Context, entries: List<DecoderEntry>) {
    memory = entries
    if (BuildConfig.DEBUG) {
      Log.d(TAG, "decoder-list: ${entries.size} entries")
      entries.forEach { Log.d(TAG, "${it.codec} | ${it.driver} | ${it.description}") }
    }
    runCatching {
      File(context.filesDir, CACHE_FILE).writeText(Json.encodeToString(Cache(cacheKey(), entries)))
    }.onFailure { e -> Log.w(TAG, "Could not cache decoder-list", e) }
  }
}

package app.marlboroadvance.mpvex.repository.introdb

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** A show found on TVmaze. [imdbId] is what TheIntroDB looks episodes up by. */
@Serializable
data class TvShowMatch(
  val name: String,
  val year: String?,
  val imdbId: String,
)

/** One stretch to skip. A missing start means the beginning, a missing end the end of the video. */
@Serializable
data class IntroDbSegment(
  @SerialName("start_ms") val startMs: Long? = null,
  @SerialName("end_ms") val endMs: Long? = null,
) {
  val isValid: Boolean
    get() = (startMs != null || endMs != null) && (startMs ?: 0) >= 0 &&
      (endMs == null || endMs > (startMs ?: 0))
}

/** Times for one episode. An empty list means TheIntroDB has nothing to skip there. */
@Serializable
data class IntroDbSegments(
  val intro: List<IntroDbSegment> = emptyList(),
  val credits: List<IntroDbSegment> = emptyList(),
)

@Serializable
private data class TvMazeHit(val show: TvMazeShow)

@Serializable
private data class TvMazeShow(
  val name: String,
  val premiered: String? = null,
  val externals: TvMazeExternals? = null,
)

@Serializable
private data class TvMazeExternals(val imdb: String? = null)

/**
 * Online skip times: the user picks a show from TVmaze (data licensed CC BY-SA, so the UI
 * that shows it must credit TVmaze), then TheIntroDB is asked for an episode's times.
 * Neither service needs a key for reading. Only the search text, the IMDb id and the
 * season/episode numbers are sent.
 */
class IntroDbRepository(
  client: OkHttpClient,
  private val json: Json,
) {
  // These lookups are optional extras, so they give up much sooner than the shared client.
  private val client = client.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build()

  // Answers are kept until the app closes, including "nothing found". Errors are not kept.
  private val segmentCache = ConcurrentHashMap<String, IntroDbSegments>()

  /** Shows matching [query], best first. Shows without an IMDb id are left out. */
  suspend fun searchShows(query: String): Result<List<TvShowMatch>> = request {
    val url = "https://api.tvmaze.com/search/shows".toHttpUrl().newBuilder()
      .addQueryParameter("q", query.trim())
      .build()
    json.decodeFromString<List<TvMazeHit>>(get(url)!!).mapNotNull { (show) ->
      val imdbId = show.externals?.imdb?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      TvShowMatch(name = show.name, year = show.premiered?.take(4), imdbId = imdbId)
    }
  }

  suspend fun segments(imdbId: String, season: Int, episode: Int): Result<IntroDbSegments> = request {
    val key = "$imdbId/$season/$episode"
    segmentCache[key] ?: run {
      val url = "https://api.theintrodb.org/v4/media".toHttpUrl().newBuilder()
        .addQueryParameter("imdb_id", imdbId)
        .addQueryParameter("season", season.toString())
        .addQueryParameter("episode", episode.toString())
        .build()
      // 404 is how TheIntroDB says it has nothing for this episode.
      val body = get(url, emptyOn404 = true)
      val answer = body?.let { json.decodeFromString<IntroDbSegments>(it) } ?: IntroDbSegments()
      IntroDbSegments(
        intro = answer.intro.filter { it.isValid },
        credits = answer.credits.filter { it.isValid },
      ).also { segmentCache[key] = it }
    }
  }

  /** The response body, or null for a 404 when [emptyOn404] is set. */
  private fun get(url: HttpUrl, emptyOn404: Boolean = false): String? {
    val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
    return client.newCall(request).execute().use { response ->
      if (emptyOn404 && response.code == 404) return@use null
      if (!response.isSuccessful) throw IOException("${url.host} answered ${response.code}")
      response.body.string()
    }
  }

  private suspend fun <T> request(block: () -> T): Result<T> = withContext(Dispatchers.IO) {
    try {
      Result.success(block())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private companion object {
    const val TIMEOUT_SECONDS = 6L
    const val USER_AGENT = "mpvFlux/1.0"
  }
}

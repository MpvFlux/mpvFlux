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
import java.text.Normalizer
import java.time.LocalDate
import java.time.temporal.ChronoUnit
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

/** Where the later parts of split anime seasons start, from res/raw/anime_parts.json. */
@Serializable
private data class SeasonParts(val parts: Map<String, List<Int>>)

@Serializable
private data class TvMazeHit(val show: TvMazeShow)

@Serializable
private data class TvMazeShow(
  val id: Int,
  val name: String,
  val premiered: String? = null,
  val externals: TvMazeExternals? = null,
)

@Serializable
private data class TvMazeExternals(val imdb: String? = null)

@Serializable
private data class TvMazeAlias(val name: String)

@Serializable
private data class TvMazeEpisode(
  val season: Int,
  val number: Int? = null,
  val airdate: String? = null,
)

private fun TvMazeShow.toMatch(): TvShowMatch? {
  val imdbId = externals?.imdb?.takeIf { it.isNotBlank() } ?: return null
  return TvShowMatch(name = name, year = premiered?.take(4), imdbId = imdbId)
}

/**
 * A dash standing on its own or opening a word: "Title - Subtitle". TVmaze finds nothing for a
 * search with one, while the dash inside "Spider-Man" is fine.
 */
private val LOOSE_DASH = Regex("""(?<!\S)[-–—]+|[-–—]+(?!\S)""")

/** Leaves only letters and digits, so punctuation and spacing don't decide whether names match. */
private fun comparable(name: String): String =
  Normalizer.normalize(name.replace('×', 'x').replace("&", "and"), Normalizer.Form.NFKD)
    .lowercase()
    .filter(Char::isLetterOrDigit)

/**
 * Online skip times: a show is found on TVmaze, by its exact name or by the user (data licensed
 * CC BY-SA, so the UI that shows it must credit TVmaze), then TheIntroDB is asked for an episode's times.
 * Neither service needs a key for reading. Only the show name, the IMDb id and the
 * season/episode numbers are sent.
 */
class IntroDbRepository(
  client: OkHttpClient,
  private val json: Json,
  private val readSeasonParts: () -> String,
) {
  // These lookups are optional extras, so they give up much sooner than the shared client.
  private val client = client.newBuilder().callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).build()

  // Answers are kept until the app closes, including "nothing found". Errors are not kept.
  private val segmentCache = ConcurrentHashMap<String, IntroDbSegments>()

  private val seasonParts by lazy { json.decodeFromString<SeasonParts>(readSeasonParts()).parts }
  private val partStartCache = ConcurrentHashMap<String, List<Int>>()

  // Names that matched no show, so a folder of such files asks once.
  private val unmatchedNames = ConcurrentHashMap.newKeySet<String>()

  /** Shows matching [query], best first. Shows without an IMDb id are left out. */
  suspend fun searchShows(query: String): Result<List<TvShowMatch>> = request {
    search(query).mapNotNull { it.toMatch() }
  }

  /**
   * The one show called exactly [showName], by its main name or another it goes by. Null when
   * there is none, or when several share the name and the year doesn't settle it.
   */
  internal suspend fun findShow(showName: ShowName): Result<TvShowMatch?> = request {
    val wanted = comparable(showName.name)
    val key = "$wanted/${showName.year}"
    if (wanted.isEmpty() || key in unmatchedNames) return@request null

    val hits = search(showName.name)
    val named = hits.filter { comparable(it.name) == wanted }.ifEmpty {
      hits.take(MAX_ALIAS_LOOKUPS).filter { show -> aliases(show.id).any { comparable(it) == wanted } }
    }
    val candidates =
      if (showName.year == null) named else named.filter { it.premiered?.take(4) == showName.year }
    candidates.singleOrNull()?.toMatch().also { if (it == null) unmatchedNames += key }
  }

  /**
   * [number] counted through the whole season, the way TheIntroDB does it. Null when the file
   * names a part of the season and nothing says where that part starts.
   */
  internal suspend fun wholeSeasonNumber(imdbId: String, number: EpisodeNumber): Result<EpisodeNumber?> = request {
    val part = number.part ?: return@request number
    val key = "$imdbId/${number.season}"
    val starts = seasonParts[key] ?: partStartCache.getOrPut(key) { partStartsFromAirDates(imdbId, number.season) }
    starts.getOrNull(part - 2)?.let(number::inSeason)
  }

  /** Parts air months apart. Shorter runs are delays rather than parts, so nothing after one counts. */
  private fun partStartsFromAirDates(imdbId: String, season: Int): List<Int> {
    val lookup = "https://api.tvmaze.com/lookup/shows".toHttpUrl().newBuilder()
      .addQueryParameter("imdb", imdbId)
      .build()
    val show = json.decodeFromString<TvMazeShow>(get(lookup, emptyOn404 = true) ?: return emptyList())
    val url = "https://api.tvmaze.com/shows/${show.id}/episodes".toHttpUrl()
    val aired = json.decodeFromString<List<TvMazeEpisode>>(get(url)!!)
      .filter { it.season == season && it.number != null && !it.airdate.isNullOrBlank() }
      .sortedBy { it.number }

    val starts = mutableListOf<Int>()
    for ((last, next) in aired.zipWithNext()) {
      val gap = ChronoUnit.DAYS.between(LocalDate.parse(last.airdate), LocalDate.parse(next.airdate))
      if (gap >= MIN_PART_GAP_DAYS) starts += last.number!!
    }
    var previous = 0
    return starts.takeWhile { start -> (start - previous >= MIN_PART_EPISODES).also { previous = start } }
  }

  private fun search(query: String): List<TvMazeShow> {
    val url = "https://api.tvmaze.com/search/shows".toHttpUrl().newBuilder()
      .addQueryParameter("q", query.replace(LOOSE_DASH, " ").trim())
      .build()
    return json.decodeFromString<List<TvMazeHit>>(get(url)!!).map { it.show }
  }

  private fun aliases(showId: Int): List<String> =
    json.decodeFromString<List<TvMazeAlias>>(get("https://api.tvmaze.com/shows/$showId/akas".toHttpUrl())!!)
      .map { it.name }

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
    const val MAX_ALIAS_LOOKUPS = 3
    const val MIN_PART_GAP_DAYS = 35L
    const val MIN_PART_EPISODES = 10
    const val USER_AGENT = "mpvFlux/1.0"
  }
}

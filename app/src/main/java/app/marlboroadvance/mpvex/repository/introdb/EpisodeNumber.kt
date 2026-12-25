package app.marlboroadvance.mpvex.repository.introdb

import app.marlboroadvance.mpvex.utils.media.MediaInfoParser
import java.io.File

/** Folder names like "Season 2" or "S02" give the season and say nothing about the show. */
internal val SEASON_FOLDER = Regex("""(?i)^(?:season|s)[\s._-]*(\d{1,2})$""")

/** "S02E05" or "2x05". The lookarounds keep resolutions such as 1920x1080 out. */
private val EXPLICIT_NUMBER =
  Regex("""(?i)(?<![a-z0-9])(?:s(\d{1,2})[\s._-]*e(\d{1,4})|(\d{1,2})x(\d{2,3}))(?!\d)""")

/** "Title S2 - 05", the usual way fansub releases name a later season. "Ocean's 11" is not one. */
private val SEASON_DASH_NUMBER =
  Regex("""(?i)(?<![a-z0-9'’])s(\d{1,2})\s*-\s*(\d{1,4})(?![a-z0-9])""")

/** A season named inside a longer name: "Title Season 2", "Title S2", "Title 2nd Season". */
private val SEASON_IN_NAME =
  Regex("""(?i)(?<![a-z0-9'’])(?:(?:season|s)[\s._-]*(\d{1,2})|(\d{1,2})(?:st|nd|rd|th)[\s._-]+season)(?![a-z0-9])""")

private fun seasonIn(name: String): Int? =
  SEASON_IN_NAME.find(name)?.destructured?.let { (season, ordinal) -> season.ifEmpty { ordinal }.toInt() }

/** A name that is just a number, or starts with one: "05", "05 - Title". */
private val LEADING_NUMBER = Regex("""^(\d{1,3})(?:$|[\s._-])""")

internal data class EpisodeNumber(val season: Int, val episode: Int) {
  companion object {
    /** Which episode [fileName] is, or null when its name doesn't say. The extension may be missing. */
    fun from(fileName: String, folderName: String): EpisodeNumber? {
      EXPLICIT_NUMBER.find(fileName)?.let { match ->
        val (s, e, altS, altE) = match.destructured
        return of(s.ifEmpty { altS }.toInt(), e.ifEmpty { altE }.toInt())
      }

      SEASON_DASH_NUMBER.find(fileName)?.destructured?.let { (season, episode) ->
        return of(season.toInt(), episode.toInt())
      }

      val parsed = MediaInfoParser.parse(fileName)
      val episode = parsed.episode
        ?: LEADING_NUMBER.find(fileName)?.groupValues?.get(1)?.toInt()
        ?: return null
      // The parser assumes season 1 when the name has none, so it is asked last.
      return of(seasonIn(fileName) ?: seasonIn(folderName) ?: parsed.season ?: 1, episode)
    }

    // Season 0 is specials, which file names do not reliably mark.
    private fun of(season: Int, episode: Int): EpisodeNumber? =
      if (season >= 1 && episode >= 1) EpisodeNumber(season, episode) else null
  }
}

/** What to search for when linking the folder at [path]: a "Season 2" folder defers to its parent. */
fun showNameFromFolder(path: String): String {
  val folder = File(path)
  val name = if (SEASON_FOLDER.matches(folder.name)) folder.parentFile?.name ?: folder.name else folder.name
  return withoutSeason(name)
}

/** What to search for when linking one video, falling back to its folder's name. */
fun showNameFromVideo(fileName: String, folderPath: String): String =
  withoutSeason(MediaInfoParser.parse(fileName).title).ifBlank { showNameFromFolder(folderPath) }

// TVmaze lists a show once, so "Title S2" or "Title 2nd Season" would find nothing.
private fun withoutSeason(name: String): String =
  name.replace(SEASON_IN_NAME, " ").replace(Regex("""\s+"""), " ").trim(' ', '-', '.', '_')
    .ifBlank { name }

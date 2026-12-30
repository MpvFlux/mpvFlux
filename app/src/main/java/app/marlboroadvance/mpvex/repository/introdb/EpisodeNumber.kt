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

/** One part of a season released in pieces: "Part 2", "Part II", "Cour 2", "2nd Cour". */
private val PART_IN_NAME =
  Regex("""(?i)(?<![a-z0-9'’])(?:(?:part|pt|cour)[\s._]*(\d|i{1,3}|iv)|(\d)(?:st|nd|rd|th)[\s._-]+(?:part|cour))(?![a-z0-9])""")

private fun partIn(name: String): Int? =
  PART_IN_NAME.find(name)?.destructured?.let { (part, ordinal) ->
    when (val value = part.ifEmpty { ordinal }.lowercase()) {
      "i" -> 1
      "ii" -> 2
      "iii" -> 3
      "iv" -> 4
      else -> value.toInt()
    }
  }

/** A name that is just a number, or starts with one: "05", "05 - Title". */
private val LEADING_NUMBER = Regex("""^(\d{1,3})(?:$|[\s._-])""")

/** Where the episode is given without a season: "Title - 05", "Title EP05", "Title Episode 5". */
private val PLAIN_NUMBER = Regex("""(?i)\s-\s+\d{1,4}(?!\d)|\bep(?:isode)?[\s._]*\d{1,4}\b""")

private val BRACKETS = Regex("""\[.*?]|\(.*?\)|【.*?】|（.*?）""")

private val YEAR = Regex("""(?<!\d)(?:19|20)\d{2}(?!\d)""")

/**
 * [part] is set when the name counts episodes from the start of one part of a season, such as
 * "Season 2 Part 2 - 01". [exact] means the name gave season and episode together ("S02E13"),
 * which usually counts through the whole season.
 */
internal data class EpisodeNumber(
  val season: Int,
  val episode: Int,
  val part: Int? = null,
  val exact: Boolean = false,
) {
  /** The number within the whole season, given that [part] starts after [offset] episodes. */
  fun inSeason(offset: Int): EpisodeNumber =
    if (exact && episode > offset) copy(part = null) else copy(episode = episode + offset, part = null)

  companion object {
    /** Which episode [fileName] is, or null when its name doesn't say. The extension may be missing. */
    fun from(fileName: String, folderName: String): EpisodeNumber? {
      // "Part 2" after the number belongs to the episode's own title, so only the text before counts.
      EXPLICIT_NUMBER.find(fileName)?.let { match ->
        val (s, e, altS, altE) = match.destructured
        return of(
          season = s.ifEmpty { altS }.toInt(),
          episode = e.ifEmpty { altE }.toInt(),
          part = partIn(fileName.substring(0, match.range.first)),
          exact = true,
        )
      }

      SEASON_DASH_NUMBER.find(fileName)?.let { match ->
        val (season, episode) = match.destructured
        val part = partIn(fileName.substring(0, match.range.first)) ?: partIn(folderName)
        return of(season.toInt(), episode.toInt(), part)
      }

      val parsed = MediaInfoParser.parse(fileName)
      val leading = LEADING_NUMBER.find(fileName)?.groupValues?.get(1)?.toInt()
      val episode = parsed.episode ?: leading ?: return null
      val numberAt = PLAIN_NUMBER.find(fileName)?.range?.first ?: if (leading != null) 0 else fileName.length
      val part = partIn(fileName.substring(0, numberAt)) ?: partIn(folderName)
      // The parser assumes season 1 when the name has none, so it is asked last.
      return of(seasonIn(fileName) ?: seasonIn(folderName) ?: parsed.season ?: 1, episode, part)
    }

    // Season 0 is specials, which file names do not reliably mark.
    private fun of(season: Int, episode: Int, part: Int? = null, exact: Boolean = false): EpisodeNumber? =
      if (season >= 1 && episode >= 1) EpisodeNumber(season, episode, part?.takeIf { it > 1 }, exact) else null
  }
}

/** A show's name as a file or folder gives it, with the year when there is one. */
internal data class ShowName(val name: String, val year: String?) {
  /** What its match is saved under. */
  val key: String get() = if (year == null) name.lowercase() else "${name.lowercase()} ($year)"
}

/**
 * The show [fileName] names, for finding it without asking the user. Files named by number alone
 * use their folder. Null when neither names a show.
 */
internal fun showNameForMatching(fileName: String, folderPath: String): ShowName? {
  val nameEnd = listOfNotNull(
    EXPLICIT_NUMBER.find(fileName),
    SEASON_DASH_NUMBER.find(fileName),
    PLAIN_NUMBER.find(fileName),
  ).minOfOrNull { it.range.first }

  val text = when {
    nameEnd != null && nameEnd > 0 && fileName.substring(0, nameEnd).any(Char::isLetter) ->
      fileName.substring(0, nameEnd)
    else -> showFolder(folderPath).takeUnless(::isGeneralFolder)?.let { File(it).name } ?: return null
  }
  val year = YEAR.findAll(text).lastOrNull()?.takeIf { it.range.first > 0 }?.value
  val name = text.replace(BRACKETS, " ").replace('_', ' ').replace('.', ' ')
    .let { if (year == null) it else it.trim().removeSuffix(year) }
    .let(::withoutSeason)
  return if (name.any(Char::isLetterOrDigit)) ShowName(name, year) else null
}

/** The folder named after the show: a "Season 2" or "Season 2 Part 2" folder defers to its parent. */
private fun showFolder(path: String): String {
  val folder = File(path)
  val name = folder.name.replace(PART_IN_NAME, " ").trim(' ', '-', '.', '_')
  return if (name.isEmpty() || SEASON_FOLDER.matches(name)) folder.parent ?: path else path
}

/** What to search for when linking the folder at [path]. */
fun showNameFromFolder(path: String): String = withoutSeason(File(showFolder(path)).name)

/** What to search for when linking one video, falling back to its folder's name. */
fun showNameFromVideo(fileName: String, folderPath: String): String =
  withoutSeason(MediaInfoParser.parse(fileName).title).ifBlank { showNameFromFolder(folderPath) }

// TVmaze lists a show once, so "Title S2" or "Title 2nd Season Part 2" would find nothing.
private fun withoutSeason(name: String): String =
  name.replace(PART_IN_NAME, " ").replace(SEASON_IN_NAME, " ").replace(Regex("""\s+"""), " ")
    .trim(' ', '-', '.', '_')
    .ifBlank { name }

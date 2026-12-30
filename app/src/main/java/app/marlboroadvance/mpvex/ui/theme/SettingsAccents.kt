package app.marlboroadvance.mpvex.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import app.marlboroadvance.mpvex.R

/** Shape of the icon badges in Settings. Stored by name, so only append new entries. */
enum class BadgeShape(
  @StringRes val titleRes: Int,
  val shape: Shape,
) {
  Circle(R.string.pref_appearance_badge_shape_circle, CircleShape),
  Squircle(R.string.pref_appearance_badge_shape_squircle, RoundedCornerShape(percent = 30)),
}

/** The badge shape the user picked, provided by [MpvexTheme]. */
val LocalBadgeShape = staticCompositionLocalOf<Shape> { CircleShape }

/** Which of the theme's color families a badge uses. */
enum class AccentTone { Primary, Secondary, Tertiary, Neutral }

/** Badge color of each settings category: one color family per group on the settings home. */
enum class SettingsAccent(val tone: AccentTone) {
  Appearance(AccentTone.Primary),
  Layout(AccentTone.Primary),
  Player(AccentTone.Secondary),
  Gestures(AccentTone.Secondary),
  Decoder(AccentTone.Secondary),
  Audio(AccentTone.Secondary),
  Subtitles(AccentTone.Secondary),
  Library(AccentTone.Tertiary),
  Folders(AccentTone.Tertiary),
  Storage(AccentTone.Neutral),
  Advanced(AccentTone.Neutral),
  Updates(AccentTone.Neutral),
  About(AccentTone.Neutral),
}

data class AccentColors(
  val container: Color,
  val onContainer: Color,
)

/** Badge colors for [accent]. [emphasized] gives the solid pair, for a badge that needs attention. */
@Composable
fun settingsAccentColors(
  accent: SettingsAccent,
  emphasized: Boolean = false,
): AccentColors {
  val scheme = MaterialTheme.colorScheme
  return when (accent.tone) {
    AccentTone.Primary ->
      if (emphasized) AccentColors(scheme.primary, scheme.onPrimary)
      else AccentColors(scheme.primaryContainer, scheme.onPrimaryContainer)
    AccentTone.Secondary ->
      if (emphasized) AccentColors(scheme.secondary, scheme.onSecondary)
      else AccentColors(scheme.secondaryContainer, scheme.onSecondaryContainer)
    AccentTone.Tertiary ->
      if (emphasized) AccentColors(scheme.tertiary, scheme.onTertiary)
      else AccentColors(scheme.tertiaryContainer, scheme.onTertiaryContainer)
    AccentTone.Neutral ->
      if (emphasized) AccentColors(scheme.primary, scheme.onPrimary)
      else AccentColors(scheme.surfaceBright, scheme.onSurface)
  }
}

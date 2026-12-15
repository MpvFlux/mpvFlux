package app.marlboroadvance.mpvex.preferences

/**
 * Seekbar visual styles, listed thinnest to thickest. Stored by name ("Slim", "Standard",
 * "Thick"), so renaming an entry would invalidate saved preferences. The removed
 * "Expressive" style is mapped to [Standard] when the preference is read.
 */
enum class SeekbarStyle {
  Slim,
  Standard,
  Thick,
}

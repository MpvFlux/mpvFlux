package app.marlboroadvance.mpvex.ui.theme

/** Opacity tokens with no direct M3 color role. */
object Alpha {
  /** M3 disabled content opacity. */
  const val disabled = 0.38f

  /** Faint tint behind an icon on a colored container. */
  const val iconContainer = 0.12f

  /** Outline of a disabled control. */
  const val disabledOutline = 0.4f

  /** Idle scrollbar thumb. */
  const val scrollbarThumb = 0.4f

  /** Highlight over the A-B loop range. */
  const val loopRange = 0.3f

  /** Primary glow behind the audio-only backdrop. */
  const val backdropGlow = 0.28f

  /** Unplayed (inactive) seekbar track, as a fraction of the active colour's own alpha. */
  const val seekbarInactiveTrack = 0.4f

  /** Secondary text on an inverse surface, e.g. the seek-delta readout. */
  const val inverseSecondaryText = 0.7f

  /** Player panel card fill; higher than the chrome fills so panel text stays readable. */
  const val panelCard = 0.85f
}

package app.marlboroadvance.mpvex.ui.theme

import androidx.compose.ui.unit.dp

/** Icon glyph sizes. */
object IconSize {
  val small = 20.dp
  val medium = 24.dp
  val large = 28.dp
  val extraLarge = 32.dp
  val hero = 48.dp
}

/** Fixed container, illustration and content-area sizes. */
object ComponentSize {
  /** Leading icon container in list rows. */
  val container = 40.dp
  val containerLarge = 48.dp

  /** Tonal icon badge of a settings row. */
  val badge = 36.dp

  /** Button height, hero badge. */
  val containerHero = 56.dp
  val illustration = 80.dp
  val logo = 104.dp
  val progressTrack = 8.dp

  val previewHeightSmall = 120.dp
  val previewHeight = 160.dp
  val sheetListHeight = 300.dp
  val sheetListHeightTall = 400.dp
  val menuMaxHeight = 480.dp
  val menuMinWidth = 200.dp
  val gridCellMin = 80.dp
  val themeCardWidth = 104.dp

  /** Expanded height of the large settings bar; shorter than the M3 default. */
  val largeTitleBarHeight = 96.dp

  /** Fixed width of the side section label on wide screens. */
  val sectionLabelWidth = 160.dp

  /** Container width from which section labels move to a side column. */
  val sideLabelBreakpoint = 600.dp

  /** Player title capsule: width cap in portrait, and the range it is held to in landscape. */
  val playerTitleWidthPortrait = 300.dp
  val playerTitleWidthMin = 240.dp
  val playerTitleWidthMax = 360.dp

  /** Width kept free for the player title when the landscape top-right buttons grow. */
  val playerTitleReservedWidth = 200.dp

  /** Current-chapter chip width cap; compact in the landscape top row. */
  val chapterChipMaxWidth = 220.dp
  val chapterChipMaxWidthCompact = 160.dp
}

/** Shadow elevations. */
object Elevation {
  /** Lift of a tile while it is being dragged. */
  val dragged = 12.dp
}

/** Border and outline widths. */
object Stroke {
  val thin = 1.dp
  val thick = 3.dp
}

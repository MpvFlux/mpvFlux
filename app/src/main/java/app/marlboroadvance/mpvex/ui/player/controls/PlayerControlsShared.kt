package app.marlboroadvance.mpvex.ui.player.controls

import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.LocalPlayerControlShape
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import app.marlboroadvance.mpvex.preferences.getPlayerButtonLabel
import app.marlboroadvance.mpvex.ui.player.VideoAspect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import android.content.Context
import app.marlboroadvance.mpvex.ui.player.PlayerUpdates
import kotlinx.coroutines.flow.update
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.ConfigurationCompat
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.icon
import `is`.xyz.mpv.MPVLib
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.ui.semantics.onClick
import org.koin.compose.koinInject
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.ui.player.PlayerActivity
import app.marlboroadvance.mpvex.ui.player.PlayerViewModel
import app.marlboroadvance.mpvex.ui.player.RepeatMode
import app.marlboroadvance.mpvex.ui.player.Sheets
import app.marlboroadvance.mpvex.ui.player.controls.components.CurrentChapter
import dev.vivvvek.seeker.Segment

// ---------------------------------------------------------------------------
// Shared text style for value-display chips (Playback Speed, Decoder, Video Zoom)
// — one place for the emphasized label they share
// ---------------------------------------------------------------------------
@Composable
private fun chipValueLabelStyle() =
  MaterialTheme.typography.labelLargeEmphasized

// ---------------------------------------------------------------------------
// Glass surfaces come from PlayerChromeStyle.kt (playerGlass / playerGlassFill /
// playerChromeContentColor). glassPanel is kept as an alias for existing callers.
// ---------------------------------------------------------------------------
@Composable
internal fun Modifier.glassPanel(shape: Shape, hideBackground: Boolean): Modifier =
  playerGlass(shape, hideBackground, GlassWeight.Strong)

@Composable
internal fun glassIconButtonColors(hideBackground: Boolean) =
  IconButtonDefaults.filledTonalIconButtonColors(
    containerColor = if (hideBackground) Color.Transparent else playerGlassFill(),
    contentColor = playerChromeContentColor(hideBackground),
  )

/** Player glass for the pill-shaped buttons (values, chapter, title). */
@Composable
internal fun glassButtonColors(hideBackground: Boolean) =
  ButtonDefaults.filledTonalButtonColors(
    containerColor = if (hideBackground) Color.Transparent else playerGlassFill(),
    contentColor = playerChromeContentColor(hideBackground),
  )

/** Resting and pressed shapes of the pill-shaped buttons, from Settings > Player Layout. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun playerPillShapes(): ButtonShapes {
  val controlShape = LocalPlayerControlShape.current
  return ButtonDefaults.shapes(shape = controlShape.shape, pressedShape = controlShape.pressedShape)
}

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun RenderPlayerButton(
  button: PlayerButton,
  chapters: List<Segment>,
  currentChapter: Int?,
  isSpeedNonOne: Boolean,
  mediaTitle: String?,
  hideBackground: Boolean,
  decoder: app.marlboroadvance.mpvex.ui.player.Decoder,
  playbackSpeed: Float,
  onBackPress: () -> Unit,
  onOpenSheet: (Sheets) -> Unit,
  viewModel: PlayerViewModel,
  activity: PlayerActivity,
  modifier: Modifier = Modifier,
  buttonSize: Dp = ComponentSize.containerLarge,
  isPlaying: Boolean = true,
  chapterMaxWidth: Dp = ComponentSize.chapterChipMaxWidth,
) {
  val clickEvent = LocalPlayerButtonsClickEvent.current
  val context    = LocalContext.current

  val configuration = LocalConfiguration.current
  val locale = remember(configuration) {
    ConfigurationCompat.getLocales(configuration)[0] ?: java.util.Locale.getDefault()
  }

  // M3 Expressive shape-morphing: resting and pressed shapes follow the setting
  val expressiveShapes = playerIconButtonShapes()

  // Spoken name for TalkBack; same label the layout editor shows for this button.
  val buttonLabel = getPlayerButtonLabel(button)

  when (button) {

    // ------------------------------------------------------------------
    // BACK ARROW — FilledTonalIconButton
    // ------------------------------------------------------------------
    PlayerButton.BACK_ARROW -> {
      FilledTonalIconButton(
        onClick  = onBackPress,
        modifier = modifier.size(buttonSize),
        shapes   = expressiveShapes,
        colors   = glassIconButtonColors(hideBackground),
      ) {
        Icon(
          imageVector        = PlayerButton.BACK_ARROW.icon,
          contentDescription = stringResource(R.string.back),
        )
      }
    }

    // ------------------------------------------------------------------
    // VIDEO TITLE — Stable "Now Playing" capsule
    //   48dp pill, width-capped · standard player glass (PlayerChromeStyle) · single-line
    //   title + one accent "3 / 12 ›" playlist chip · ExtraBold title (ellipsis
    //   by default, marquee only when it actually overflows) · layer-free press
    //   feedback · NO elevation shadow — hardware shadows show through translucent
    //   fills as a dark rectangular core over the SurfaceView
    //
    //   No always-on graphicsLayer / basicMarquee: MPV draws to a SurfaceView,
    //   and any persistent hardware/offscreen layer composited over it leaks
    //   its rectangular bounds as a faint "box" seam. In the common case this
    //   block is now pure layout + inline draws — nothing for the Surface to
    //   seam against.
    // ------------------------------------------------------------------
    PlayerButton.VIDEO_TITLE -> {
      val playlistModeEnabled = viewModel.hasPlaylistSupport()
      val playlistInfo = viewModel.getPlaylistInfo()

      // "current/total" → Pair<Int, Int> for the counter pill; null when no playlist.
      val playlistCounter = remember(playlistInfo) {
        playlistInfo
          ?.split("/")
          ?.takeIf { it.size == 2 }
          ?.let {
            val cur = it[0].trim().toIntOrNull()
            val tot = it[1].trim().toIntOrNull()
            if (cur != null && tot != null && tot > 0) cur to tot else null
          }
      }

      val controlShape = LocalPlayerControlShape.current

      // Width cap for the whole capsule. Without it a long filename stretched the pill
      // across the full top row. Portrait: 300dp. Landscape: 40% of the screen width,
      // between 240dp and 360dp. Longer titles ellipsize, then marquee inside the cap.
      // Uses LocalConfiguration, which updates on every rotation on all Android versions.
      val titleConfiguration = LocalConfiguration.current
      val titleMaxWidth = if (titleConfiguration.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT) {
        ComponentSize.playerTitleWidthPortrait
      } else {
        (titleConfiguration.screenWidthDp.dp * 0.4f)
          .coerceIn(ComponentSize.playerTitleWidthMin, ComponentSize.playerTitleWidthMax)
      }
      val reduceMotion = rememberReduceMotion()
      val openPlaylistLabel = stringResource(R.string.cd_open_playlist)
      val hasPlaylistChip = playlistModeEnabled || playlistCounter != null

      Row(
        modifier              = modifier.wrapContentWidth(Alignment.Start),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      ) {
        // Title, then the playlist counter and a chevron when tapping opens the playlist.
        val capsulePadding = PaddingValues(
          start  = MaterialTheme.spacing.medium,
          // The playlist chip sits close to the capsule's rounded end.
          end    = if (hasPlaylistChip) MaterialTheme.spacing.smaller else MaterialTheme.spacing.medium,
          top    = MaterialTheme.spacing.smaller,
          bottom = MaterialTheme.spacing.smaller,
        )
        val capsuleContent: @Composable () -> Unit = {
          Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          ) {
            // Latch overflow per (title, width cap, orientation): middle ellipsis (keeps
            // episode numbers at the end of long filenames) first, then
            // marquee. Latch-only within a key so the two layout passes can't oscillate;
            // remember is keyed on everything that changes the available width, so a
            // new title, a rotation, or a new cap re-evaluates from scratch and a title
            // that now fits goes back to stationary text instead of staying in marquee.
            // The marquee itself only runs while playing; paused keeps the ellipsis.
            var isTitleOverflowing by remember(mediaTitle, titleMaxWidth, titleConfiguration.orientation) {
              mutableStateOf(false)
            }
            val isMarqueeActive = isTitleOverflowing && isPlaying && !reduceMotion

            // No fixed width cap: the title takes whatever room the top row leaves it
            // (weight with fill = false keeps the capsule snug for short titles).
            Text(
              text  = mediaTitle ?: "",
              // Direction follows the filename, so right-to-left titles read correctly.
              style = MaterialTheme.typography.titleMediumEmphasized.copy(textDirection = TextDirection.Content),
              color = playerChromeContentColor(hideBackground),
              maxLines = 1,
              overflow = if (isMarqueeActive) TextOverflow.Clip else TextOverflow.MiddleEllipsis,
              onTextLayout = { if (it.hasVisualOverflow || it.isLineEllipsized(0)) isTitleOverflowing = true },
              modifier = Modifier
                .weight(1f, fill = false)
                .then(
                  if (isMarqueeActive) {
                    Modifier.basicMarquee(
                      iterations         = Int.MAX_VALUE,
                      initialDelayMillis = 1500,
                      repeatDelayMillis  = 1500,
                      spacing            = MarqueeSpacing(MaterialTheme.spacing.extraLarge),
                    )
                  } else {
                    Modifier
                  },
                ),
            )

            // Playlist chip: position and a chevron in one accent pill, e.g. "3 / 12 ›",
            // so "this opens the playlist" reads as a single tappable cue rather than a
            // counter plus a loose grey arrow. The chevron only shows when tapping the
            // capsule actually opens the playlist.
            if (hasPlaylistChip) {
              Surface(
                shape        = controlShape.innerShape,
                color        = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ) {
                Row(
                  modifier = Modifier.padding(
                    start  = if (playlistCounter != null) MaterialTheme.spacing.smaller else MaterialTheme.spacing.extraSmall,
                    end    = if (playlistModeEnabled) MaterialTheme.spacing.extraSmall else MaterialTheme.spacing.smaller,
                    top    = MaterialTheme.spacing.extraSmall,
                    bottom = MaterialTheme.spacing.extraSmall,
                  ),
                  verticalAlignment     = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
                ) {
                  playlistCounter?.let { (current, total) ->
                    Text(
                      text     = "$current / $total",
                      style    = MaterialTheme.typography.labelMediumEmphasized.copy(fontFeatureSettings = "tnum"),
                      maxLines = 1,
                    )
                  }
                  if (playlistModeEnabled) {
                    Icon(
                      imageVector        = ImageVector.vectorResource(R.drawable.ic_sym_chevron_right),
                      contentDescription = null,
                      modifier           = Modifier.size(IconSize.small),
                    )
                  }
                }
              }
            }
          }
        }

        // Single-line capsule, 48dp like the icon buttons. Without a playlist there is
        // nothing to open, so it is a plain surface instead of a button.
        val capsuleModifier = Modifier
          .weight(1f, fill = false)
          .widthIn(max = titleMaxWidth)
          .heightIn(min = ComponentSize.containerLarge)
        if (playlistModeEnabled) {
          FilledTonalButton(
            onClick        = {
              clickEvent()
              onOpenSheet(Sheets.Playlist)
            },
            modifier       = capsuleModifier.semantics { onClick(label = openPlaylistLabel, action = null) },
            shapes         = playerPillShapes(),
            colors         = glassButtonColors(hideBackground),
            elevation      = null,
            contentPadding = capsulePadding,
          ) {
            capsuleContent()
          }
        } else {
          Box(
            modifier         = capsuleModifier
              .playerGlass(controlShape.shape, hideBackground)
              .padding(capsulePadding),
            contentAlignment = Alignment.CenterStart,
          ) {
            capsuleContent()
          }
        }
      }
    }

    // ------------------------------------------------------------------
    // All icon buttons below share PlayerIconButton (round tonal button, glass colours,
    // primary container when "on"); value buttons share PlayerValueChip (same height,
    // pill shape). Icons are Material Symbols Rounded, see PlayerButton.iconRes.
    // ------------------------------------------------------------------

    PlayerButton.BOOKMARKS_CHAPTERS -> {
      if (chapters.isNotEmpty()) {
        PlayerIconButton(
          icon           = button.icon,
          onClick        = { onOpenSheet(Sheets.Chapters) },
          hideBackground = hideBackground,
          contentDescription = buttonLabel,
          buttonSize     = buttonSize,
          modifier       = modifier,
        )
      }
    }

    // ------------------------------------------------------------------
    // CURRENT CHAPTER — unchanged (uses its own CurrentChapter component)
    // ------------------------------------------------------------------
    PlayerButton.CURRENT_CHAPTER -> {
      chapters.getOrNull(currentChapter ?: 0)?.let { activeChapter ->
        CurrentChapter(
          chapter        = activeChapter,
          hideBackground = hideBackground,
          height         = buttonSize,
          maxWidth       = chapterMaxWidth,
          modifier       = modifier,
          onClick        = {
            clickEvent()
            onOpenSheet(Sheets.Chapters)
          },
        )
      }
    }

    PlayerButton.PLAYBACK_SPEED -> {
      if (isSpeedNonOne) {
        val speedText = remember(playbackSpeed, locale) {
          String.format(locale, "%.2fx", playbackSpeed)
        }
        PlayerValueChip(
          icon           = button.icon,
          text           = speedText,
          onClick        = { onOpenSheet(Sheets.PlaybackSpeed) },
          hideBackground = hideBackground,
          buttonSize     = buttonSize,
          modifier       = modifier,
          highlighted    = true,
        )
      } else {
        PlayerIconButton(
          icon           = button.icon,
          onClick        = { onOpenSheet(Sheets.PlaybackSpeed) },
          hideBackground = hideBackground,
          contentDescription = buttonLabel,
          buttonSize     = buttonSize,
          modifier       = modifier,
        )
      }
    }

    PlayerButton.SUBTITLES -> {
      // Filled CC icon while a subtitle track is showing.
      // Read as a string: mpv reports "no" when subtitles are off, which an integer flow
      // cannot represent, so the icon stayed filled after turning subtitles off.
      val sid by MPVLib.propString["sid"].collectAsStateWithLifecycle()
      val subtitlesOn = (sid?.toIntOrNull() ?: 0) > 0
      PlayerIconButton(
        icon           = if (subtitlesOn) {
          ImageVector.vectorResource(R.drawable.ic_sym_closed_caption_fill)
        } else {
          button.icon
        },
        onClick        = { onOpenSheet(Sheets.SubtitleTracks) },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    PlayerButton.AUDIO_TRACK -> {
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { onOpenSheet(Sheets.AudioTracks) },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    // Tap cycles Fit → Stretch → Crop (as in mpvEx); long-press opens the ratio sheet.
    PlayerButton.ASPECT_RATIO -> {
      val longPressHint = stringResource(R.string.player_hint_long_press_aspect_ratio)
      val aspect by viewModel.videoAspect.collectAsStateWithLifecycle()
      val customRatio by viewModel.currentAspectRatio.collectAsStateWithLifecycle()
      PlayerIconButton(
        icon           = ImageVector.vectorResource(
          when {
            customRatio > 0 -> R.drawable.ic_sym_aspect_ratio
            aspect == VideoAspect.Stretch -> R.drawable.ic_sym_open_in_full
            aspect == VideoAspect.Crop -> R.drawable.ic_sym_fit_screen
            else -> R.drawable.ic_sym_aspect_ratio
          },
        ),
        onClick        = {
          val next = when {
            customRatio > 0 -> VideoAspect.Fit // leave a custom ratio (e.g. 21:9) back to Fit
            aspect == VideoAspect.Fit -> VideoAspect.Stretch
            aspect == VideoAspect.Stretch -> VideoAspect.Crop
            else -> VideoAspect.Fit
          }
          viewModel.changeVideoAspect(next)
          showOneTimeHint(context, viewModel, HINT_KEY_ASPECT_RATIO, longPressHint)
        },
        onLongClick    = { onOpenSheet(Sheets.AspectRatios) },
        onLongClickLabel = stringResource(R.string.aspect_ratio),
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    PlayerButton.DECODER -> {
      PlayerValueChip(
        icon           = button.icon,
        text           = remember(decoder, locale) { decoder.title },
        onClick        = { onOpenSheet(Sheets.Decoders) },
        hideBackground = hideBackground,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    PlayerButton.PICTURE_IN_PICTURE -> {
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { activity.enterPipModeHidingOverlay() },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    PlayerButton.SCREEN_ROTATION -> {
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { viewModel.cycleScreenRotations() },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    PlayerButton.LOCK_CONTROLS -> {
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { viewModel.lockControls() },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    // Tap expands to  ‹ previous frame · screenshot · next frame ›  (collapses on its own
    // after a few seconds); long-press opens the frame navigation sheet.
    PlayerButton.FRAME_NAVIGATION -> {
      val frameNavHint = stringResource(R.string.player_hint_long_press_frame_navigation)
      val isExpanded by viewModel.isFrameNavigationExpanded.collectAsStateWithLifecycle()
      val isSnapshotLoading by viewModel.isSnapshotLoading.collectAsStateWithLifecycle()
      if (isExpanded) {
        PlayerButtonGroup(modifier = modifier) {
          PlayerGroupIconButton(
            icon       = ImageVector.vectorResource(R.drawable.ic_sym_chevron_left),
            contentDescription = stringResource(R.string.cd_frame_back),
            onClick    = {
              viewModel.frameStepBackward()
              viewModel.resetFrameNavigationTimer()
            },
            hideBackground = hideBackground,
            buttonSize = buttonSize,
            segment    = GroupSegment.Leading,
          )
          PlayerGroupIconButton(
            icon       = ImageVector.vectorResource(R.drawable.ic_sym_photo_camera),
            contentDescription = stringResource(R.string.cd_take_snapshot),
            onClick    = {
              viewModel.takeSnapshot(context)
              viewModel.resetFrameNavigationTimer()
            },
            hideBackground = hideBackground,
            buttonSize = buttonSize,
            segment    = GroupSegment.Middle,
            loading    = isSnapshotLoading,
          )
          PlayerGroupIconButton(
            icon       = ImageVector.vectorResource(R.drawable.ic_sym_chevron_right),
            contentDescription = stringResource(R.string.cd_frame_forward),
            onClick    = {
              viewModel.frameStepForward()
              viewModel.resetFrameNavigationTimer()
            },
            hideBackground = hideBackground,
            buttonSize = buttonSize,
            segment    = GroupSegment.Trailing,
          )
        }
      } else {
        PlayerIconButton(
          icon           = button.icon,
          onClick        = {
            viewModel.toggleFrameNavigationExpanded()
            showOneTimeHint(context, viewModel, HINT_KEY_FRAME_NAVIGATION, frameNavHint)
          },
          onLongClick    = { onOpenSheet(Sheets.FrameNavigation) },
          onLongClickLabel = stringResource(R.string.player_sheets_frame_navigation_title),
          hideBackground = hideBackground,
          contentDescription = buttonLabel,
          buttonSize     = buttonSize,
          modifier       = modifier,
        )
      }
    }

    PlayerButton.VIDEO_ZOOM -> {
      // Collected by this button alone, so a pinch doesn't re-run the rest of the controls.
      val currentZoom by viewModel.videoZoom.collectAsStateWithLifecycle()
      PlayerValueChip(
        icon           = button.icon,
        text           = remember(currentZoom, locale) { String.format(locale, "%.0f%%", currentZoom * 100) },
        onClick        = { onOpenSheet(Sheets.VideoZoom) },
        hideBackground = hideBackground,
        buttonSize     = buttonSize,
        modifier       = modifier,
        onLongClick    = {
          viewModel.resetVideoZoom()
          viewModel.resetVideoPan()
          viewModel.playerUpdate.update { PlayerUpdates.VideoZoom }
        },
        onLongClickLabel = stringResource(R.string.cd_reset_zoom),
      )
    }

    PlayerButton.SHUFFLE -> {
      val isShuffle by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { viewModel.toggleShuffle() },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
        checked        = isShuffle,
      )
    }

    // Cycles OFF → ONE → ALL; highlighted while repeating.
    PlayerButton.REPEAT_MODE -> {
      val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
      PlayerIconButton(
        icon           = if (repeatMode == RepeatMode.ONE) {
          ImageVector.vectorResource(R.drawable.ic_sym_repeat_one)
        } else {
          button.icon
        },
        onClick        = { viewModel.cycleRepeatMode() },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
        checked        = repeatMode != RepeatMode.OFF,
      )
    }

    PlayerButton.MIRROR -> {
      val isMirrored by viewModel.isMirrored.collectAsStateWithLifecycle()
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { viewModel.toggleMirroring() },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
        checked        = isMirrored,
      )
    }

    PlayerButton.VERTICAL_FLIP -> {
      val isVerticalFlipped by viewModel.isVerticalFlipped.collectAsStateWithLifecycle()
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { viewModel.toggleVerticalFlip() },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
        checked        = isVerticalFlipped,
        iconModifier   = Modifier.rotate(90f),
      )
    }

    // Tap expands to  A · ✕ · B ; set A and B to loop that part, ✕ clears and closes.
    PlayerButton.AB_LOOP -> {
      val isExpanded by viewModel.isABLoopExpanded.collectAsStateWithLifecycle()
      val loopA by viewModel.abLoopA.collectAsStateWithLifecycle()
      val loopB by viewModel.abLoopB.collectAsStateWithLifecycle()
      if (isExpanded) {
        PlayerButtonGroup(modifier = modifier) {
          PlayerGroupTextButton(
            text       = loopA?.let { viewModel.formatTimestamp(it) } ?: "A",
            active     = loopA != null,
            onClick    = { viewModel.setLoopA() },
            hideBackground = hideBackground,
            buttonSize = buttonSize,
            segment    = GroupSegment.Leading,
          )
          PlayerGroupIconButton(
            icon       = ImageVector.vectorResource(R.drawable.ic_sym_close),
            contentDescription = stringResource(R.string.cd_clear_ab_loop),
            onClick    = {
              viewModel.clearABLoop()
              viewModel.toggleABLoopExpanded()
            },
            hideBackground = hideBackground,
            buttonSize = buttonSize,
            segment    = GroupSegment.Middle,
          )
          PlayerGroupTextButton(
            text       = loopB?.let { viewModel.formatTimestamp(it) } ?: "B",
            active     = loopB != null,
            onClick    = { viewModel.setLoopB() },
            hideBackground = hideBackground,
            buttonSize = buttonSize,
            segment    = GroupSegment.Trailing,
          )
        }
      } else {
        PlayerIconButton(
          icon           = button.icon,
          onClick        = { viewModel.toggleABLoopExpanded() },
          hideBackground = hideBackground,
          contentDescription = buttonLabel,
          buttonSize     = buttonSize,
          modifier       = modifier,
          checked        = loopA != null && loopB != null,
        )
      }
    }

    // Skips ahead by the custom duration from Settings → Player (default 90 s, e.g. an OP).
    PlayerButton.CUSTOM_SKIP -> {
      val playerPreferences = koinInject<PlayerPreferences>()
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { viewModel.seekBy(playerPreferences.customSkipDuration.get()) },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    PlayerButton.BACKGROUND_PLAYBACK -> {
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { activity.triggerBackgroundPlayback() },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    PlayerButton.MORE_OPTIONS -> {
      PlayerIconButton(
        icon           = button.icon,
        onClick        = { onOpenSheet(Sheets.More) },
        hideBackground = hideBackground,
        contentDescription = buttonLabel,
        buttonSize     = buttonSize,
        modifier       = modifier,
      )
    }

    PlayerButton.BACK_ARROW, PlayerButton.VIDEO_TITLE, PlayerButton.NONE -> {}
  }
}

// ---------------------------------------------------------------------------
// One-time hints for long-press shortcuts
// ---------------------------------------------------------------------------

private const val HINTS_PREFS = "player_hints"
private const val HINT_KEY_ASPECT_RATIO = "long_press_aspect_ratio"
private const val HINT_KEY_FRAME_NAVIGATION = "long_press_frame_navigation"

/**
 * Shows [text] as a player message the first time it's called for [key], then never
 * again. Used to reveal long-press shortcuts (aspect ratio sheet, frame navigation
 * sheet) the first time their button is tapped. Shown after the button's own action,
 * so it replaces that action's message just this once.
 */
private fun showOneTimeHint(context: Context, viewModel: PlayerViewModel, key: String, text: String) {
  val prefs = context.getSharedPreferences(HINTS_PREFS, Context.MODE_PRIVATE)
  if (prefs.getBoolean(key, false)) return
  prefs.edit().putBoolean(key, true).apply()
  viewModel.playerUpdate.update { PlayerUpdates.ShowText(text) }
}

// ---------------------------------------------------------------------------
// Shared player button styles
// ---------------------------------------------------------------------------

/**
 * Click handler for a Material button that also has a long-press. M3 buttons have no
 * long-click of their own, so presses on [interactionSource] are watched: one held past the
 * system long-press time runs [onLongClick], and the click that follows it is skipped.
 */
@Composable
internal fun rememberLongPressClick(
  interactionSource: MutableInteractionSource,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)?,
): () -> Unit {
  val haptic = LocalHapticFeedback.current
  val longPressTimeout = LocalViewConfiguration.current.longPressTimeoutMillis
  var longPressHandled by remember { mutableStateOf(false) }

  if (onLongClick != null) {
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    LaunchedEffect(interactionSource) {
      interactionSource.interactions.collectLatest { interaction ->
        if (interaction is PressInteraction.Press) {
          longPressHandled = false
          delay(longPressTimeout)
          longPressHandled = true
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          currentOnLongClick()
        } else if (interaction is PressInteraction.Cancel) {
          // Finger dragged off after the long-press fired: no click will follow to
          // consume the flag, so clear it or the next normal tap would be swallowed.
          longPressHandled = false
        }
      }
    }
  }

  return {
    if (longPressHandled) {
      longPressHandled = false
    } else {
      onClick()
    }
  }
}

/** Tells TalkBack about the long-press added by [rememberLongPressClick]. */
internal fun Modifier.longPressSemantics(label: String?, onLongClick: (() -> Unit)?): Modifier =
  if (onLongClick == null) {
    this
  } else {
    semantics {
      // `this.` picks the semantics action, not the parameter.
      this.onLongClick(label = label) {
        onLongClick.invoke()
        true
      }
    }
  }

/**
 * Tonal icon button used by every icon-only player button. [checked] shows the
 * "on" state (primary container). [onLongClick] adds a long-press.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerIconButton(
  icon: ImageVector,
  onClick: () -> Unit,
  hideBackground: Boolean,
  buttonSize: Dp,
  modifier: Modifier = Modifier,
  checked: Boolean = false,
  onLongClick: (() -> Unit)? = null,
  onLongClickLabel: String? = null,
  contentDescription: String? = null,
  iconModifier: Modifier = Modifier,
) {
  val clickEvent = LocalPlayerButtonsClickEvent.current
  val interactionSource = remember { MutableInteractionSource() }

  FilledTonalIconButton(
    onClick           = rememberLongPressClick(
      interactionSource = interactionSource,
      onClick           = {
        clickEvent()
        onClick()
      },
      onLongClick       = onLongClick?.let { longClick ->
        {
          clickEvent()
          longClick()
        }
      },
    ),
    modifier          = modifier
      .size(buttonSize)
      .longPressSemantics(onLongClickLabel, onLongClick),
    shapes            = playerIconButtonShapes(),
    colors            = if (checked) {
      IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor   = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    } else {
      glassIconButtonColors(hideBackground)
    },
    interactionSource = interactionSource,
  ) {
    Icon(
      imageVector        = icon,
      contentDescription = contentDescription,
      modifier           = iconModifier,
    )
  }
}

/**
 * Pill button showing a value next to its icon (speed, decoder, zoom). Same height and
 * glass colours as [PlayerIconButton]; [highlighted] uses the primary container.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerValueChip(
  icon: ImageVector,
  text: String,
  onClick: () -> Unit,
  hideBackground: Boolean,
  buttonSize: Dp,
  modifier: Modifier = Modifier,
  highlighted: Boolean = false,
  onLongClick: (() -> Unit)? = null,
  onLongClickLabel: String? = null,
) {
  val clickEvent = LocalPlayerButtonsClickEvent.current
  val interactionSource = remember { MutableInteractionSource() }

  FilledTonalButton(
    onClick           = rememberLongPressClick(
      interactionSource = interactionSource,
      onClick           = {
        clickEvent()
        onClick()
      },
      onLongClick       = onLongClick?.let { longClick ->
        {
          clickEvent()
          longClick()
        }
      },
    ),
    modifier          = modifier
      .height(buttonSize)
      .longPressSemantics(onLongClickLabel, onLongClick),
    shapes            = playerPillShapes(),
    colors            = if (highlighted) {
      ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor   = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    } else {
      glassButtonColors(hideBackground)
    },
    elevation         = null,
    contentPadding    = PaddingValues(start = MaterialTheme.spacing.small, end = MaterialTheme.spacing.medium),
    interactionSource = interactionSource,
  ) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(IconSize.small))
    Spacer(modifier = Modifier.width(MaterialTheme.spacing.smaller))
    Text(text = text, style = chipValueLabelStyle(), maxLines = 1)
  }
}

/**
 * Previous / Next: a tonal icon button on the Strong player glass with its rim light.
 * Holding it runs [onLongClick].
 */
@Composable
internal fun PlayerTransportButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onLongClickLabel: String,
  enabled: Boolean,
  hideBackground: Boolean,
  interactionSource: MutableInteractionSource,
  modifier: Modifier = Modifier,
) {
  val shape = playerTransportShape()
  val containerColor = if (hideBackground) Color.Transparent else playerGlassFill(GlassWeight.Strong)
  val contentColor = playerChromeContentColor(hideBackground)
  val longClick = onLongClick.takeIf { enabled }
  FilledTonalIconButton(
    onClick           = rememberLongPressClick(interactionSource, onClick, longClick),
    modifier          = modifier
      .size(ComponentSize.containerLarge)
      .then(
        if (hideBackground) {
          Modifier
        } else {
          Modifier.border(PlayerChrome.RimWidth, PlayerChrome.RimBrush, shape)
        },
      )
      .longPressSemantics(onLongClickLabel, longClick),
    enabled           = enabled,
    shape             = shape,
    colors            = IconButtonDefaults.filledTonalIconButtonColors(
      containerColor         = containerColor,
      contentColor           = contentColor,
      disabledContainerColor = containerColor,
      // Only the glyph fades (M3 0.38), so the glass keeps its look.
      disabledContentColor   = contentColor.copy(alpha = PlayerChrome.DisabledAlpha),
    ),
    interactionSource = interactionSource,
  ) {
    Icon(
      imageVector        = icon,
      contentDescription = contentDescription,
      modifier           = Modifier.size(IconSize.medium),
    )
  }
}

/** Where a button sits in a [PlayerButtonGroup]; decides which corners stay large. */
private enum class GroupSegment { Leading, Middle, Trailing }

/**
 * Connected-group shapes for one segment. The outer corners follow the control shape picked in
 * Settings > Player Layout; the inner ones are the small corners of an M3 connected group.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun playerGroupShapes(segment: GroupSegment): ToggleButtonShapes {
  val outer = LocalPlayerControlShape.current.shape as? CornerBasedShape ?: CircleShape
  val inner = MaterialTheme.shapes.small.topStart
  val innerPressed = MaterialTheme.shapes.extraSmall.topStart
  return when (segment) {
    GroupSegment.Leading -> ButtonGroupDefaults.connectedLeadingButtonShapes(
      shape        = outer.copy(topEnd = inner, bottomEnd = inner),
      pressedShape = outer.copy(topEnd = innerPressed, bottomEnd = innerPressed),
      checkedShape = outer,
    )
    GroupSegment.Middle -> ButtonGroupDefaults.connectedMiddleButtonShapes(checkedShape = outer)
    GroupSegment.Trailing -> ButtonGroupDefaults.connectedTrailingButtonShapes(
      shape        = outer.copy(topStart = inner, bottomStart = inner),
      pressedShape = outer.copy(topStart = innerPressed, bottomStart = innerPressed),
      checkedShape = outer,
    )
  }
}

/**
 * M3 connected button group for expanded buttons (frame navigation, A-B loop). Children are
 * full-size (48dp) so each one has a complete touch target.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerButtonGroup(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Row(
    modifier              = modifier,
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    verticalAlignment     = Alignment.CenterVertically,
  ) {
    content()
  }
}

/** Icon segment of a [PlayerButtonGroup]. While [loading] it shows progress and ignores taps. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerGroupIconButton(
  icon: ImageVector,
  contentDescription: String?,
  onClick: () -> Unit,
  hideBackground: Boolean,
  buttonSize: Dp,
  segment: GroupSegment,
  loading: Boolean = false,
) {
  val clickEvent = LocalPlayerButtonsClickEvent.current
  val shapes = playerGroupShapes(segment)
  FilledTonalIconButton(
    onClick  = {
      if (!loading) {
        clickEvent()
        onClick()
      }
    },
    modifier = Modifier.size(buttonSize),
    shapes   = IconButtonShapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
    colors   = glassIconButtonColors(hideBackground),
  ) {
    if (loading) {
      LoadingIndicator(modifier = Modifier.size(IconSize.medium))
    } else {
      Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(IconSize.small))
    }
  }
}

/** "A" / "B" (or the set time) segment of the A-B loop group; checked once the point is set. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerGroupTextButton(
  text: String,
  active: Boolean,
  onClick: () -> Unit,
  hideBackground: Boolean,
  buttonSize: Dp,
  segment: GroupSegment,
) {
  val clickEvent = LocalPlayerButtonsClickEvent.current
  FilledTonalToggleButton(
    checked         = active,
    onCheckedChange = {
      clickEvent()
      onClick()
    },
    modifier        = Modifier
      .height(buttonSize)
      .widthIn(min = buttonSize),
    shapes          = playerGroupShapes(segment),
    colors          = FilledTonalToggleButtonDefaults.colors(
      containerColor        = if (hideBackground) Color.Transparent else playerGlassFill(),
      contentColor          = playerChromeContentColor(hideBackground),
      checkedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
      checkedContentColor   = MaterialTheme.colorScheme.onTertiaryContainer,
    ),
    elevation       = null,
    contentPadding  = PaddingValues(horizontal = if (active) MaterialTheme.spacing.small else 0.dp),
  ) {
    Text(text = text, style = chipValueLabelStyle(), maxLines = 1)
  }
}

package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import `is`.xyz.mpv.MPVLib
import android.content.Context
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetCard
import app.marlboroadvance.mpvex.presentation.components.SheetIconButton
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.sheetConnectedShapes
import app.marlboroadvance.mpvex.presentation.components.sheetTonalColors
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@Composable
fun FrameNavigationSheet(
  currentFrame: Int,
  totalFrames: Int,
  onUpdateFrameInfo: () -> Unit,
  onPause: () -> Unit,
  onUnpause: () -> Unit,
  onPauseUnpause: () -> Unit,
  onSeekTo: (Int, Boolean) -> Unit,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val feedback = rememberActionFeedbackState()
  val coroutineScope = rememberCoroutineScope()
  var isSnapshotLoading by remember { mutableStateOf(false) }
  var isFrameStepping by remember { mutableStateOf(false) }
  val playerPreferences: PlayerPreferences = koinInject()
  val includeSubtitlesPrefState by playerPreferences.includeSubtitlesInSnapshot.collectAsState()
  var includeSubtitlesInSnapshot by remember { mutableStateOf(includeSubtitlesPrefState) }
  SideEffect(includeSubtitlesPrefState) {
    includeSubtitlesInSnapshot = includeSubtitlesPrefState
  }

  // Use rememberUpdatedState for lambda parameters used in effects
  val currentOnPause by rememberUpdatedState(onPause)
  val currentOnUnpause by rememberUpdatedState(onUnpause)
  val currentOnUpdateFrameInfo by rememberUpdatedState(onUpdateFrameInfo)

  // Use the same logic as PlayerControls for pause state
  val paused by MPVLib.propBoolean["pause"].collectAsState()
  val isPaused = paused ?: false

  // Remember the initial pause state when the sheet opens
  val wasPausedInitially = remember { isPaused }

  // Use the same logic as PlayerControls for position and duration
  val position by MPVLib.propInt["time-pos"].collectAsState()
  val duration by MPVLib.propInt["duration"].collectAsState()
  val pos = position ?: 0
  val dur = duration ?: 0

  // Format timestamp based on current position
  val timestamp =
    remember(pos) {
      val hours = pos / 3600
      val minutes = (pos % 3600) / 60
      val seconds = pos % 60
      String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
    }

  // Pause playback and fetch initial frame info when the sheet opens
  LaunchedEffect(Unit) {
    currentOnPause()
    delay(50)
    currentOnUpdateFrameInfo()
  }

  // Only resume playback when closing if it wasn't paused initially
  DisposableEffect(Unit) {
    onDispose {
      if (!wasPausedInitially) {
        currentOnUnpause()
      }
    }
  }

  PlayerOptionsSheet(
    title = stringResource(R.string.player_sheets_frame_navigation_title),
    onDismissRequest = onDismissRequest,
    dimBackground = false,
    modifier = modifier,
    trailing = {
      // The side sheet has a close button of its own.
      if (!LocalSheetShowsClose.current) {
        SheetIconButton(
          icon = R.drawable.ic_sym_close,
          contentDescription = stringResource(R.string.close),
          onClick = LocalOverlayDismiss.current,
        )
      }
    },
  ) {
    FrameNavigationContent(
      onPreviousFrame = {
        if (!isFrameStepping) {
          coroutineScope.launch {
            // Pause if not already paused
            if (!isPaused) {
              currentOnPause()
              delay(50)
            }
            MPVLib.command("no-osd", "frame-back-step")
            delay(100)
            currentOnUpdateFrameInfo()
          }
        }
      },
      onNextFrame = {
        if (!isFrameStepping) {
          coroutineScope.launch {
            // Pause if not already paused
            if (!isPaused) {
              currentOnPause()
              delay(50)
            }
            MPVLib.command("no-osd", "frame-step")
            delay(100)
            currentOnUpdateFrameInfo()
          }
        }
      },
      onPlayPause = {
        coroutineScope.launch {
          onPauseUnpause()
        }
      },
      isPaused = isPaused,
      onSnapshot = {
        coroutineScope.launch {
          isSnapshotLoading = true
          try {
            takeSnapshot(context, includeSubtitlesInSnapshot) { feedback.show(it, isError = true) }
          } finally {
            isSnapshotLoading = false
          }
        }
      },
      isSnapshotLoading = isSnapshotLoading,
      isFrameStepping = isFrameStepping,
      currentFrame = currentFrame,
      totalFrames = totalFrames,
      timestamp = timestamp,
      duration = dur.toFloat(),
      pos = pos.toFloat(),
      onSeekTo = { seekPos, committed ->
        onSeekTo(seekPos, committed)
        if (committed) {
          coroutineScope.launch {
            delay(50)
            currentOnUpdateFrameInfo()
          }
        }
      },
      includeSubtitles = includeSubtitlesInSnapshot,
      onIncludeSubtitlesChange = { checked ->
        includeSubtitlesInSnapshot = checked
        coroutineScope.launch {
          playerPreferences.includeSubtitlesInSnapshot.set(checked)
        }
      },
    )
  }
}

@Composable
private fun FrameNavigationContent(
  onPreviousFrame: () -> Unit,
  onNextFrame: () -> Unit,
  onPlayPause: () -> Unit,
  isPaused: Boolean,
  onSnapshot: () -> Unit,
  isSnapshotLoading: Boolean,
  isFrameStepping: Boolean,
  currentFrame: Int,
  totalFrames: Int,
  timestamp: String,
  duration: Float,
  pos: Float,
  onSeekTo: (Int, Boolean) -> Unit,
  includeSubtitles: Boolean,
  onIncludeSubtitlesChange: (Boolean) -> Unit,
) {
  // Seekbar state management
  var userSliderPosition by remember { mutableFloatStateOf(0f) }
  var isSeeking by remember { mutableStateOf(false) }
  val videoProgress = if (duration > 0) pos / duration else 0f

  val seekbarProgress =
    if (isSeeking) {
      userSliderPosition
    } else {
      videoProgress
    }
  // Kept as a State: only the effect below reads it, so the sheet doesn't recompose per frame.
  val animatedProgress = animateFloatAsState(
    targetValue = seekbarProgress,
    // The thumb stays under the finger; only playback updates are smoothed.
    animationSpec = if (isSeeking) snap() else spring(),
    label = "seekbar",
  )
  val sliderState = remember { SliderState(value = 0f, trackRange = 0f..1f) }
  LaunchedEffect(animatedProgress) {
    snapshotFlow { animatedProgress.value.coerceIn(0f, 1f) }
      .collect { if (sliderState.value != it) sliderState.value = it }
  }

  val sliderLabel = stringResource(R.string.player_sheets_frame_navigation_title)
  SheetCard {
    FrameInfo(currentFrame, totalFrames, timestamp)
    // Video seeking slider
    Slider(
      state = sliderState,
      onValueChange = { newValue ->
        if (!isSeeking) isSeeking = true
        userSliderPosition = newValue.coerceIn(0f, 1f)
        sliderState.value = userSliderPosition
        // Optional live-seek for responsiveness
        val newPosition = (userSliderPosition * duration).toInt()
        onSeekTo(newPosition, false)
      },
      onValueChangeFinished = {
        // Commit final seek and return control to player updates
        val finalPosition = (userSliderPosition * duration).toInt()
        onSeekTo(finalPosition, true)
        isSeeking = false
      },
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = MaterialTheme.spacing.small)
        .semantics { contentDescription = sliderLabel },
    )
  }

  val enabled = !isSnapshotLoading && !isFrameStepping
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = MaterialTheme.spacing.small),
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
  ) {
    ControlButton(
      icon = R.drawable.ic_sym_fast_rewind_fill,
      label = stringResource(R.string.cd_frame_back),
      onClick = onPreviousFrame,
      enabled = enabled,
      index = 0,
    )
    ControlButton(
      icon = if (isPaused) R.drawable.ic_sym_play_arrow_fill else R.drawable.ic_sym_pause_fill,
      label = stringResource(if (isPaused) R.string.cd_play else R.string.cd_pause),
      onClick = onPlayPause,
      enabled = enabled,
      index = 1,
      primary = true,
    )
    ControlButton(
      icon = R.drawable.ic_sym_fast_forward_fill,
      label = stringResource(R.string.cd_frame_forward),
      onClick = onNextFrame,
      enabled = enabled,
      index = 2,
    )
  }

  SheetRow(
    title = stringResource(R.string.player_sheets_frame_navigation_include_subtitles),
    titleStyle = MaterialTheme.typography.bodyLarge,
    leading = { SheetBadge(R.drawable.ic_sym_subtitles_fill) },
    action = SheetRowAction.Toggle(includeSubtitles, onIncludeSubtitlesChange),
  )

  FilledTonalButton(
    onClick = onSnapshot,
    enabled = enabled,
    shapes = ButtonDefaults.shapes(),
    modifier = Modifier
      .padding(top = MaterialTheme.spacing.small)
      .fillMaxWidth()
      .heightIn(min = ComponentSize.containerLarge),
  ) {
    if (isSnapshotLoading) {
      LoadingIndicator(modifier = Modifier.size(IconSize.medium))
    } else {
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_photo_camera_fill),
        contentDescription = null,
        modifier = Modifier.size(IconSize.small),
      )
    }
    Spacer(Modifier.width(MaterialTheme.spacing.smaller))
    Text(stringResource(R.string.frame_navigation_take_snapshot))
  }
}

/** Timestamp and frame number on one line. */
@Composable
private fun FrameInfo(currentFrame: Int, totalFrames: Int, timestamp: String) {
  val timestampLabel = stringResource(R.string.player_frame_navigation_timestamp_label)
  val frameLabel = stringResource(R.string.player_frame_navigation_frame_label)
  val frame = if (totalFrames > 0) "$currentFrame / $totalFrames" else "$currentFrame"
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
      text = timestamp,
      style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
      modifier = Modifier
        .weight(1f)
        .semantics { contentDescription = timestampLabel + timestamp },
    )
    Text(
      text = frame,
      style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.semantics { contentDescription = frameLabel + frame },
    )
  }
}

@Composable
private fun RowScope.ControlButton(
  @DrawableRes icon: Int,
  label: String,
  onClick: () -> Unit,
  enabled: Boolean,
  index: Int,
  primary: Boolean = false,
) {
  val shapes = sheetConnectedShapes(index, count = 3)
  FilledTonalButton(
    onClick = onClick,
    modifier = Modifier
      .weight(1f)
      .heightIn(min = ComponentSize.containerHero),
    enabled = enabled,
    shapes = ButtonDefaults.shapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
    colors = if (primary) ButtonDefaults.buttonColors() else sheetTonalColors(),
  ) {
    Icon(
      ImageVector.vectorResource(icon),
      contentDescription = label,
      modifier = Modifier.size(IconSize.large),
    )
  }
}

private suspend fun takeSnapshot(
  context: Context,
  includeSubtitles: Boolean,
  onFailure: (String) -> Unit,
) {
  withContext(Dispatchers.IO) {
    try {
      // Note: This function relies on the app's permission infrastructure:
      // - READ_EXTERNAL_STORAGE (all versions)
      // - WRITE_EXTERNAL_STORAGE (Android 9 and below, maxSdkVersion="28")
      // - MANAGE_EXTERNAL_STORAGE (Android 11+, provides full file access)
      // Permissions are handled at the app level before reaching player functionality.

      // Generate filename with timestamp
      val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
      val filename = "mpv_snapshot_$timestamp.png"

      // Create a temporary file first
      val tempFile = File(context.cacheDir, filename)

      // Take screenshot using MPV to temp file, with or without subtitles
      if (includeSubtitles) {
        MPVLib.command("screenshot-to-file", tempFile.absolutePath, "subtitles")
      } else {
        MPVLib.command("screenshot-to-file", tempFile.absolutePath, "video")
      }

      // Wait a bit for MPV to finish writing the file
      delay(200)

      // Check if file was created
      if (!tempFile.exists() || tempFile.length() == 0L) {
        withContext(Dispatchers.Main) {
          onFailure(context.getString(R.string.failed_create_screenshot))
        }
        return@withContext
      }

      // Use different methods based on Android version
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        // Android 10+ - Use MediaStore with RELATIVE_PATH
        val contentValues =
          android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(
              android.provider.MediaStore.Images.Media.RELATIVE_PATH,
              "${android.os.Environment.DIRECTORY_PICTURES}/mpvSnaps",
            )
            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
          }

        val resolver = context.contentResolver
        val imageUri =
          resolver.insert(
            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues,
          )

        if (imageUri != null) {
          // Copy temp file to MediaStore
          resolver.openOutputStream(imageUri)?.use { outputStream ->
            tempFile.inputStream().use { inputStream ->
              inputStream.copyTo(outputStream)
            }
          }

          // Mark as finished
          contentValues.clear()
          contentValues.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
          resolver.update(imageUri, contentValues, null, null)

          // Delete temp file
          tempFile.delete()

          // Show success toast
          withContext(Dispatchers.Main) {
            Toast
              .makeText(
                context,
                context.getString(R.string.player_sheets_frame_navigation_snapshot_saved),
                Toast.LENGTH_SHORT,
              ).show()
          }
        } else {
          throw Exception("Failed to create MediaStore entry")
        }
      } else {
        // Android 9 and below - Use legacy external storage
        val picturesDir =
          android.os.Environment.getExternalStoragePublicDirectory(
            android.os.Environment.DIRECTORY_PICTURES,
          )
        val snapshotsDir = File(picturesDir, "mpvSnaps")

        // Create directory if it doesn't exist
        if (!snapshotsDir.exists()) {
          val created = snapshotsDir.mkdirs()
          if (!created && !snapshotsDir.exists()) {
            throw Exception("Failed to create mpvSnaps directory")
          }
        }

        val destFile = File(snapshotsDir, filename)
        tempFile.copyTo(destFile, overwrite = true)
        tempFile.delete()

        // Notify media scanner about the new file
        android.media.MediaScannerConnection.scanFile(
          context,
          arrayOf(destFile.absolutePath),
          arrayOf("image/png"),
          null,
        )

        withContext(Dispatchers.Main) {
          Toast
            .makeText(
              context,
              context.getString(R.string.player_sheets_frame_navigation_snapshot_saved),
              Toast.LENGTH_SHORT,
            ).show()
        }
      }
    } catch (e: Exception) {
      withContext(Dispatchers.Main) {
        onFailure(context.getString(R.string.failed_save_snapshot, e.message.orEmpty()))
      }
    }
  }
}

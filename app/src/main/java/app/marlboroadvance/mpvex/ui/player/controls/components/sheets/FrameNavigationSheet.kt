package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.PlayerSheet
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import `is`.xyz.mpv.MPVLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

  PlayerSheet(onDismissRequest = onDismissRequest) {
    FrameNavigationCard(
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
      title = {
        Column {
          FrameNavigationCardTitle(onClose = onDismissRequest)
          IncludeSubsToggle(
            includeSubs = includeSubtitlesInSnapshot,
            setIncludeSubs = { checked ->
              includeSubtitlesInSnapshot = checked
              coroutineScope.launch {
                playerPreferences.includeSubtitlesInSnapshot.set(checked)
              }
            },
          )
        }
      },
      modifier = modifier,
    )
  }
}

@Composable
private fun FrameNavigationCard(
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
  title: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  val panelCardsColors = CardDefaults.cardColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
  )

  val windowInfo = LocalWindowInfo.current
  val isLandscape = windowInfo.containerSize.width > windowInfo.containerSize.height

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
  val animatedProgress by animateFloatAsState(
    targetValue = seekbarProgress,
    // The thumb stays under the finger; only playback updates are smoothed.
    animationSpec = if (isSeeking) snap() else spring(),
    label = "seekbar",
  )
  val sliderState = remember { SliderState(value = 0f, trackRange = 0f..1f) }
  val currentAnimatedProgress by rememberUpdatedState(animatedProgress)
  LaunchedEffect(Unit) {
    snapshotFlow { currentAnimatedProgress.coerceIn(0f, 1f) }
      .collect { if (sliderState.value != it) sliderState.value = it }
  }

  Card(
    modifier =
      modifier
        .widthIn(max = CardMaxWidth)
        .animateContentSize(),
    colors = panelCardsColors,
  ) {
    Column(
      Modifier
        .verticalScroll(rememberScrollState())
        .padding(
          horizontal = MaterialTheme.spacing.medium,
          vertical = MaterialTheme.spacing.smaller,
        ),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      title()

      val sliderLabel = stringResource(R.string.player_sheets_frame_navigation_title)
      // Video seeking slider
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
      ) {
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
          modifier = Modifier.fillMaxWidth().semantics { contentDescription = sliderLabel },
        )
      }

      // Define button colors to make disabled buttons look the same as enabled
      val buttonColors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        )

      // Frame info, timestamp and navigation buttons
      if (isLandscape) {
        FrameNavigationLandscape(
          currentFrame = currentFrame,
          totalFrames = totalFrames,
          timestamp = timestamp,
          onPreviousFrame = onPreviousFrame,
          onPlayPause = onPlayPause,
          isPaused = isPaused,
          onNextFrame = onNextFrame,
          onSnapshot = onSnapshot,
          isSnapshotLoading = isSnapshotLoading,
          isFrameStepping = isFrameStepping,
          buttonColors = buttonColors,
        )
      } else {
        FrameNavigationPortrait(
          currentFrame = currentFrame,
          totalFrames = totalFrames,
          timestamp = timestamp,
          onPreviousFrame = onPreviousFrame,
          onPlayPause = onPlayPause,
          isPaused = isPaused,
          onNextFrame = onNextFrame,
          onSnapshot = onSnapshot,
          isSnapshotLoading = isSnapshotLoading,
          isFrameStepping = isFrameStepping,
          buttonColors = buttonColors,
        )
      }
    }
  }
}

@Composable
private fun FrameNavigationLandscape(
  currentFrame: Int,
  totalFrames: Int,
  timestamp: String,
  onPreviousFrame: () -> Unit,
  onPlayPause: () -> Unit,
  isPaused: Boolean,
  onNextFrame: () -> Unit,
  onSnapshot: () -> Unit,
  isSnapshotLoading: Boolean,
  isFrameStepping: Boolean,
  buttonColors: androidx.compose.material3.ButtonColors,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Left side: Frame and timestamp info
    FrameInfoDisplay(currentFrame, totalFrames, timestamp)

    // Right side: Control buttons
    ControlButtons(
      onPreviousFrame = onPreviousFrame,
      onPlayPause = onPlayPause,
      isPaused = isPaused,
      onNextFrame = onNextFrame,
      onSnapshot = onSnapshot,
      isSnapshotLoading = isSnapshotLoading,
      isFrameStepping = isFrameStepping,
      buttonColors = buttonColors,
    )
  }
}

@Composable
private fun FrameNavigationPortrait(
  currentFrame: Int,
  totalFrames: Int,
  timestamp: String,
  onPreviousFrame: () -> Unit,
  onPlayPause: () -> Unit,
  isPaused: Boolean,
  onNextFrame: () -> Unit,
  onSnapshot: () -> Unit,
  isSnapshotLoading: Boolean,
  isFrameStepping: Boolean,
  buttonColors: androidx.compose.material3.ButtonColors,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
  ) {
    // Frame and timestamp info
    FrameInfoDisplay(currentFrame, totalFrames, timestamp)

    // Control buttons
    ControlButtons(
      onPreviousFrame = onPreviousFrame,
      onPlayPause = onPlayPause,
      isPaused = isPaused,
      onNextFrame = onNextFrame,
      onSnapshot = onSnapshot,
      isSnapshotLoading = isSnapshotLoading,
      isFrameStepping = isFrameStepping,
      buttonColors = buttonColors,
    )
  }
}

@Composable
private fun FrameInfoDisplay(
  currentFrame: Int,
  totalFrames: Int,
  timestamp: String,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.player_frame_navigation_frame_label),
        style = MaterialTheme.typography.bodyMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text =
          if (totalFrames > 0) {
            "$currentFrame / $totalFrames"
          } else {
            "$currentFrame"
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = stringResource(R.string.player_frame_navigation_timestamp_label),
        style = MaterialTheme.typography.bodyMediumEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = timestamp,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun ControlButtons(
  onPreviousFrame: () -> Unit,
  onPlayPause: () -> Unit,
  isPaused: Boolean,
  onNextFrame: () -> Unit,
  onSnapshot: () -> Unit,
  isSnapshotLoading: Boolean,
  isFrameStepping: Boolean,
  buttonColors: androidx.compose.material3.ButtonColors,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Button(
      onClick = onPreviousFrame,
      modifier = Modifier.size(ComponentSize.containerHero),
      enabled = !isSnapshotLoading && !isFrameStepping,
      colors = buttonColors,
      contentPadding = PaddingValues(0.dp),
      shapes = ButtonDefaults.shapes(),
    ) {
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_fast_rewind_fill),
        contentDescription = stringResource(R.string.cd_frame_back),
        modifier = Modifier.size(MaterialTheme.spacing.larger),
      )
    }

    Button(
      onClick = onPlayPause,
      modifier = Modifier.size(ComponentSize.containerHero),
      enabled = !isSnapshotLoading && !isFrameStepping,
      colors = buttonColors,
      contentPadding = PaddingValues(0.dp),
      shapes = ButtonDefaults.shapes(),
    ) {
      Icon(
        if (isPaused) ImageVector.vectorResource(R.drawable.ic_sym_play_arrow_fill) else ImageVector.vectorResource(R.drawable.ic_sym_pause_fill),
        contentDescription = stringResource(if (isPaused) R.string.cd_play else R.string.cd_pause),
        modifier = Modifier.size(MaterialTheme.spacing.larger),
      )
    }

    Button(
      onClick = onNextFrame,
      modifier = Modifier.size(ComponentSize.containerHero),
      enabled = !isSnapshotLoading && !isFrameStepping,
      colors = buttonColors,
      contentPadding = PaddingValues(0.dp),
      shapes = ButtonDefaults.shapes(),
    ) {
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_fast_forward_fill),
        contentDescription = stringResource(R.string.cd_frame_forward),
        modifier = Modifier.size(MaterialTheme.spacing.larger),
      )
    }

    Button(
      onClick = onSnapshot,
      modifier = Modifier.size(ComponentSize.containerHero),
      enabled = !isSnapshotLoading && !isFrameStepping,
      colors = buttonColors,
      contentPadding = PaddingValues(0.dp),
      shapes = ButtonDefaults.shapes(),
    ) {
      if (isSnapshotLoading) {
        LoadingIndicator(
          modifier = Modifier.size(MaterialTheme.spacing.larger),
          color = MaterialTheme.colorScheme.primary,
        )
      } else {
        Icon(
          ImageVector.vectorResource(R.drawable.ic_sym_photo_camera_fill),
          contentDescription = stringResource(R.string.cd_take_snapshot),
          modifier = Modifier.size(MaterialTheme.spacing.larger),
        )
      }
    }
  }
}

@Composable
private fun FrameNavigationCardTitle(
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      stringResource(R.string.player_sheets_frame_navigation_title),
      style = MaterialTheme.typography.headlineMedium,
    )
    IconButton(onClose, shapes = IconButtonDefaults.shapes()) {
      Icon(
        ImageVector.vectorResource(R.drawable.ic_sym_close),
        stringResource(R.string.close),
        modifier = Modifier.size(MaterialTheme.spacing.larger),
      )
    }
  }
}

@Composable
private fun IncludeSubsToggle(
  includeSubs: Boolean,
  setIncludeSubs: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        // The whole row toggles, and the label becomes the switch's name for TalkBack.
        .toggleable(value = includeSubs, role = Role.Switch, onValueChange = setIncludeSubs)
        .heightIn(min = MaterialTheme.spacing.extraLarge)
        .padding(bottom = MaterialTheme.spacing.extraSmall),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Start,
  ) {
    Switch(
      checked = includeSubs,
      onCheckedChange = null,
    )
    Text(
      text = stringResource(R.string.player_sheets_frame_navigation_include_subtitles),
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.padding(start = MaterialTheme.spacing.smaller),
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

private val CardMaxWidth = 520.dp

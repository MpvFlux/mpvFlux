@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.browser.sheets

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetCard
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetGroup
import app.marlboroadvance.mpvex.presentation.components.SheetMessage
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryBadge
import app.marlboroadvance.mpvex.presentation.components.SheetProgressCard
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetSectionLabel
import app.marlboroadvance.mpvex.presentation.components.SheetSmallButton
import app.marlboroadvance.mpvex.presentation.components.SheetStatTile
import app.marlboroadvance.mpvex.presentation.components.SheetTileGrid
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.browser.dialogs.SheetActionRow
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.utils.media.AudioExtractionManager
import app.marlboroadvance.mpvex.utils.media.AudioExtractionManager.State
import app.marlboroadvance.mpvex.utils.media.AudioExtractor
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import app.marlboroadvance.mpvex.utils.storage.AudioFolderStore
import app.marlboroadvance.mpvex.utils.storage.VideoScanUtils
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * Opens the system folder picker (starting at Music) and stores the chosen folder as the
 * Extract audio output folder. Returns a function that launches the picker.
 */
@Composable
fun rememberAudioFolderPicker(onPicked: (Uri) -> Unit = {}): () -> Unit {
  val context = LocalContext.current
  val preferences = koinInject<BrowserPreferences>()
  val latestOnPicked by rememberUpdatedState(onPicked)
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    if (uri != null) {
      val previous = AudioFolderStore.parse(preferences.audioOutputTreeUri.get())
      AudioFolderStore.persist(context, uri, previous)
      preferences.audioOutputTreeUri.set(uri.toString())
      latestOnPicked(uri)
    }
  }
  return remember(launcher) { { launcher.launch(AudioFolderStore.musicFolderUri) } }
}

/** State a browser screen keeps for Extract audio. */
@Stable
class ExtractAudioController internal constructor(
  private val managerState: androidx.compose.runtime.State<State>,
) {
  /** Video whose sheet is open, or null. */
  var video by mutableStateOf<Video?>(null)

  /** True while an extraction runs or is being cancelled anywhere in the app (the button is disabled then). */
  val isRunning: Boolean get() = managerState.value.let { it is State.Running || it is State.Cancelling }

  /** Opens the sheet for [video] when it is a local file; returns true when opened. */
  fun open(video: Video?): Boolean {
    if (video == null || !video.canExtractAudio()) return false
    this.video = video
    return true
  }
}

@Composable
fun rememberExtractAudioController(): ExtractAudioController {
  val state = AudioExtractionManager.state.collectAsStateWithLifecycle()
  return remember(state) { ExtractAudioController(state) }
}

/** Only local files (MediaStore/file paths) can be extracted, not network streams. */
fun Video.canExtractAudio(): Boolean = uri.scheme == null || uri.scheme == "content" || uri.scheme == "file"

@Composable
fun ExtractAudioHost(controller: ExtractAudioController) {
  ExtractAudioHost(video = controller.video, onDismiss = { controller.video = null })
}

/**
 * Shows the Extract audio sheet for [video], and the progress/result of a running extraction
 * (also after rotation, when [video] is gone). Place once per screen.
 */
@Composable
fun ExtractAudioHost(
  video: Video?,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val state by AudioExtractionManager.state.collectAsStateWithLifecycle()

  // Delete a file left behind if the app was killed during an earlier extraction.
  SideEffect(Unit) { AudioExtractionManager.recoverInterrupted(context) }

  if (video == null && state is State.Idle) return

  ExtractAudioSheet(
    video = video,
    state = state,
    onDismiss = {
      AudioExtractionManager.reset()
      onDismiss()
    },
  )
}

private sealed interface ProbeResult {
  data object Loading : ProbeResult
  data class Ready(val tracks: List<AudioExtractor.AudioTrack>) : ProbeResult
  data object Failed : ProbeResult
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExtractAudioSheet(
  video: Video?,
  state: State,
  onDismiss: () -> Unit,
) {
  val busy = state is State.Running || state is State.Cancelling
  val latestBusy by rememberUpdatedState(busy)

  val sheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    // While extracting, the sheet can't be swiped away; it closes via Cancel or after finishing.
    confirmValueChange = { it != SheetValue.Hidden || !latestBusy },
  )

  ModalBottomSheet(
    containerColor = sheetContainerColor(),
    onDismissRequest = {
      // Back / tap outside while extracting pauses it and asks before stopping; while
      // stopping it does nothing.
      if (state is State.Running) AudioExtractionManager.pause() else if (!busy) onDismiss()
    },
    sheetState = sheetState,
  ) {
    SheetContent {
      when (state) {
        is State.Running ->
          if (state.paused) {
            StopConfirmContent(
              state = state,
              onKeepGoing = { AudioExtractionManager.resume() },
              onStop = { AudioExtractionManager.cancel() },
            )
          } else {
            RunningContent(state, onCancel = { AudioExtractionManager.pause() })
          }
        is State.Cancelling -> CancellingContent(state)
        is State.Cancelled -> CancelledContent(state)
        is State.Done -> DoneContent(state, onDismiss)
        is State.Error -> ErrorContent(state, onDismiss)
        State.Idle -> if (video != null) PickContent(video, onDismiss)
      }
    }
  }
}

/** Shown inside the sheet while the extraction is paused, waiting for "Keep going" or "Stop". */
@Composable
private fun StopConfirmContent(state: State.Running, onKeepGoing: () -> Unit, onStop: () -> Unit) {
  SheetTitleBar(
    title = stringResource(R.string.extract_audio_stop_title),
    subtitle = stringResource(R.string.extract_audio_stop_message),
    subtitleMaxLines = Int.MAX_VALUE,
    leading = { ErrorBadge(R.drawable.ic_sym_warning_fill) },
  )
  SheetProgressCard(
    title = state.videoName,
    detail = stringResource(R.string.extract_audio_paused),
    // The bar needs a value to stand still.
    progress = state.progress.coerceAtLeast(0f),
    paused = true,
  )
  SheetActionRow(
    cancelLabel = stringResource(R.string.extract_audio_keep_going),
    onCancel = onKeepGoing,
    confirmLabel = stringResource(R.string.extract_audio_stop),
    destructive = true,
    onConfirm = onStop,
  )
}

/** Red header badge for a warning or an error. */
@Composable
private fun ErrorBadge(@DrawableRes icon: Int) {
  SheetBadge(
    icon = icon,
    containerColor = MaterialTheme.colorScheme.errorContainer,
    contentColor = MaterialTheme.colorScheme.onErrorContainer,
    size = ComponentSize.containerLarge,
  )
}

@Composable
private fun PickContent(
  video: Video,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val preferences = koinInject<BrowserPreferences>()
  val treeValue by preferences.audioOutputTreeUri.collectAsState()
  val treeUri = remember(treeValue) { AudioFolderStore.parse(treeValue) }

  // Folder name + access check (off the main thread; re-run after every pick, because choosing
  // the same folder again restores access without changing [treeUri]).
  var folderPicks by remember { mutableIntStateOf(0) }
  val pickFolder = rememberAudioFolderPicker(onPicked = { folderPicks++ })
  var folderName by remember { mutableStateOf<String?>(null) }
  var folderOk by remember { mutableStateOf(false) }
  LaunchedEffect(treeUri, folderPicks) {
    val (ok, name) = withContext(Dispatchers.IO) {
      val ok = AudioFolderStore.hasAccess(context, treeUri)
      ok to if (ok && treeUri != null) AudioFolderStore.displayName(context, treeUri) else null
    }
    folderOk = ok
    folderName = name
  }

  var probe by remember(video.uri) { mutableStateOf<ProbeResult>(ProbeResult.Loading) }
  var selected by remember(video.uri) { mutableStateOf<AudioExtractor.AudioTrack?>(null) }
  LaunchedEffect(video.uri) {
    probe = withContext(Dispatchers.IO) {
      runCatching { ProbeResult.Ready(AudioExtractor.probe(context, video.uri)) }.getOrDefault(ProbeResult.Failed)
    }
    selected = (probe as? ProbeResult.Ready)?.tracks?.firstOrNull { it.isSupported }
  }

  val baseName = remember(video.displayName) { video.displayName.substringBeforeLast('.', video.displayName) }
  val tracks = (probe as? ProbeResult.Ready)?.tracks.orEmpty()
  val outputBaseName = selected?.let { outputBaseName(baseName, it, tracks.size) }

  SheetTitleBar(
    title = stringResource(R.string.extract_audio),
    subtitle = video.displayName,
    subtitleIcon = R.drawable.ic_sym_movie_fill,
    subtitleMaxLines = 2,
  )

  // Audio track
  when (val p = probe) {
    ProbeResult.Loading -> Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
      LoadingIndicator(modifier = Modifier.size(ComponentSize.container))
      Text(stringResource(R.string.extract_audio_reading_tracks), style = MaterialTheme.typography.bodyMedium)
    }

    ProbeResult.Failed -> SheetMessage(stringResource(R.string.extract_audio_read_failed), isError = true)

    is ProbeResult.Ready -> if (p.tracks.isEmpty()) {
      SheetMessage(stringResource(R.string.extract_audio_no_tracks), isError = true)
    } else {
      SheetSectionLabel(stringResource(R.string.extract_audio_track), first = true)
      SheetGroup(modifier = Modifier.selectableGroup()) {
        p.tracks.forEachIndexed { index, track ->
          TrackRow(
            track = track,
            index = index,
            count = p.tracks.size,
            // A single track needs no choice.
            action = if (p.tracks.size > 1) {
              SheetRowAction.Choice(selected = selected == track) { selected = track }
            } else {
              null
            },
          )
        }
      }
    }
  }

  // Where the file goes and what it is called
  val outputName = selected?.output?.let { output ->
    outputBaseName?.let { "${AudioFolderStore.sanitize(it)}.${output.extension}" }
  }
  val outputRows = if (outputName != null) 2 else 1
  SheetSectionLabel(stringResource(R.string.extract_audio_save_to))
  SheetGroup {
    SheetRow(
      title = folderName ?: stringResource(R.string.extract_audio_no_folder),
      titleStyle = MaterialTheme.typography.bodyLarge,
      supporting = if (!folderOk && treeUri != null) stringResource(R.string.extract_audio_folder_access_lost) else null,
      supportingColor = MaterialTheme.colorScheme.error,
      index = 0,
      count = outputRows,
      leading = { SheetBadge(R.drawable.ic_sym_folder_fill) },
      trailing = {
        SheetSmallButton(
          text = stringResource(if (folderOk) R.string.change else R.string.extract_audio_choose_folder),
          onClick = pickFolder,
        )
      },
    )
    if (outputName != null) {
      SheetRow(
        title = outputName,
        titleStyle = MaterialTheme.typography.bodyMedium,
        index = 1,
        count = outputRows,
        leading = { SheetBadge(R.drawable.ic_sym_music_note) },
      )
    }
  }

  SheetActionRow(
    confirmLabel = stringResource(R.string.extract_audio_action),
    confirmEnabled = folderOk && treeUri != null && selected?.isSupported == true,
    onCancel = onDismiss,
    onConfirm = {
      val track = selected
      val tree = treeUri
      if (track != null && tree != null) {
        AudioExtractionManager.start(
          context = context,
          videoUri = video.uri,
          videoName = video.displayName,
          track = track,
          outputBaseName = outputBaseName ?: baseName,
          treeUri = tree,
          onSuccess = { preferences.showAudioTab.set(true) },
        )
      }
    },
  )
}

@Composable
private fun RunningContent(state: State.Running, onCancel: () -> Unit) {
  SheetTitleBar(title = stringResource(R.string.extract_audio_extracting))
  SheetProgressCard(title = state.videoName, progress = state.progress.takeIf { it >= 0f })
  SheetSecondaryButton(
    text = stringResource(R.string.generic_cancel),
    onClick = onCancel,
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = MaterialTheme.spacing.medium),
  )
}

/** Shown from the moment Stop is confirmed until the partial file is deleted. */
@Composable
private fun CancellingContent(state: State.Cancelling) {
  SheetTitleBar(title = stringResource(R.string.extract_audio_stopping))
  SheetProgressCard(title = state.videoName, progress = null)
  SheetSecondaryButton(
    text = stringResource(R.string.generic_cancel),
    onClick = {},
    enabled = false,
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = MaterialTheme.spacing.medium),
  )
}

@Composable
private fun DoneContent(state: State.Done, onDismiss: () -> Unit) {
  val context = LocalContext.current

  SheetTitleBar(
    title = stringResource(R.string.extract_audio_done),
    // "M4A · AAC · Stereo · Japanese"
    subtitle = listOfNotNull(
      state.format,
      state.codec,
      state.channels.takeIf { it.isNotEmpty() },
      state.language,
    ).joinToString(" · "),
    subtitleMaxLines = 2,
    leading = { SheetPrimaryBadge(R.drawable.ic_sym_check_fill, size = ComponentSize.containerLarge) },
  )

  SheetGroup {
    SheetRow(
      title = state.fileName,
      titleStyle = MaterialTheme.typography.bodyMedium,
      index = 0,
      count = 2,
      leading = { SheetBadge(R.drawable.ic_sym_music_note) },
    )
    SheetRow(
      title = state.folderName,
      titleStyle = MaterialTheme.typography.bodyLarge,
      supporting = stringResource(R.string.extract_audio_info_folder),
      index = 1,
      count = 2,
      leading = { SheetBadge(R.drawable.ic_sym_folder_fill) },
    )
  }

  // Three headline numbers, shown side by side.
  val stats = listOfNotNull(
    state.sizeBytes.takeIf { it > 0 }
      ?.let { VideoScanUtils.formatFileSize(it) to R.string.extract_audio_info_size },
    state.durationUs.takeIf { it > 0 }
      ?.let { formatDuration(it) to R.string.extract_audio_info_duration },
    formatElapsed(context, state.elapsedMs) to R.string.extract_audio_info_time,
  )
  SheetTileGrid(
    count = stats.size,
    columns = stats.size,
    modifier = Modifier.padding(top = MaterialTheme.spacing.smaller),
  ) { index, shape, tileModifier ->
    val (value, label) = stats[index]
    SheetStatTile(value = value, label = stringResource(label), shape = shape, modifier = tileModifier)
  }

  SheetActionRow(
    cancelLabel = stringResource(R.string.close),
    onCancel = onDismiss,
    confirmLabel = stringResource(R.string.generic_open),
    confirmIcon = R.drawable.ic_sym_play_arrow_fill,
    onConfirm = {
      MediaUtils.playFile(state.fileUri, context, "extract_audio")
      onDismiss()
    },
  )
}

/** Result of a stopped extraction. No buttons: the sheet closes with the drag handle or back. */
@Composable
private fun CancelledContent(state: State.Cancelled) {
  SheetTitleBar(
    title = stringResource(R.string.extract_audio_stopped_title),
    subtitle = stringResource(R.string.extract_audio_stopped_message),
    subtitleMaxLines = Int.MAX_VALUE,
    leading = { SheetBadge(R.drawable.ic_sym_close, size = ComponentSize.containerLarge) },
  )
  SheetRow(
    title = state.videoName,
    titleStyle = MaterialTheme.typography.bodyLarge,
    leading = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_movie_fill), contentDescription = null) },
  )
}

/** "3:05" or "1:23:45". */
private fun formatDuration(us: Long): String {
  val totalSeconds = us / 1_000_000
  val h = totalSeconds / 3600
  val m = (totalSeconds % 3600) / 60
  val s = totalSeconds % 60
  return if (h > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s) else String.format(Locale.getDefault(), "%d:%02d", m, s)
}

/** "<1 s", "42 s" or "2 min 5 s". */
private fun formatElapsed(context: Context, ms: Long): String {
  val seconds = ms / 1000
  return when {
    seconds < 1 -> context.getString(R.string.audio_extract_elapsed_under_second)
    seconds < 60 -> context.getString(R.string.audio_extract_elapsed_seconds, seconds)
    else -> context.getString(R.string.audio_extract_elapsed_minutes_seconds, seconds / 60, seconds % 60)
  }
}

@Composable
private fun ErrorContent(state: State.Error, onDismiss: () -> Unit) {
  SheetTitleBar(
    title = stringResource(R.string.extract_audio),
    leading = { ErrorBadge(R.drawable.ic_sym_error_fill) },
  )
  SheetCard { Text(state.message, style = MaterialTheme.typography.bodyLarge) }
  SheetSecondaryButton(
    text = stringResource(R.string.close),
    onClick = onDismiss,
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = MaterialTheme.spacing.medium),
  )
}

/** An audio track: "Japanese" over "Track 1 · AAC · Stereo". */
@Composable
private fun TrackRow(track: AudioExtractor.AudioTrack, index: Int, count: Int, action: SheetRowAction?) {
  val number = stringResource(R.string.extract_audio_track_number, track.number)
  val details = listOfNotNull(
    number.takeIf { track.languageLabel != null },
    track.codecLabel,
    track.channelsLabel.takeIf { it.isNotEmpty() },
  ).joinToString(" · ")
  val problem = when (track.unsupportedReason) {
    AudioExtractor.UnsupportedReason.NEEDS_ANDROID_10 ->
      stringResource(R.string.extract_audio_needs_android_10, track.codecLabel)
    AudioExtractor.UnsupportedReason.FORMAT ->
      stringResource(R.string.extract_audio_format_unsupported, track.codecLabel)
    null -> null
  }
  SheetRow(
    title = track.languageLabel ?: number,
    supporting = problem ?: details,
    supportingColor = if (problem != null) MaterialTheme.colorScheme.error else Color.Unspecified,
    index = index,
    count = count,
    enabled = track.isSupported,
    action = action,
  )
}

/** "Video" for a single audio track, "Video (Japanese)" or "Video (track 2)" otherwise. */
private fun outputBaseName(baseName: String, track: AudioExtractor.AudioTrack, trackCount: Int): String {
  if (trackCount <= 1) return baseName
  val suffix = track.languageLabel ?: "track ${track.number}"
  return "$baseName ($suffix)"
}

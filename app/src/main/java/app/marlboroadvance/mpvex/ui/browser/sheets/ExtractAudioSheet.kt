@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.marlboroadvance.mpvex.ui.browser.sheets

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.domain.media.model.Video
import app.marlboroadvance.mpvex.preferences.BrowserPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.utils.media.AudioExtractionManager
import app.marlboroadvance.mpvex.utils.media.AudioExtractionManager.State
import app.marlboroadvance.mpvex.utils.media.AudioExtractor
import app.marlboroadvance.mpvex.utils.media.MediaUtils
import app.marlboroadvance.mpvex.utils.storage.AudioFolderStore
import app.marlboroadvance.mpvex.utils.storage.VideoScanUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.util.Locale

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
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(start = MaterialTheme.spacing.large, end = MaterialTheme.spacing.large, bottom = MaterialTheme.spacing.medium),
    ) {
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
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(ComponentSize.containerLarge)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.errorContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(ImageVector.vectorResource(R.drawable.ic_sym_warning_fill), contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
    }
    Spacer(Modifier.width(MaterialTheme.spacing.medium))
    Column(Modifier.weight(1f)) {
      Text(stringResource(R.string.extract_audio_stop_title), style = MaterialTheme.typography.titleLarge)
      Text(
        text = state.videoName,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
  Text(
    text = stringResource(R.string.extract_audio_stop_message),
    style = MaterialTheme.typography.bodyMedium,
    modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
  )
  // The wave is held still so the bar reads as paused.
  if (state.progress >= 0f) {
    LinearWavyProgressIndicator(
      progress = { state.progress },
      modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.medium),
      waveSpeed = 0.dp,
    )
  }
  Text(
    text = if (state.progress >= 0f) {
      stringResource(R.string.extract_audio_paused_at, (state.progress * 100).toInt())
    } else {
      stringResource(R.string.extract_audio_paused)
    },
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(top = MaterialTheme.spacing.smaller),
  )
  Spacer(Modifier.height(MaterialTheme.spacing.large))
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller, Alignment.End),
  ) {
    TextButton(onClick = onKeepGoing, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.extract_audio_keep_going)) }
    Button(
      onClick = onStop,
      colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
      ),
      shapes = ButtonDefaults.shapes(),
    ) { Text(stringResource(R.string.extract_audio_stop)) }
  }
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

  // Folder name + access check (off the main thread; re-run when the folder changes).
  var folderName by remember { mutableStateOf<String?>(null) }
  var folderOk by remember { mutableStateOf(false) }
  LaunchedEffect(treeUri) {
    val (ok, name) = withContext(Dispatchers.IO) {
      val ok = AudioFolderStore.hasAccess(context, treeUri)
      ok to if (ok && treeUri != null) AudioFolderStore.displayName(context, treeUri) else null
    }
    folderOk = ok
    folderName = name
  }
  val pickFolder = rememberAudioFolderPicker()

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

  Text(
    text = stringResource(R.string.extract_audio),
    style = MaterialTheme.typography.titleLarge,
  )
  Text(
    text = video.displayName,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
  )

  // Save to
  SectionLabel(stringResource(R.string.extract_audio_save_to))
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Icon(
      ImageVector.vectorResource(R.drawable.ic_sym_folder_fill),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.width(MaterialTheme.spacing.small))
    Column(Modifier.weight(1f)) {
      Text(
        text = folderName ?: stringResource(R.string.extract_audio_no_folder),
        style = MaterialTheme.typography.bodyLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!folderOk && treeUri != null) {
        Text(
          text = stringResource(R.string.extract_audio_folder_access_lost),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
    }
    TextButton(onClick = pickFolder, shapes = ButtonDefaults.shapes()) {
      Text(stringResource(if (folderOk) R.string.change else R.string.extract_audio_choose_folder))
    }
  }

  // Audio track
  when (val p = probe) {
    ProbeResult.Loading -> Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(top = MaterialTheme.spacing.large),
    ) {
      LoadingIndicator(modifier = Modifier.size(IconSize.extraLarge))
      Spacer(Modifier.width(MaterialTheme.spacing.small))
      Text(stringResource(R.string.extract_audio_reading_tracks), style = MaterialTheme.typography.bodyMedium)
    }

    ProbeResult.Failed -> ErrorLine(stringResource(R.string.extract_audio_read_failed))

    is ProbeResult.Ready -> when {
      p.tracks.isEmpty() -> ErrorLine(stringResource(R.string.extract_audio_no_tracks))
      p.tracks.size == 1 -> {
        val track = p.tracks.first()
        SectionLabel(stringResource(R.string.extract_audio_track))
        TrackText(track, context)
      }
      else -> {
        SectionLabel(stringResource(R.string.extract_audio_track))
        Column(Modifier.selectableGroup()) {
          p.tracks.forEach { track ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .selectable(
                  selected = selected == track,
                  enabled = track.isSupported,
                  role = Role.RadioButton,
                  onClick = { selected = track },
                )
                .heightIn(min = ComponentSize.containerLarge)
                .padding(vertical = MaterialTheme.spacing.extraSmall),
            ) {
              RadioButton(selected = selected == track, onClick = null, enabled = track.isSupported)
              Spacer(Modifier.width(MaterialTheme.spacing.small))
              TrackText(track, context, Modifier.weight(1f))
            }
          }
        }
      }
    }
  }

  // Output file
  if (selected != null && outputBaseName != null) {
    SectionLabel(stringResource(R.string.extract_audio_output))
    Text(
      text = "${AudioFolderStore.sanitize(outputBaseName)}.${selected!!.output!!.extension}",
      style = MaterialTheme.typography.bodyLarge,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }

  Spacer(Modifier.height(MaterialTheme.spacing.large))
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller, Alignment.End),
  ) {
    TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.generic_cancel)) }
    Button(
      enabled = folderOk && treeUri != null && selected?.isSupported == true,
      onClick = {
        val track = selected ?: return@Button
        val tree = treeUri ?: return@Button
        AudioExtractionManager.start(
          context = context,
          videoUri = video.uri,
          videoName = video.displayName,
          track = track,
          outputBaseName = outputBaseName ?: baseName,
          treeUri = tree,
          onSuccess = { preferences.showAudioTab.set(true) },
        )
      },
      shapes = ButtonDefaults.shapes(),
    ) {
      Text(stringResource(R.string.extract_audio_action))
    }
  }
}

@Composable
private fun RunningContent(state: State.Running, onCancel: () -> Unit) {
  Text(stringResource(R.string.extract_audio_extracting), style = MaterialTheme.typography.titleLarge)
  Text(
    text = state.videoName,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall, bottom = MaterialTheme.spacing.large),
  )
  if (state.progress >= 0f) {
    LinearWavyProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
    Text(
      text = "${(state.progress * 100).toInt()}%",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = MaterialTheme.spacing.smaller),
    )
  } else {
    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
  }
  Spacer(Modifier.height(MaterialTheme.spacing.medium))
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
    TextButton(onClick = onCancel, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.generic_cancel)) }
  }
}

/** Shown from the moment Stop is confirmed until the partial file is deleted. */
@Composable
private fun CancellingContent(state: State.Cancelling) {
  Text(stringResource(R.string.extract_audio_stopping), style = MaterialTheme.typography.titleLarge)
  Text(
    text = state.videoName,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall, bottom = MaterialTheme.spacing.large),
  )
  LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
  Spacer(Modifier.height(MaterialTheme.spacing.medium))
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
    TextButton(onClick = {}, enabled = false, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.generic_cancel)) }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DoneContent(state: State.Done, onDismiss: () -> Unit) {
  val context = LocalContext.current

  val sizeLabel = stringResource(R.string.extract_audio_info_size)
  val durationLabel = stringResource(R.string.extract_audio_info_duration)
  val timeLabel = stringResource(R.string.extract_audio_info_time)
  val sourceLabel = stringResource(R.string.extract_audio_info_source)
  val folderLabel = stringResource(R.string.extract_audio_info_folder)

  // Icons can only be loaded in composition, not inside remember.
  val sizeIcon = ImageVector.vectorResource(R.drawable.ic_sym_storage_fill)
  val durationIcon = ImageVector.vectorResource(R.drawable.ic_sym_schedule_fill)
  val timeIcon = ImageVector.vectorResource(R.drawable.ic_sym_timer_fill)
  // Three headline numbers, shown side by side.
  val stats = remember(state) {
    listOfNotNull(
      state.sizeBytes.takeIf { it > 0 }
        ?.let { StatItem(sizeIcon, sizeLabel, VideoScanUtils.formatFileSize(it)) },
      state.durationUs.takeIf { it > 0 }
        ?.let { StatItem(durationIcon, durationLabel, formatDuration(it)) },
      StatItem(timeIcon, timeLabel, formatElapsed(context, state.elapsedMs)),
    )
  }
  // Format details as small chips: "M4A · AAC", "Stereo", "Japanese".
  val chips = remember(state) {
    listOfNotNull(
      "${state.format} · ${state.codec}",
      state.channels.takeIf { it.isNotEmpty() },
      state.language,
    )
  }

  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(ComponentSize.containerLarge)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(ImageVector.vectorResource(R.drawable.ic_sym_check_fill), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
    Spacer(Modifier.width(MaterialTheme.spacing.medium))
    Column(Modifier.weight(1f)) {
      Text(stringResource(R.string.extract_audio_done), style = MaterialTheme.typography.titleLarge)
      Text(
        text = state.fileName,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }

  Row(
    modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.large),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    stats.forEach { StatTile(it, Modifier.weight(1f)) }
  }

  FlowRow(
    modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.small),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
  ) {
    chips.forEach { label ->
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.secondaryContainer)
          .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall),
      )
    }
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = MaterialTheme.spacing.small)
      .clip(MaterialTheme.shapes.large)
      .background(MaterialTheme.colorScheme.surfaceContainerHighest)
      .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
  ) {
    DetailLine(ImageVector.vectorResource(R.drawable.ic_sym_video_file_fill), sourceLabel, state.videoName)
    DetailLine(ImageVector.vectorResource(R.drawable.ic_sym_folder_fill), folderLabel, state.folderName)
  }

  Spacer(Modifier.height(MaterialTheme.spacing.large))
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller, Alignment.End),
  ) {
    TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.close)) }
    Button(onClick = {
      MediaUtils.playFile(state.fileUri, context, "extract_audio")
      onDismiss()
    }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.generic_open)) }
  }
}

/** Result of a stopped extraction. No buttons: the sheet closes with the drag handle or back. */
@Composable
private fun CancelledContent(state: State.Cancelled) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(ComponentSize.containerLarge)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.secondaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(ImageVector.vectorResource(R.drawable.ic_sym_close), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
    Spacer(Modifier.width(MaterialTheme.spacing.medium))
    Column(Modifier.weight(1f)) {
      Text(stringResource(R.string.extract_audio_stopped_title), style = MaterialTheme.typography.titleLarge)
      Text(
        text = state.videoName,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
  Text(
    text = stringResource(R.string.extract_audio_stopped_message),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.smaller),
  )
}

private data class StatItem(val icon: ImageVector, val label: String, val value: String)

@Composable
private fun StatTile(item: StatItem, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier
      .clip(MaterialTheme.shapes.large)
      .background(MaterialTheme.colorScheme.surfaceContainerHighest)
      .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.small),
  ) {
    Icon(
      item.icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(IconSize.small),
    )
    Text(
      text = item.value,
      style = MaterialTheme.typography.titleMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = MaterialTheme.spacing.smaller),
    )
    Text(
      text = item.label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
  }
}

@Composable
private fun DetailLine(icon: ImageVector, label: String, value: String) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(IconSize.small))
    Spacer(Modifier.width(MaterialTheme.spacing.small))
    Column(Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(text = value, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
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
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(ImageVector.vectorResource(R.drawable.ic_sym_error_fill), contentDescription = null, tint = MaterialTheme.colorScheme.error)
    Spacer(Modifier.width(MaterialTheme.spacing.small))
    Text(stringResource(R.string.extract_audio), style = MaterialTheme.typography.titleLarge)
  }
  Text(
    text = state.message,
    style = MaterialTheme.typography.bodyMedium,
    modifier = Modifier.padding(top = MaterialTheme.spacing.small),
  )
  Spacer(Modifier.height(MaterialTheme.spacing.large))
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
    TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.close)) }
  }
}

@Composable
private fun SectionLabel(text: String) {
  HorizontalDivider(modifier = Modifier.padding(top = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.small))
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(bottom = MaterialTheme.spacing.smaller),
  )
}

@Composable
private fun ErrorLine(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.padding(top = MaterialTheme.spacing.large),
  )
}

@Composable
private fun TrackText(track: AudioExtractor.AudioTrack, context: Context, modifier: Modifier = Modifier) {
  Column(modifier) {
    Text(
      text = trackTitle(track, context),
      style = MaterialTheme.typography.bodyLarge,
      color = if (track.isSupported) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    track.unsupportedReason?.let { reason ->
      Text(
        text = when (reason) {
          AudioExtractor.UnsupportedReason.NEEDS_ANDROID_10 -> stringResource(R.string.extract_audio_needs_android_10, track.codecLabel)
          AudioExtractor.UnsupportedReason.FORMAT -> stringResource(R.string.extract_audio_format_unsupported, track.codecLabel)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }
  }
}

private fun trackTitle(track: AudioExtractor.AudioTrack, context: Context): String =
  listOfNotNull(
    context.getString(R.string.extract_audio_track_number, track.number),
    track.languageLabel,
    track.codecLabel,
    track.channelsLabel.takeIf { it.isNotEmpty() },
  ).joinToString(" · ")

/** "Video" for a single audio track, "Video (Japanese)" or "Video (track 2)" otherwise. */
private fun outputBaseName(baseName: String, track: AudioExtractor.AudioTrack, trackCount: Int): String {
  if (trackCount <= 1) return baseName
  val suffix = track.languageLabel ?: "track ${track.number}"
  return "$baseName ($suffix)"
}

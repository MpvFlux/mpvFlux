package app.marlboroadvance.mpvex.ui.preferences

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.window.DialogProperties
import androidx.documentfile.provider.DocumentFile
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.database.MpvExDatabase
import app.marlboroadvance.mpvex.preferences.AdvancedPreferences
import app.marlboroadvance.mpvex.preferences.SettingsManager
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.ConfirmDialog
import app.marlboroadvance.mpvex.presentation.crash.CrashActivity
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.theme.SettingsAccent
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.utils.history.RecentlyPlayedOps
import app.marlboroadvance.mpvex.utils.media.OpenDocumentTreeContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object AdvancedPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val navigator = rememberNavigator()
    val preferences = koinInject<AdvancedPreferences>()
    val subtitlesPreferences = koinInject<SubtitlesPreferences>()
    val settingsManager = koinInject<SettingsManager>()
    val scope = rememberCoroutineScope()
    // Errors use the app snackbar (themed) instead of a Toast.
    val feedback = rememberActionFeedbackState()
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var importStats by remember { mutableStateOf<SettingsManager.ImportStats?>(null) }
    var exportStats by remember { mutableStateOf<SettingsManager.ExportStats?>(null) }
    
    val clearedHistoryMsg = stringResource(R.string.pref_advanced_cleared_playback_history)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) { uri ->
        uri?.let {
          scope.launch {
            settingsManager.exportSettings(it).fold(
              onSuccess = { stats -> exportStats = stats; showExportDialog = true },
              onFailure = { error -> feedback.show(context.getString(R.string.export_failed, error.message.orEmpty()), isError = true) },
            )
          }
        }
      }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
          scope.launch {
            settingsManager.importSettings(it).fold(
              onSuccess = { stats -> importStats = stats; showImportDialog = true },
              onFailure = { error -> feedback.show(context.getString(R.string.import_failed, error.message.orEmpty()), isError = true) },
            )
          }
        }
      }

    if (showExportDialog && exportStats != null) {
      AlertDialog(
        onDismissRequest = { showExportDialog = false },
        title = { Text(stringResource(R.string.dialog_export_complete)) },
        text = { Text(stringResource(R.string.dialog_export_success, exportStats?.totalExported ?: 0), style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TextButton(onClick = { showExportDialog = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.generic_ok)) } },
        shape = MaterialTheme.shapes.extraLarge
      )
    }

    if (showImportDialog && importStats != null) {
      AlertDialog(
        // Non-dismissible: the user must restart so imported settings take effect.
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.dialog_import_complete)) },
        text = {
          Text(
            stringResource(
              R.string.import_result,
              importStats?.imported.toString(),
              importStats?.failed.toString(),
              importStats?.version.toString(),
            ),
            style = MaterialTheme.typography.bodyMedium
          )
        },
        confirmButton = { TextButton(onClick = { restartApp(context) }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.generic_restart)) } },
        shape = MaterialTheme.shapes.extraLarge
      )
    }

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_advanced)) },
      onBack = navigator::goBack,
    ) { padding ->
      val locationPicker = rememberLauncherForActivityResult(OpenDocumentTreeContract()) { uri ->
          if (uri == null) return@rememberLauncherForActivityResult
          val flags = Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
          context.contentResolver.takePersistableUriPermission(uri, flags)
          preferences.mpvConfStorageUri.set(uri.toString())
          subtitlesPreferences.subtitleSaveFolder.set("")

          scope.launch(Dispatchers.IO) {
            val _ = runCatching {
              val tree = DocumentFile.fromTreeUri(context, uri)
              if (tree != null && tree.exists() && tree.canWrite()) {
                listOf("fonts", "subtitles", "script-opts", "scripts", "shaders").forEach { name ->
                  if (tree.listFiles().none { it.isDirectory && it.name?.equals(name, ignoreCase = true) == true }) {
                    tree.createDirectory(name)
                  }
                }
                if (tree.listFiles().none { it.isFile && it.name?.equals("mpv.conf", ignoreCase = true) == true }) {
                  tree.createFile("application/octet-stream", "mpv.conf")
                }
                withContext(Dispatchers.Main) { feedback.show(context.getString(R.string.mpv_directory_ready)) }
              }
            }
          }
        }
      val mpvConfStorageLocation by preferences.mpvConfStorageUri.collectAsState()
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding)
      ) {
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_backup_restore)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = MaterialTheme.spacing.small),
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
            ) {
              BackupTile(
                title = stringResource(R.string.pref_export_settings_title),
                summary = stringResource(R.string.pref_export_settings_summary),
                icon = R.drawable.ic_sym_file_upload_fill,
                onClick = { exportLauncher.launch(settingsManager.getDefaultExportFilename()) },
              )
              BackupTile(
                title = stringResource(R.string.pref_import_settings_title),
                summary = stringResource(R.string.pref_import_settings_summary),
                icon = R.drawable.ic_sym_file_download_fill,
                onClick = { importLauncher.launch(arrayOf("text/xml", "application/xml", "*/*")) },
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_mpv_configuration)) {
            PreferenceCard {
              // Read again each time the page shows, so an edit is reflected on the way back.
              val mpvConf = remember { preferences.mpvConf.get() }
              val inputConf = remember { preferences.inputConf.get() }
              val hasFolder = mpvConfStorageLocation.isNotBlank()

              PreferenceItem(
                title = stringResource(R.string.pref_advanced_mpv_conf_storage_location),
                summary = if (hasFolder) {
                  getSimplifiedPathFromUri(mpvConfStorageLocation)
                } else {
                  stringResource(R.string.pref_advanced_no_folder)
                },
                icon = R.drawable.ic_sym_folder_fill,
                onClick = { locationPicker.launch(null) },
                trailingContent = if (hasFolder) {
                  {
                    IconButton(onClick = { preferences.mpvConfStorageUri.delete() }, shapes = IconButtonDefaults.shapes()) {
                      Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_close),
                        contentDescription = stringResource(R.string.pref_advanced_clear_folder),
                      )
                    }
                  }
                } else {
                  null
                },
              )

              PreferenceItem(
                title = ConfigEditorScreen.ConfigType.MPV_CONF.fileName,
                summary = configSummary(mpvConf),
                icon = R.drawable.ic_sym_description_fill,
                onClick = { navigator.navigate(ConfigEditorScreen(ConfigEditorScreen.ConfigType.MPV_CONF)) },
                trailing = PreferenceTrailing.Page,
              )

              PreferenceItem(
                title = ConfigEditorScreen.ConfigType.INPUT_CONF.fileName,
                summary = configSummary(inputConf),
                icon = R.drawable.ic_sym_description_fill,
                onClick = { navigator.navigate(ConfigEditorScreen(ConfigEditorScreen.ConfigType.INPUT_CONF)) },
                trailing = PreferenceTrailing.Page,
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_history)) {
            PreferenceCard {
              val mpvexDatabase = koinInject<MpvExDatabase>()
              var isConfirmDialogShown by rememberSaveable { mutableStateOf(false) }

              val enableRecentlyPlayed by preferences.enableRecentlyPlayed.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_advanced_keep_recently_played_title),
                value = enableRecentlyPlayed,
                onValueChange = { preferences.enableRecentlyPlayed.set(it) },
                icon = R.drawable.ic_sym_history,
                summary = stringResource(R.string.pref_advanced_enable_recently_played_summary),
              )

              PreferenceItem(
                title = stringResource(R.string.pref_advanced_clear_playback_history),
                summary = stringResource(R.string.pref_clear_history_summary),
                icon = R.drawable.ic_sym_delete_fill,
                destructive = true,
                onClick = { isConfirmDialogShown = true },
              )

              if (isConfirmDialogShown) {
                ConfirmDialog(
                  stringResource(R.string.pref_advanced_clear_playback_history_confirm_title),
                  stringResource(R.string.pref_advanced_clear_playback_history_confirm_subtitle),
                  confirmLabel = stringResource(R.string.pref_storage_clear),
                  onConfirm = {
                    scope.launch(Dispatchers.IO) {
                      runCatching {
                        mpvexDatabase.videoDataDao().clearAllPlaybackStates()
                        RecentlyPlayedOps.clearAll()
                      }.onSuccess {
                        withContext(Dispatchers.Main) {
                          isConfirmDialogShown = false
                          feedback.show(clearedHistoryMsg)
                        }
                      }
                    }
                  },
                  onCancel = { isConfirmDialogShown = false },
                )
              }
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_section_logging)) {
            PreferenceCard {
              val activity = LocalActivity.current!!
              val clipboard = LocalClipboard.current
              PreferenceItem(
                title = stringResource(R.string.pref_advanced_dump_logs_title),
                summary = stringResource(R.string.pref_advanced_dump_logs_summary),
                icon = R.drawable.ic_sym_share_fill,
                onClick = {
                  scope.launch(Dispatchers.IO) {
                    val deviceInfo = CrashActivity.collectDeviceInfo()
                    val logcat = CrashActivity.collectLogcat()
                    val logs = CrashActivity.concatLogs(deviceInfo, null, logcat)
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Logs", logs)))
                    CrashActivity.shareLogs(deviceInfo, null, logcat, activity)
                  }
                },
              )

              val verboseLogging by preferences.verboseLogging.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_advanced_verbose_logging_title),
                value = verboseLogging,
                onValueChange = { preferences.verboseLogging.set(it) },
                icon = R.drawable.ic_sym_bug_report_fill,
                summary = stringResource(R.string.pref_advanced_verbose_logging_summary),
              )
            }
          }
        }
      }
    }
  }
}

/** One half of the backup section: save the settings to a file, or read them from one. */
@Composable
private fun RowScope.BackupTile(
  title: String,
  summary: String,
  @DrawableRes icon: Int,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = MaterialTheme.shapes.largeIncreased,
    color = preferenceCardColor(),
    modifier = Modifier.weight(1f).fillMaxHeight(),
  ) {
    Column(Modifier.padding(MaterialTheme.spacing.medium)) {
      PreferenceIcon(ImageVector.vectorResource(icon), SettingsAccent.Player)
      Spacer(Modifier.height(MaterialTheme.spacing.small))
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = summary,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** "12 lines", or a not-configured hint for an empty file. */
@Composable
private fun configSummary(content: String): String {
    val lines = content.lines().count { it.isNotBlank() }
    return if (lines == 0) {
        stringResource(R.string.pref_advanced_conf_not_set)
    } else {
        pluralStringResource(R.plurals.pref_advanced_conf_lines, lines, lines)
    }
}

private fun getSimplifiedPathFromUri(uriString: String): String {
    val uri = Uri.parse(uriString)
    return uri.path?.let { path ->
        if (path.contains(":")) {
            path.substringAfterLast(":")
        } else {
            path
        }
    } ?: uriString
}

/** Relaunches the app in a fresh process so imported settings are reloaded from storage. */
private fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        ?: return
    context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}

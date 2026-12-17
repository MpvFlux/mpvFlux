package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.IconButton
import app.marlboroadvance.mpvex.ui.theme.SettingsAccent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.util.fastJoinToString
import androidx.core.net.toUri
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
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.utils.history.RecentlyPlayedOps
import app.marlboroadvance.mpvex.utils.media.OpenDocumentTreeContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import org.koin.compose.koinInject

@Serializable
object AdvancedPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    val preferences = koinInject<AdvancedPreferences>()
    val subtitlesPreferences = koinInject<SubtitlesPreferences>()
    val settingsManager = koinInject<SettingsManager>()
    val scope = rememberCoroutineScope()
    // Errors use the app snackbar (themed) instead of a Toast.
    val feedback = rememberActionFeedbackState()
    var showImportDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var importStats by remember { mutableStateOf<SettingsManager.ImportStats?>(null) }
    var exportStats by remember { mutableStateOf<SettingsManager.ExportStats?>(null) }
    
    val clearedHistoryMsg = stringResource(R.string.pref_advanced_cleared_playback_history)
    // Read in composition: drawables cannot be loaded from callbacks.
    val errorIcon = ImageVector.vectorResource(R.drawable.ic_sym_error_fill)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) { uri ->
        uri?.let {
          scope.launch {
            settingsManager.exportSettings(it).fold(
              onSuccess = { stats -> exportStats = stats; showExportDialog = true },
              onFailure = { error -> feedback.show(context.getString(R.string.export_failed, error.message.orEmpty()), errorIcon, isError = true) },
            )
          }
        }
      }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
          scope.launch {
            settingsManager.importSettings(it).fold(
              onSuccess = { stats -> importStats = stats; showImportDialog = true },
              onFailure = { error -> feedback.show(context.getString(R.string.import_failed, error.message.orEmpty()), errorIcon, isError = true) },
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
      onBack = backStack::removeLastOrNull,
    ) { padding ->
      ProvidePreferenceLocals {
        val locationPicker = rememberLauncherForActivityResult(OpenDocumentTreeContract()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            val flags = Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            preferences.mpvConfStorageUri.set(uri.toString())
            subtitlesPreferences.subtitleSaveFolder.set("")

            scope.launch(Dispatchers.IO) {
              runCatching {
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
                  withContext(Dispatchers.Main) { Toast.makeText(context, context.getString(R.string.mpv_directory_ready), Toast.LENGTH_SHORT).show() }
                }
              }
            }
          }
        val mpvConfStorageLocation by preferences.mpvConfStorageUri.collectAsState()
        LazyColumn(
          modifier = Modifier.fillMaxSize().readableContentWidth(),
          contentPadding = preferenceListContentPadding(padding)
        ) {
          item {
            PreferenceSection(title = stringResource(R.string.pref_section_backup_restore)) {
              PreferenceCard {
                PreferenceItem(
                  title = stringResource(R.string.pref_export_settings_title),
                  summary = stringResource(R.string.pref_export_settings_summary),
                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_file_upload_fill), SettingsAccent.Advanced) },
                  onClick = { exportLauncher.launch(settingsManager.getDefaultExportFilename()) },
                )
                PreferenceItem(
                  title = stringResource(R.string.pref_import_settings_title),
                  summary = stringResource(R.string.pref_import_settings_summary),
                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_file_download_fill), SettingsAccent.Advanced) },
                  onClick = { importLauncher.launch(arrayOf("text/xml", "application/xml", "*/*")) },
                )
              }
            }
          }
          
          item {
            PreferenceSection(title = stringResource(R.string.pref_section_mpv_configuration)) {
              PreferenceCard {
                var mpvConf by remember { mutableStateOf(preferences.mpvConf.get()) }
                var inputConf by remember { mutableStateOf(preferences.inputConf.get()) }

                Preference(
                  title = { Text(text = stringResource(R.string.pref_advanced_mpv_conf_storage_location)) },
                  summary = {
                    Text(
                      text = if (mpvConfStorageLocation.isNotBlank()) {
                        getSimplifiedPathFromUri(mpvConfStorageLocation)
                      } else {
                        stringResource(R.string.pref_advanced_no_folder)
                      },
                    )
                  },
                  onClick = { locationPicker.launch(null) },
                  trailingContent = {
                    val canClear = mpvConfStorageLocation.isNotBlank()
                    IconButton(onClick = { preferences.mpvConfStorageUri.delete() }, enabled = canClear, shapes = IconButtonDefaults.shapes()) {
                      Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_close),
                        contentDescription = stringResource(R.string.pref_advanced_clear_folder),
                        // The button's own content color dims it when there is nothing to clear.
                        tint = if (canClear) MaterialTheme.colorScheme.error else LocalContentColor.current,
                      )
                    }
                  },
                )


                PreferenceItem(
                  title = stringResource(R.string.pref_advanced_mpv_conf),
                  summary = configSummary(mpvConf),
                  onClick = { backStack.add(ConfigEditorScreen(ConfigEditorScreen.ConfigType.MPV_CONF)) },
                )


                PreferenceItem(
                  title = stringResource(R.string.pref_advanced_input_conf),
                  summary = configSummary(inputConf),
                  onClick = { backStack.add(ConfigEditorScreen(ConfigEditorScreen.ConfigType.INPUT_CONF)) },
                )
              }
            }
          }
          
          item {
            PreferenceSection(title = stringResource(R.string.pref_section_history)) {
              PreferenceCard {
                val mpvexDatabase = koinInject<MpvExDatabase>()
                val enableRecentlyPlayed by preferences.enableRecentlyPlayed.collectAsState()
                var isConfirmDialogShown by remember { mutableStateOf(false) }

                SwitchPreference(
                  value = enableRecentlyPlayed,
                  onValueChange = preferences.enableRecentlyPlayed::set,
                  title = { Text(text = stringResource(R.string.pref_advanced_enable_recently_played_title)) },
                  summary = { Text(text = stringResource(R.string.pref_advanced_enable_recently_played_summary)) },
                )


                PreferenceItem(
                  title = stringResource(R.string.pref_advanced_clear_playback_history),
                  summary = stringResource(R.string.pref_clear_history_summary),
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
                            Toast.makeText(context, clearedHistoryMsg, Toast.LENGTH_SHORT).show()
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
          
          item {
            PreferenceSection(title = stringResource(R.string.pref_section_logging)) {
              PreferenceCard {
                val activity = LocalActivity.current!!
                val clipboard = LocalClipboard.current
                val verboseLogging by preferences.verboseLogging.collectAsState()

                SwitchPreference(
                  value = verboseLogging,
                  onValueChange = preferences.verboseLogging::set,
                  title = { Text(text = stringResource(R.string.pref_advanced_verbose_logging_title)) },
                  summary = { Text(text = stringResource(R.string.pref_advanced_verbose_logging_summary)) },
                )


                PreferenceItem(
                  title = stringResource(R.string.pref_advanced_dump_logs_title),
                  summary = stringResource(R.string.pref_advanced_dump_logs_summary),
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
              }
            }
          }
        }
      }
    }
  }
}

/** "12 lines · tap to edit", or a not-configured hint for an empty file. */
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

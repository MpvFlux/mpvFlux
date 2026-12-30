package app.marlboroadvance.mpvex.ui.preferences

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontFamily
import androidx.documentfile.provider.DocumentFile
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PreferredLanguage
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetSmallButton
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetRowShapes
import app.marlboroadvance.mpvex.presentation.components.sheetRowSpacing
import app.marlboroadvance.mpvex.presentation.components.sheetTextFieldColors
import app.marlboroadvance.mpvex.repository.wyzie.WyzieEncodings
import app.marlboroadvance.mpvex.repository.wyzie.WyzieFormats
import app.marlboroadvance.mpvex.repository.wyzie.WyzieLanguages
import app.marlboroadvance.mpvex.repository.wyzie.WyzieSources
import app.marlboroadvance.mpvex.ui.browser.components.ActionFeedbackSheetHost
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.browser.components.rememberSheetActionFeedbackState
import app.marlboroadvance.mpvex.ui.preferences.components.LanguagePickerPreference
import app.marlboroadvance.mpvex.ui.preferences.components.SaveFolderPreference
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.preferences.components.ValuePreference
import app.marlboroadvance.mpvex.ui.preferences.components.WyzieApiKeyPreference
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.utils.media.CustomFontEntry
import app.marlboroadvance.mpvex.utils.media.OpenDocumentTreeContract
import app.marlboroadvance.mpvex.utils.media.copyFontFromUri
import app.marlboroadvance.mpvex.utils.media.loadCustomFontEntries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object SubtitlesPreferencesScreen : Screen {
  @OptIn(ExperimentalMaterial3Api::class)
  @Composable
  override fun Content() {
    val context = LocalContext.current
    val navigator = rememberNavigator()
    val preferences = koinInject<SubtitlesPreferences>()
    val screenScope = rememberCoroutineScope()
    val feedback = rememberActionFeedbackState()

    PreferenceScreenScaffold(
      title = { Text(text = stringResource(R.string.pref_subtitles)) },
      onBack = navigator::goBack,
    ) { padding ->
      var customFontEntries by remember { mutableStateOf<List<CustomFontEntry>>(emptyList()) }
      var fontLoadTrigger by remember { mutableIntStateOf(0) }
      var showFontViewerSheet by rememberSaveable { mutableStateOf(false) }
      var fontViewerEntries by remember { mutableStateOf<List<Pair<CustomFontEntry, FontFamily?>>>(emptyList()) }
      var isFontViewerLoading by remember { mutableStateOf(false) }
      // A font removed from the list but not yet deleted from disk, so the user can still undo.
      var pendingFontDelete by remember { mutableStateOf<CustomFontEntry?>(null) }
      // The sheet covers the app snackbar, so font Undo has its own, shown inside the sheet.
      val fontFeedback = rememberSheetActionFeedbackState()

      val commitPendingFontDelete: () -> Unit = {
        pendingFontDelete?.let { entry ->
          pendingFontDelete = null
          screenScope.launch(Dispatchers.IO) {
            val _ = runCatching { entry.file.delete() }
            withContext(Dispatchers.Main) { fontLoadTrigger++ }
          }
        }
      }

      DisposableEffect(Unit) {
        onDispose { pendingFontDelete?.let { val _ = runCatching { it.file.delete() } } }
      }

      val fontFilePicker =
        rememberLauncherForActivityResult(
          ActivityResultContracts.OpenMultipleDocuments(),
        ) { uris ->
          if (uris.isEmpty()) return@rememberLauncherForActivityResult
          screenScope.launch(Dispatchers.IO) {
            uris.forEach { uri -> copyFontFromUri(context, uri) }
            withContext(Dispatchers.Main) { fontLoadTrigger++ }
          }
        }

      LaunchedEffect(fontLoadTrigger) {
        customFontEntries = loadCustomFontEntries(context).filterNot { it == pendingFontDelete }
      }

      // Load typefaces for font viewer sheet when it opens or fonts are added
      LaunchedEffect(showFontViewerSheet, fontLoadTrigger) {
        if (!showFontViewerSheet) return@LaunchedEffect
        isFontViewerLoading = true
        val pending = pendingFontDelete
        val entries = withContext(Dispatchers.IO) {
          loadCustomFontEntries(context).filterNot { it == pending }.map { entry ->
            val fontFamily = runCatching {
              FontFamily(Typeface.createFromFile(entry.file))
            }.getOrNull()
            Pair(entry, fontFamily)
          }
        }
        fontViewerEntries = entries
        isFontViewerLoading = false
      }

      val removeFont: (CustomFontEntry) -> Unit = { entry ->
        commitPendingFontDelete()
        pendingFontDelete = entry
        fontViewerEntries = fontViewerEntries.filterNot { it.first == entry }
        fontFeedback.show(
          message = context.getString(R.string.font_removed),
          onUndo = {
            if (pendingFontDelete == entry) {
              pendingFontDelete = null
              fontLoadTrigger++
            }
          },
          onDismissed = { if (pendingFontDelete == entry) commitPendingFontDelete() },
        )
      }

      val subtitleSaveFolder by preferences.subtitleSaveFolder.collectAsState()
      val wyzieHearingImpaired by preferences.wyzieHearingImpaired.collectAsState()
      val wyzieSources by preferences.wyzieSources.collectAsState()
      val wyzieFormats by preferences.wyzieFormats.collectAsState()
      val wyzieEncodings by preferences.wyzieEncodings.collectAsState()

      val saveLocationPicker =
        rememberLauncherForActivityResult(
          OpenDocumentTreeContract(),
        ) { uri ->
          if (uri == null) return@rememberLauncherForActivityResult

          val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
          context.contentResolver.takePersistableUriPermission(uri, flags)
          preferences.subtitleSaveFolder.set(uri.toString())
        }

      LazyColumn(
        modifier =
          Modifier
            .fillMaxSize()
            .readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        // === LANGUAGE & LOADING ===
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_subtitles_section_language_loading)) {
            PreferenceCard {
              val preferredLanguages by preferences.preferredLanguages.collectAsState()
              LanguagePickerPreference(
                title = stringResource(R.string.pref_preferred_language),
                value = preferredLanguages,
                onValueChange = { code ->
                  preferences.preferredLanguages.set(code)
                  // Online subtitle search follows the preferred language until the user
                  // picks search languages themselves.
                  if (code.isNotEmpty() && code != PreferredLanguage.OFF && !preferences.subdlLanguages.isSet()) {
                    preferences.subdlLanguages.set(setOf(code))
                  }
                },
                showOffOption = true,
              )


              val autoload by preferences.autoloadMatchingSubtitles.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_subtitles_autoload_title),
                value = autoload,
                onValueChange = { preferences.autoloadMatchingSubtitles.set(it) },
                icon = R.drawable.ic_sym_subtitles_fill,
                summary = stringResource(R.string.pref_subtitles_autoload_summary),
              )
            }
          }
        }

        // === LOOK ===
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_subtitles_section_rendering_fonts)) {
            PreferenceCard {
              ValuePreference(
                title = stringResource(R.string.pref_subtitles_fonts_title),
                value = if (customFontEntries.isEmpty()) {
                  stringResource(R.string.pref_subtitles_fonts_none)
                } else {
                  pluralStringResource(R.plurals.pref_subtitles_fonts_count, customFontEntries.size, customFontEntries.size)
                },
                icon = R.drawable.ic_sym_font_download_fill,
                onClick = { showFontViewerSheet = true },
              )

              val usePhoneFont by preferences.usePhoneFontForTextSubs.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_subtitles_use_phone_font_title),
                value = usePhoneFont,
                onValueChange = { preferences.usePhoneFontForTextSubs.set(it) },
                icon = R.drawable.ic_sym_phone_android_fill,
                summary = stringResource(R.string.pref_sub_phone_font_summary),
              )

              val overrideAss by preferences.overrideAssSubs.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_subtitles_override_ass_title),
                value = overrideAss,
                onValueChange = { preferences.overrideAssSubs.set(it) },
                icon = R.drawable.ic_sym_format_color_text_fill,
                summary = stringResource(R.string.pref_subtitles_override_ass_summary),
              )

              val scaleByWindow by preferences.scaleByWindow.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.player_sheets_sub_scale_by_window),
                value = scaleByWindow,
                onValueChange = { preferences.scaleByWindow.set(it) },
                icon = R.drawable.ic_sym_fit_screen,
                summary = stringResource(R.string.pref_subtitles_scale_by_window_summary),
              )
            }
          }
        }

        // === ONLINE SEARCH ===
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_subtitles_section_search)) {
            PreferenceCard {
              WyzieApiKeyPreference()

              val allLabel = stringResource(R.string.all)
              MultiChoicePreference(
                title = stringResource(R.string.pref_subtitles_sources),
                icon = R.drawable.ic_sym_search_fill,
                allLabel = allLabel,
                values = WyzieSources.ALL,
                selectedValues = wyzieSources,
                onValuesChange = { preferences.wyzieSources.set(it) },
              )

              val subdlLanguages by preferences.subdlLanguages.collectAsState()
              MultiChoicePreference(
                title = stringResource(R.string.pref_subtitles_subdl_languages),
                icon = R.drawable.ic_sym_language,
                allLabel = allLabel,
                values = WyzieLanguages.SORTED,
                selectedValues = subdlLanguages,
                onValuesChange = { preferences.subdlLanguages.set(it) },
              )

              MultiChoicePreference(
                title = stringResource(R.string.pref_subtitles_formats),
                icon = R.drawable.ic_sym_draft_fill,
                allLabel = allLabel,
                values = WyzieFormats.ALL,
                selectedValues = wyzieFormats,
                onValuesChange = { preferences.wyzieFormats.set(it) },
              )

              MultiChoicePreference(
                title = stringResource(R.string.pref_subtitles_encodings),
                icon = R.drawable.ic_sym_code_fill,
                allLabel = allLabel,
                values = WyzieEncodings.ALL,
                selectedValues = wyzieEncodings,
                onValuesChange = { preferences.wyzieEncodings.set(it) },
              )

              SwitchPreference(
                title = stringResource(R.string.pref_subtitles_hearing_impaired),
                value = wyzieHearingImpaired,
                onValueChange = { preferences.wyzieHearingImpaired.set(it) },
                icon = R.drawable.ic_sym_closed_caption,
              )
            }

            // Wyzie attribution (footer, outside the card)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PreferenceHeaderStartInset),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.subtitle_search_provided_by),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              TextButton(
                onClick = {
                  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(context.getString(R.string.wyzie_url)))
                  runCatching { context.startActivity(intent) }.onFailure {
                    feedback.show(context.getString(R.string.about_no_browser), isError = true)
                  }
                },
                shapes = ButtonDefaults.shapes(),
              ) {
                Text(
                  text = stringResource(R.string.wyzie_host),
                  style = MaterialTheme.typography.bodySmallEmphasized,
                )
              }
            }
          }
        }

        // === DOWNLOADS ===
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_subtitles_section_downloads)) {
            PreferenceCard {
              var showClearDialog by rememberSaveable { mutableStateOf(false) }
              // Number of subtitle files in the save folder; -1 while counting.
              var clearCount by remember { mutableIntStateOf(-1) }

              LaunchedEffect(showClearDialog) {
                if (showClearDialog) {
                  clearCount = -1
                  clearCount = withContext(Dispatchers.IO) {
                    runCatching { listSubtitleFiles(context, subtitleSaveFolder).size }.getOrDefault(0)
                  }
                }
              }

              SaveFolderPreference(
                folder = subtitleSaveFolder.takeIf { it.isNotBlank() }?.let {
                  (Uri.parse(it).path ?: it).substringAfterLast(":")
                },
                noFolder = stringResource(R.string.not_set_video_default),
                onPick = { saveLocationPicker.launch(null) },
              )

              PreferenceItem(
                title = stringResource(R.string.pref_subtitles_clear_downloads),
                summary = stringResource(R.string.pref_subtitles_clear_downloads_summary),
                icon = R.drawable.ic_sym_delete_fill,
                destructive = true,
                enabled = subtitleSaveFolder.isNotBlank(),
                onClick = { showClearDialog = true },
              )

              if (showClearDialog) {
                AlertDialog(
                  onDismissRequest = { showClearDialog = false },
                  icon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_delete_fill), contentDescription = null) },
                  title = { Text(stringResource(R.string.pref_subtitles_clear_downloads)) },
                  text = {
                    Text(
                      when {
                        clearCount < 0 -> stringResource(R.string.pref_subtitles_clear_downloads_confirmation)
                        clearCount == 0 -> stringResource(R.string.pref_subtitles_clear_downloads_none)
                        else -> pluralStringResource(
                          R.plurals.pref_subtitles_clear_downloads_confirmation_count,
                          clearCount,
                          clearCount,
                        )
                      },
                    )
                  },
                  confirmButton = {
                    TextButton(
                      enabled = clearCount > 0,
                      onClick = {
                        showClearDialog = false
                        screenScope.launch {
                          val result = withContext(Dispatchers.IO) {
                            runCatching { listSubtitleFiles(context, subtitleSaveFolder).forEach { it.delete() } }
                          }
                          val message = result.fold(
                            onSuccess = { context.getString(R.string.toast_subtitles_cleared) },
                            onFailure = {
                              context.getString(
                                R.string.pref_subtitles_clear_downloads_failed,
                                it.localizedMessage ?: it.javaClass.simpleName,
                              )
                            },
                          )
                          feedback.show(
                            message = message,
                            isError = result.isFailure,
                          )
                        }
                      },
                      shapes = ButtonDefaults.shapes(),
                    ) {
                      Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                  },
                  dismissButton = {
                    TextButton(onClick = { showClearDialog = false }, shapes = ButtonDefaults.shapes()) {
                      Text(stringResource(android.R.string.cancel))
                    }
                  }
                )
              }
            }
          }
        }
      }

      // Font viewer bottom sheet
      if (showFontViewerSheet) {
        val sheetState = rememberBottomSheetState(
          initialValue = SheetValue.Hidden,
          enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
        ModalBottomSheet(
          onDismissRequest = {
            commitPendingFontDelete()
            fontFeedback.dismiss()
            showFontViewerSheet = false
            fontViewerEntries = emptyList()
            isFontViewerLoading = false
          },
          sheetState = sheetState,
          containerColor = sheetContainerColor(),
        ) {
          SheetTitleBar(
            title = stringResource(R.string.installed_fonts),
            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
            trailing = {
              SheetSmallButton(
                text = stringResource(R.string.add_font),
                icon = R.drawable.ic_sym_add_fill,
                onClick = {
                  fontFilePicker.launch(arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "*/*"))
                },
                colors = ButtonDefaults.buttonColors(),
              )
            },
          )

          Box(modifier = Modifier.fillMaxWidth()) {
            if (isFontViewerLoading) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(ComponentSize.previewHeight),
                contentAlignment = Alignment.Center,
              ) {
                LoadingIndicator()
              }
            } else if (fontViewerEntries.isEmpty()) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(ComponentSize.previewHeight),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = stringResource(R.string.no_fonts_installed),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            } else {
              LazyColumn(
                contentPadding = PaddingValues(
                  start = MaterialTheme.spacing.medium,
                  end = MaterialTheme.spacing.medium,
                  bottom = MaterialTheme.spacing.larger,
                ),
                verticalArrangement = sheetRowSpacing,
              ) {
                itemsIndexed(fontViewerEntries, key = { _, it -> it.first.familyName }, contentType = { _, _ -> "font" }) { index, (fontEntry, fontFamily) ->
                  val dismissState = rememberSwipeToDismissBoxState()
                  SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    onDismiss = { value ->
                      if (value == SwipeToDismissBoxValue.EndToStart) removeFont(fontEntry)
                    },
                    modifier = Modifier.clip(sheetRowShapes(index, fontViewerEntries.size).shape),
                    backgroundContent = {
                      Box(
                        modifier = Modifier
                          .fillMaxSize()
                          .background(MaterialTheme.colorScheme.errorContainer)
                          .padding(end = MaterialTheme.spacing.large),
                        contentAlignment = Alignment.CenterEnd,
                      ) {
                        Icon(
                          ImageVector.vectorResource(R.drawable.ic_sym_delete_fill),
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                      }
                    },
                  ) {
                    SheetRow(
                      title = fontEntry.familyName,
                      titleStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = fontFamily),
                      supporting = stringResource(R.string.font_preview_sample),
                      supportingStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = fontFamily),
                      supportingMaxLines = 1,
                      index = index,
                      count = fontViewerEntries.size,
                      trailing = {
                        IconButton(onClick = { removeFont(fontEntry) }, shapes = IconButtonDefaults.shapes()) {
                          Icon(
                            ImageVector.vectorResource(R.drawable.ic_sym_delete_fill),
                            contentDescription = stringResource(R.string.delete_font),
                          )
                        }
                      },
                    )
                  }
                }
              }
            }

            ActionFeedbackSheetHost(
              state = fontFeedback,
              modifier = Modifier.align(Alignment.BottomCenter),
            )
          }
        }
      }
    }
  }
}

/** Short summary for a multi-select value: "All", "English, Arabic" or "English, Arabic +3". */
@Composable
private fun selectionSummary(
  selected: Set<String>,
  values: Map<String, String>,
  allLabel: String,
): String {
  if (selected.isEmpty() || selected.contains("all")) return allLabel
  val names = selected.mapNotNull { values[it] }
  if (names.isEmpty()) return selected.joinToString(", ")
  val shown = names.take(2).joinToString(", ")
  val remaining = names.size - 2
  return if (remaining > 0) {
    stringResource(R.string.pref_subtitles_selection_summary, shown, remaining)
  } else {
    shown
  }
}

/** Extensions treated as subtitle files: the Wyzie formats plus the common ones. */
private fun subtitleExtensions(): Set<String> =
  WyzieFormats.ALL.keys.filter { it != "all" }.map { it.lowercase() }.toSet() +
    setOf("srt", "vtt", "ass", "ssa", "sub")

/** Subtitle files directly inside the chosen save folder. Other files are never touched. */
private fun listSubtitleFiles(context: Context, folderUri: String): List<DocumentFile> {
  val folder = DocumentFile.fromTreeUri(context, Uri.parse(folderUri)) ?: return emptyList()
  val extensions = subtitleExtensions()
  return folder.listFiles().filter {
    it.isFile && it.name.orEmpty().substringAfterLast('.', "").lowercase() in extensions
  }
}

/** Setting that takes any number of [values], picked in a sheet. "all" stands for no limit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultiChoicePreference(
  title: String,
  @DrawableRes icon: Int,
  allLabel: String,
  values: Map<String, String>,
  selectedValues: Set<String>,
  onValuesChange: (Set<String>) -> Unit,
) {
  var showSheet by rememberSaveable { mutableStateOf(false) }

  ValuePreference(
    title = title,
    value = selectionSummary(selectedValues, values, allLabel),
    icon = icon,
    onClick = { showSheet = true },
  )

  if (showSheet) {
    val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
          )
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }

    val closeSheet: () -> Unit = {
      scope.launch { sheetState.hide() }.invokeOnCompletion {
        if (!sheetState.isVisible) showSheet = false
      }
    }

    val isAll = selectedValues.isEmpty() || selectedValues.contains("all")
    val options = remember(values) { values.entries.filter { it.key != "all" } }
    val filtered = remember(options, query) {
      val needle = query.trim()
      if (needle.isEmpty()) options else options.filter { it.value.contains(needle, ignoreCase = true) }
    }

    val toggle: (String) -> Unit = { key ->
      val newSet = selectedValues.toMutableSet()
      newSet.remove("all")
      if (!newSet.add(key)) newSet.remove(key)
      if (newSet.isEmpty()) newSet.add("all")
      onValuesChange(newSet)
    }

    ModalBottomSheet(
      onDismissRequest = { showSheet = false },
      sheetState = sheetState,
      containerColor = sheetContainerColor(),
    ) {
      SheetTitleBar(
        title = title,
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
        trailing = {
          SheetSmallButton(
            text = stringResource(R.string.done),
            onClick = closeSheet,
            colors = ButtonDefaults.buttonColors(),
          )
        },
      )

      TextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = MaterialTheme.spacing.medium),
        colors = sheetTextFieldColors(),
        placeholder = { Text(stringResource(R.string.search)) },
        leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ic_sym_search_fill), contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }, shapes = IconButtonDefaults.shapes()) {
              Icon(ImageVector.vectorResource(R.drawable.ic_sym_close), contentDescription = stringResource(R.string.cd_clear_search))
            }
          }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
      )

      val selectedEntries = if (isAll) {
        emptyList()
      } else {
        selectedValues.mapNotNull { key -> values[key]?.let { key to it } }
      }
      if (selectedEntries.isNotEmpty()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.spacing.medium)
            .padding(top = MaterialTheme.spacing.small),
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          selectedEntries.forEach { (key, label) ->
            InputChip(
              selected = true,
              onClick = { toggle(key) },
              label = { Text(label) },
              trailingIcon = {
                Icon(
                  ImageVector.vectorResource(R.drawable.ic_sym_close),
                  contentDescription = stringResource(R.string.remove),
                  modifier = Modifier.size(InputChipDefaults.IconSize),
                )
              },
            )
          }
        }
      }

      // "All" is a group of its own above the others.
      SheetRow(
        title = stringResource(R.string.all),
        titleStyle = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
          .padding(horizontal = MaterialTheme.spacing.medium)
          .padding(top = MaterialTheme.spacing.small),
        action = SheetRowAction.Check(checked = isAll) { onValuesChange(setOf("all")) },
      )

      if (filtered.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(ComponentSize.previewHeightSmall),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = stringResource(R.string.no_results_found),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(
            start = MaterialTheme.spacing.medium,
            top = MaterialTheme.spacing.small,
            end = MaterialTheme.spacing.medium,
            bottom = MaterialTheme.spacing.larger,
          ),
          verticalArrangement = sheetRowSpacing,
        ) {
          itemsIndexed(filtered, key = { _, it -> it.key }, contentType = { _, _ -> "option" }) { index, entry ->
            SheetRow(
              title = entry.value,
              titleStyle = MaterialTheme.typography.bodyLarge,
              index = index,
              count = filtered.size,
              action = SheetRowAction.Check(checked = !isAll && selectedValues.contains(entry.key)) { toggle(entry.key) },
            )
          }
        }
      }
    }
  }
}

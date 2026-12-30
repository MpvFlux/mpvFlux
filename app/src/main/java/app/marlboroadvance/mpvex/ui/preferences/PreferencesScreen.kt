package app.marlboroadvance.mpvex.ui.preferences

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.AudioPreferences
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.preferences.FoldersPreferences
import app.marlboroadvance.mpvex.preferences.GesturePreferences
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.PreferredLanguage
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.states.NoSearchResultsState
import app.marlboroadvance.mpvex.ui.player.SingleActionGesture
import app.marlboroadvance.mpvex.ui.theme.DarkMode
import app.marlboroadvance.mpvex.ui.theme.SettingsAccent
import app.marlboroadvance.mpvex.ui.theme.orBlackInAmoled
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.update.UpdateManager
import app.marlboroadvance.mpvex.update.UpdateState
import app.marlboroadvance.mpvex.utils.storage.CacheSizeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object PreferencesScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = rememberNavigator()

        val context = LocalContext.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val searchFieldState = rememberTextFieldState()
        val searchBarState = rememberSearchBarState()
        val searchScope = rememberCoroutineScope()
        val searchQuery = searchFieldState.text.toString()
        // Set when a result is opened, so coming back returns to the results.
        var resumeSearch by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            if (resumeSearch) {
                resumeSearch = false
                searchBarState.animateToExpanded()
            }
        }
        var debouncedSearchQuery by rememberSaveable { mutableStateOf("") }

        // Debounce to reduce work while typing
        LaunchedEffect(searchQuery) {
            if (searchQuery.isBlank()) {
                debouncedSearchQuery = ""
                return@LaunchedEffect
            }
            delay(300)
            debouncedSearchQuery = searchQuery
        }

        val searchResults by remember(debouncedSearchQuery) {
            derivedStateOf {
                SearchablePreferences.search(debouncedSearchQuery) { resId ->
                    context.resources.getString(resId)
                }
            }
        }

        val updateManager = koinInject<UpdateManager>()
        val updateState by updateManager.state.collectAsState()
        val availableUpdate = (updateState as? UpdateState.Available)?.takeIf { updateManager.isSupported }
        val updateAvailable = availableUpdate != null
        val updateSummary = when {
            !updateManager.isSupported -> stringResource(R.string.update_not_supported_title)
            availableUpdate != null -> stringResource(
                R.string.update_available_title,
                availableUpdate.release.version.toString(),
            )
            else -> stringResource(R.string.update_card_up_to_date, updateManager.currentVersion)
        }

        // Home rows echo the key current value of each section.
        val appearancePreferences = koinInject<AppearancePreferences>()
        val darkMode by appearancePreferences.darkMode.collectAsState()
        val amoledMode by appearancePreferences.amoledMode.collectAsState()
        val appTheme by appearancePreferences.appTheme.collectAsState()
        val appearanceSummary = if (amoledMode && darkMode != DarkMode.Light) {
            stringResource(R.string.pref_appearance_home_summary_amoled, stringResource(darkMode.titleRes))
        } else {
            stringResource(
                R.string.pref_appearance_home_summary,
                stringResource(darkMode.titleRes),
                stringResource(appTheme.titleRes),
            )
        }

        val orientation by koinInject<PlayerPreferences>().orientation.collectAsState()
        val playerSummary = stringResource(R.string.pref_player_home_summary, stringResource(orientation.titleRes))

        val gesturePreferences = koinInject<GesturePreferences>()
        val leftGesture by gesturePreferences.leftSingleActionGesture.collectAsState()
        val rightGesture by gesturePreferences.rightSingleActionGesture.collectAsState()
        val seekDuration by gesturePreferences.doubleTapToSeekDuration.collectAsState()
        val gestureSummary = if (leftGesture == SingleActionGesture.Seek || rightGesture == SingleActionGesture.Seek) {
            pluralStringResource(R.plurals.pref_gesture_seek_duration_summary, seekDuration, seekDuration)
        } else {
            stringResource(R.string.pref_gesture_summary)
        }

        val tryHWDecoding by koinInject<DecoderPreferences>().tryHWDecoding.collectAsState()
        val decoderSummary =
            stringResource(if (tryHWDecoding) R.string.pref_decoder_home_hw_on else R.string.pref_decoder_home_hw_off)

        val audioLanguage by koinInject<AudioPreferences>().preferredLanguages.collectAsState()
        val audioSummary = languageSummary(audioLanguage)
        val subtitleLanguage by koinInject<SubtitlesPreferences>().preferredLanguages.collectAsState()
        val subtitlesSummary = languageSummary(subtitleLanguage)

        val hiddenFolders by koinInject<FoldersPreferences>().blacklistedFolders.collectAsState()
        val foldersSummary = if (hiddenFolders.isEmpty()) {
            stringResource(R.string.pref_folders_summary)
        } else {
            pluralStringResource(R.plurals.pref_folders_hidden_count, hiddenFolders.size, hiddenFolders.size)
        }

        val openScreen = rememberOpenDetailScreen(LocalBackStack.current, HomeScreens)

        val cacheUsage by rememberCacheUsage(openScreen)
        val storageSummary = cacheUsage?.let {
            stringResource(R.string.pref_storage_home_summary, CacheSizeUtils.formatBytes(it.total))
        } ?: stringResource(R.string.pref_storage_summary)

        // Shared by the collapsed bar and the expanded view.
        val searchInputField: @Composable () -> Unit = {
            val expanded = searchBarState.currentValue == SearchBarValue.Expanded
            SearchBarDefaults.InputField(
                textFieldState = searchFieldState,
                searchBarState = searchBarState,
                onSearch = { keyboardController?.hide() },
                placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                leadingIcon = {
                    if (expanded) {
                        IconButton(
                            onClick = { searchScope.launch { searchBarState.animateToCollapsed() } },
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.ic_sym_arrow_back),
                                contentDescription = stringResource(R.string.search_close),
                            )
                        }
                    } else {
                        Icon(imageVector = ImageVector.vectorResource(R.drawable.ic_sym_search_fill), contentDescription = null)
                    }
                },
                trailingIcon = if (searchQuery.isEmpty()) {
                    null
                } else {
                    {
                        IconButton(onClick = { searchFieldState.clearText() }, shapes = IconButtonDefaults.shapes()) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.ic_sym_close),
                                contentDescription = stringResource(R.string.cd_clear_search),
                            )
                        }
                    }
                },
            )
        }
        val searchColors = SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        // The full-screen results are a page, not a field, so AMOLED mode makes them black.
        val searchResultsColors = SearchBarDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.orBlackInAmoled(),
        )

        PreferenceScreenScaffold(
          title = { Text(text = stringResource(R.string.pref_settings_title)) },
          onBack = navigator::goBack,
          large = true,
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().readableContentWidth(),
                contentPadding = preferenceListContentPadding(padding)
            ) {
                item(contentType = "search_bar") {
                    SearchBar(
                        state = searchBarState,
                        inputField = searchInputField,
                        colors = searchColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.smaller),
                    )
                }

                item(contentType = "section") {
                    PreferenceSection(title = stringResource(R.string.pref_section_interface)) {
                        PreferenceCard {
                            HomeRow(
                                title = stringResource(R.string.pref_appearance_title),
                                summary = appearanceSummary,
                                icon = R.drawable.ic_sym_palette_fill,
                                accent = SettingsAccent.Appearance,
                                selected = openScreen == AppearancePreferencesScreen,
                                onClick = { navigator.openSetting(AppearancePreferencesScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.pref_layout_title),
                                summary = stringResource(R.string.pref_layout_summary),
                                icon = R.drawable.ic_sym_view_quilt_fill,
                                accent = SettingsAccent.Layout,
                                selected = openScreen == PlayerControlsPreferencesScreen,
                                onClick = { navigator.openSetting(PlayerControlsPreferencesScreen) },
                            )
                        }
                    }
                }

                item(contentType = "section") {
                    PreferenceSection(title = stringResource(R.string.pref_section_playback)) {
                        PreferenceCard {
                            HomeRow(
                                title = stringResource(R.string.pref_player),
                                summary = playerSummary,
                                icon = R.drawable.ic_sym_play_circle_fill,
                                accent = SettingsAccent.Player,
                                selected = openScreen == PlayerPreferencesScreen,
                                onClick = { navigator.openSetting(PlayerPreferencesScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.pref_gesture),
                                summary = gestureSummary,
                                icon = R.drawable.ic_sym_gesture_fill,
                                accent = SettingsAccent.Gestures,
                                selected = openScreen == GesturePreferencesScreen,
                                onClick = { navigator.openSetting(GesturePreferencesScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.pref_decoder),
                                summary = decoderSummary,
                                icon = R.drawable.ic_sym_memory_fill,
                                accent = SettingsAccent.Decoder,
                                selected = openScreen == DecoderPreferencesScreen,
                                onClick = { navigator.openSetting(DecoderPreferencesScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.pref_audio),
                                summary = audioSummary,
                                icon = R.drawable.ic_sym_music_note,
                                accent = SettingsAccent.Audio,
                                selected = openScreen == AudioPreferencesScreen,
                                onClick = { navigator.openSetting(AudioPreferencesScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.pref_subtitles),
                                summary = subtitlesSummary,
                                icon = R.drawable.ic_sym_subtitles_fill,
                                accent = SettingsAccent.Subtitles,
                                selected = openScreen == SubtitlesPreferencesScreen,
                                onClick = { navigator.openSetting(SubtitlesPreferencesScreen) },
                            )
                        }
                    }
                }

                item(contentType = "section") {
                    PreferenceSection(title = stringResource(R.string.pref_section_library)) {
                        PreferenceCard {
                            HomeRow(
                                title = stringResource(R.string.pref_library_title),
                                summary = stringResource(R.string.pref_library_summary),
                                icon = R.drawable.ic_sym_video_library_fill,
                                accent = SettingsAccent.Library,
                                selected = openScreen == LibraryPreferencesScreen,
                                onClick = { navigator.openSetting(LibraryPreferencesScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.pref_folders_title),
                                summary = foldersSummary,
                                icon = R.drawable.ic_sym_folder_fill,
                                accent = SettingsAccent.Folders,
                                selected = openScreen == FoldersPreferencesScreen,
                                onClick = { navigator.openSetting(FoldersPreferencesScreen) },
                            )
                        }
                    }
                }

                item(contentType = "section") {
                    PreferenceSection(title = stringResource(R.string.pref_section_system)) {
                        PreferenceCard {
                            HomeRow(
                                title = stringResource(R.string.pref_storage_title),
                                summary = storageSummary,
                                icon = R.drawable.ic_sym_storage_fill,
                                accent = SettingsAccent.Storage,
                                selected = openScreen == StorageScreen,
                                onClick = { navigator.openSetting(StorageScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.pref_advanced),
                                summary = stringResource(R.string.pref_advanced_summary),
                                icon = R.drawable.ic_sym_code_fill,
                                accent = SettingsAccent.Advanced,
                                selected = openScreen == AdvancedPreferencesScreen,
                                onClick = { navigator.openSetting(AdvancedPreferencesScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.update_title),
                                summary = updateSummary,
                                icon = R.drawable.ic_sym_system_update_fill,
                                accent = SettingsAccent.Updates,
                                selected = openScreen == UpdatesScreen,
                                emphasized = updateAvailable,
                                onClick = { navigator.openSetting(UpdatesScreen) },
                            )
                            HomeRow(
                                title = stringResource(R.string.pref_about_title),
                                summary = stringResource(R.string.pref_about_summary),
                                icon = R.drawable.ic_sym_info_fill,
                                accent = SettingsAccent.About,
                                selected = openScreen == AboutScreen,
                                onClick = { navigator.openSetting(AboutScreen) },
                            )
                        }
                    }
                }
            }

            ExpandedFullScreenSearchBar(
                state = searchBarState,
                inputField = searchInputField,
                colors = searchResultsColors,
            ) {
                // Keyed on the debounced query so the list never goes blank while typing.
                if (debouncedSearchQuery.isNotBlank() && searchResults.isEmpty()) {
                    NoSearchResultsState(
                        query = debouncedSearchQuery.trim(),
                        onClearSearch = { searchFieldState.clearText() },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    // One group per settings page, in the order the pages show up in the results.
                    val groups = remember(searchResults) { searchResults.groupBy { it.category }.toList() }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().readableContentWidth(),
                        contentPadding = PaddingValues(bottom = MaterialTheme.spacing.large),
                    ) {
                        items(items = groups, key = { it.first }, contentType = { "group" }) { (category, results) ->
                            SearchResultGroup(
                                category = category,
                                results = results,
                                query = debouncedSearchQuery,
                                onOpen = { result ->
                                    keyboardController?.hide()
                                    resumeSearch = true
                                    // The expanded view is a dialog: close it before the new screen shows.
                                    searchScope.launch {
                                        searchBarState.snapTo(0f)
                                        navigator.openSetting(result.screen)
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

/** A row of the settings home: a badge in the group's color, the page and its key current value. */
@Composable
private fun HomeRow(
    title: String,
    summary: String,
    @DrawableRes icon: Int,
    accent: SettingsAccent,
    selected: Boolean,
    onClick: () -> Unit,
    emphasized: Boolean = false,
) {
    PreferenceItem(
        title = title,
        summary = summary,
        leading = { PreferenceIcon(ImageVector.vectorResource(icon), accent, emphasized = emphasized) },
        trailing = PreferenceTrailing.Page,
        singleLineSummary = true,
        titleStyle = MaterialTheme.typography.titleMedium,
        selected = selected,
        onClick = onClick,
    )
}

/** "Language: English" for a stored preferred language. */
@Composable
private fun languageSummary(stored: String): String {
    val language = if (PreferredLanguage.isOff(stored)) {
        R.string.lang_off
    } else {
        PreferredLanguage.fromStored(stored)?.title ?: R.string.lang_video_default
    }
    return stringResource(R.string.pref_language_home_summary, stringResource(language))
}

/** Home rows, used to highlight the open one in the two-pane layout. */
private val HomeScreens: Set<Screen> by lazy {
    setOf(
        AppearancePreferencesScreen,
        LibraryPreferencesScreen,
        PlayerControlsPreferencesScreen,
        PlayerPreferencesScreen,
        GesturePreferencesScreen,
        DecoderPreferencesScreen,
        AudioPreferencesScreen,
        SubtitlesPreferencesScreen,
        FoldersPreferencesScreen,
        StorageScreen,
        AdvancedPreferencesScreen,
        UpdatesScreen,
        AboutScreen,
    )
}

/** Pill-shaped filter field, used where results are filtered in place. */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.settings_search_hint),
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(text = placeholder) },
        leadingIcon = {
            Icon(imageVector = ImageVector.vectorResource(R.drawable.ic_sym_search_fill), contentDescription = null)
        },
        trailingIcon = {
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                IconButton(onClick = { onQueryChange("") }, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_close),
                        contentDescription = stringResource(R.string.cd_clear_search),
                    )
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.smaller),
    )
}

/** Highlights every case-insensitive occurrence of [query] in [text]. */
@Composable
private fun highlightedText(text: String, query: String): AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return AnnotatedString(text)
    val highlight = SpanStyle(
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        background = MaterialTheme.colorScheme.primaryContainer,
    )
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            val match = text.indexOf(needle, cursor, ignoreCase = true)
            if (match < 0) break
            append(text.substring(cursor, match))
            withStyle(highlight) { append(text.substring(match, match + needle.length)) }
            cursor = match + needle.length
        }
        append(text.substring(cursor))
    }
}

/** The results of one settings page, under its icon and name. */
@Composable
private fun SearchResultGroup(
    category: String,
    results: List<SearchablePreference>,
    query: String,
    onOpen: (SearchablePreference) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.padding(
                start = PreferenceHeaderStartInset,
                end = PreferenceHeaderStartInset,
                top = MaterialTheme.spacing.medium,
                bottom = MaterialTheme.spacing.smaller,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
            PreferenceRowIcon(
                icon = searchCategoryIcon(category),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = searchCategoryTitleRes(category)?.let { stringResource(it) } ?: category,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
        }
        PreferenceCard {
            results.forEach { result ->
                val title = result.titleRes?.let { stringResource(it) } ?: result.title.orEmpty()
                val summary = result.summaryRes?.let { stringResource(it) } ?: result.summary
                Preference(
                    title = {
                        Text(text = highlightedText(title, query), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    summary = summary?.let {
                        {
                            Text(text = highlightedText(it, query), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    trailingContent = { PreferenceRowIcon(PreferenceTrailing.Page.icon) },
                    onClick = { onOpen(result) },
                )
            }
        }
    }
}

/** Same icon as the home row of the page. */
@DrawableRes
private fun searchCategoryIcon(category: String): Int = when (category) {
    "Appearance" -> R.drawable.ic_sym_palette_fill
    "Library" -> R.drawable.ic_sym_video_library_fill
    "Layout" -> R.drawable.ic_sym_view_quilt_fill
    "Player" -> R.drawable.ic_sym_play_circle_fill
    "Gestures" -> R.drawable.ic_sym_gesture_fill
    "Decoder" -> R.drawable.ic_sym_memory_fill
    "Audio" -> R.drawable.ic_sym_music_note
    "Subtitles" -> R.drawable.ic_sym_subtitles_fill
    "Folders" -> R.drawable.ic_sym_folder_fill
    "Storage" -> R.drawable.ic_sym_storage_fill
    "Advanced" -> R.drawable.ic_sym_code_fill
    "Updates" -> R.drawable.ic_sym_system_update_fill
    else -> R.drawable.ic_sym_info_fill
}

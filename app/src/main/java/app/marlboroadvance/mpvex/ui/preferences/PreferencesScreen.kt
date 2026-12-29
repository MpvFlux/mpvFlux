package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.ui.theme.SettingsAccent
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.AudioPreferences
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.PreferredLanguage
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.browser.states.NoSearchResultsState
import app.marlboroadvance.mpvex.ui.theme.DarkMode
import app.marlboroadvance.mpvex.ui.utils.LocalBackStack
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.update.UpdateManager
import app.marlboroadvance.mpvex.update.UpdateState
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
        val darkMode by koinInject<AppearancePreferences>().darkMode.collectAsState()
        val amoledMode by koinInject<AppearancePreferences>().amoledMode.collectAsState()
        val appearanceSummary = stringResource(
            if (amoledMode && darkMode != DarkMode.Light) {
                R.string.pref_appearance_home_summary_amoled
            } else {
                R.string.pref_appearance_home_summary
            },
            stringResource(darkMode.titleRes),
        )

        val orientation by koinInject<PlayerPreferences>().orientation.collectAsState()
        val playerSummary = stringResource(R.string.pref_player_home_summary, stringResource(orientation.titleRes))

        val decoderPreferences = koinInject<DecoderPreferences>()
        val tryHWDecoding by decoderPreferences.tryHWDecoding.collectAsState()
        val gpuNext by decoderPreferences.gpuNext.collectAsState()
        val useVulkan by decoderPreferences.useVulkan.collectAsState()
        val decoderSummary = listOfNotNull(
            stringResource(if (tryHWDecoding) R.string.pref_decoder_home_hw_on else R.string.pref_decoder_home_hw_off),
            if (gpuNext) "gpu-next" else "gpu",
            "Vulkan".takeIf { useVulkan },
        ).joinToString(" · ")

        val audioChannels by koinInject<AudioPreferences>().audioChannels.collectAsState()
        val audioSummary = stringResource(R.string.pref_audio_home_summary, stringResource(audioChannels.title))

        val subtitleLanguage by koinInject<SubtitlesPreferences>().preferredLanguages.collectAsState()
        val subtitleLanguageRes = if (PreferredLanguage.isOff(subtitleLanguage)) {
            R.string.lang_off
        } else {
            PreferredLanguage.fromStored(subtitleLanguage)?.title ?: R.string.lang_video_default
        }
        val subtitlesSummary = stringResource(R.string.pref_subtitles_home_summary, stringResource(subtitleLanguageRes))

        val openScreen = rememberOpenDetailScreen(LocalBackStack.current, HomeScreens)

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
                            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
                    )
                }

                    item(contentType = "section") {
                      PreferenceSection(
                          title = stringResource(R.string.pref_section_interface),
                          startInset = PreferenceHeaderStartInsetNoIcon,
                      ) {
                          PreferenceCard {
                              PreferenceItem(
                                  title = stringResource(R.string.pref_appearance_title),
                                  summary = appearanceSummary,
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_palette_fill), SettingsAccent.Appearance) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == AppearancePreferencesScreen,
                                  onClick = { navigator.openSetting(AppearancePreferencesScreen) }
                              )
                              PreferenceItem(
                                  title = stringResource(R.string.pref_layout_title),
                                  summary = stringResource(R.string.pref_layout_summary),
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_view_quilt_fill), SettingsAccent.Layout) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == PlayerControlsPreferencesScreen,
                                  onClick = { navigator.openSetting(PlayerControlsPreferencesScreen) }
                              )
                          }
                      }
                    }

                    item(contentType = "section") {
                      PreferenceSection(
                          title = stringResource(R.string.pref_section_playback),
                          startInset = PreferenceHeaderStartInsetNoIcon,
                      ) {
                          PreferenceCard {
                              PreferenceItem(
                                  title = stringResource(R.string.pref_player),
                                  summary = playerSummary,
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_play_circle_fill), SettingsAccent.Player) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == PlayerPreferencesScreen,
                                  onClick = { navigator.openSetting(PlayerPreferencesScreen) }
                              )
                              PreferenceItem(
                                  title = stringResource(R.string.pref_gesture),
                                  summary = stringResource(R.string.pref_gesture_summary),
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_gesture_fill), SettingsAccent.Gestures) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == GesturePreferencesScreen,
                                  onClick = { navigator.openSetting(GesturePreferencesScreen) }
                              )
                              PreferenceItem(
                                  title = stringResource(R.string.pref_decoder),
                                  summary = decoderSummary,
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_memory_fill), SettingsAccent.Decoder) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == DecoderPreferencesScreen,
                                  onClick = { navigator.openSetting(DecoderPreferencesScreen) }
                              )
                              PreferenceItem(
                                  title = stringResource(R.string.pref_audio),
                                  summary = audioSummary,
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_music_note), SettingsAccent.Audio) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == AudioPreferencesScreen,
                                  onClick = { navigator.openSetting(AudioPreferencesScreen) }
                              )
                              PreferenceItem(
                                  title = stringResource(R.string.pref_subtitles),
                                  summary = subtitlesSummary,
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_subtitles_fill), SettingsAccent.Subtitles) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == SubtitlesPreferencesScreen,
                                  onClick = { navigator.openSetting(SubtitlesPreferencesScreen) }
                              )
                          }
                      }
                    }

                    item(contentType = "section") {
                      PreferenceSection(
                          title = stringResource(R.string.pref_section_library),
                          startInset = PreferenceHeaderStartInsetNoIcon,
                      ) {
                          PreferenceCard {
                              PreferenceItem(
                                  title = stringResource(R.string.pref_library_title),
                                  summary = stringResource(R.string.pref_library_summary),
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_video_library_fill), SettingsAccent.Library) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == LibraryPreferencesScreen,
                                  onClick = { navigator.openSetting(LibraryPreferencesScreen) }
                              )

                              PreferenceItem(
                                  title = stringResource(R.string.pref_folders_title),
                                  summary = stringResource(R.string.pref_folders_summary),
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_folder_fill), SettingsAccent.Folders) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == FoldersPreferencesScreen,
                                  onClick = { navigator.openSetting(FoldersPreferencesScreen) }
                              )
                          }
                      }
                    }

                    item(contentType = "section") {
                      PreferenceSection(
                          title = stringResource(R.string.pref_section_system),
                          startInset = PreferenceHeaderStartInsetNoIcon,
                      ) {
                          PreferenceCard {
                              PreferenceItem(
                                  title = stringResource(R.string.pref_storage_title),
                                  summary = stringResource(R.string.pref_storage_summary),
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_storage_fill), SettingsAccent.Storage) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == StorageScreen,
                                  onClick = { navigator.openSetting(StorageScreen) }
                              )
                              PreferenceItem(
                                  title = stringResource(R.string.pref_advanced),
                                  summary = stringResource(R.string.pref_advanced_summary),
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_code_fill), SettingsAccent.Advanced) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == AdvancedPreferencesScreen,
                                  onClick = { navigator.openSetting(AdvancedPreferencesScreen) }
                              )
                              PreferenceItem(
                                  title = stringResource(R.string.update_title),
                                  summary = updateSummary,
                                  icon = {
                                      PreferenceIcon(
                                          ImageVector.vectorResource(R.drawable.ic_sym_system_update_fill),
                                          SettingsAccent.Updates,
                                          emphasized = updateAvailable,
                                      )
                                  },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == UpdatesScreen,
                                  onClick = { navigator.openSetting(UpdatesScreen) }
                              )
                              PreferenceItem(
                                  title = stringResource(R.string.pref_about_title),
                                  summary = stringResource(R.string.pref_about_summary),
                                  icon = { PreferenceIcon(ImageVector.vectorResource(R.drawable.ic_sym_info_fill), SettingsAccent.About) },
                                  showChevron = true,
                                  singleLineSummary = true,
                                  selected = openScreen == AboutScreen,
                                  onClick = { navigator.openSetting(AboutScreen) }
                              )
                          }
                      }
                    }
            }

            ExpandedFullScreenSearchBar(
                state = searchBarState,
                inputField = searchInputField,
                colors = searchColors,
            ) {
                // Keyed on the debounced query so the list never goes blank while typing.
                if (debouncedSearchQuery.isNotBlank() && searchResults.isEmpty()) {
                    NoSearchResultsState(
                        query = debouncedSearchQuery.trim(),
                        onClearSearch = { searchFieldState.clearText() },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize().readableContentWidth()) {
                      itemsIndexed(
                        items = searchResults,
                        key = { _, pref -> "${pref.titleRes ?: pref.title}_${pref.category}_${pref.screen}" },
                        contentType = { _, _ -> "result" },
                      ) { _, preference ->
                        SearchResultItem(
                            preference = preference,
                            query = debouncedSearchQuery,
                            onClick = {
                                keyboardController?.hide()
                                resumeSearch = true
                                // The expanded view is a dialog: close it before the new screen shows.
                                searchScope.launch {
                                    searchBarState.snapTo(0f)
                                    navigator.openSetting(preference.screen)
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
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.smaller),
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

@Composable
private fun SearchResultItem(
    preference: SearchablePreference,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleText = if (preference.titleRes != null) {
        stringResource(preference.titleRes)
    } else {
        preference.title ?: ""
    }

    val summaryText = if (preference.summaryRes != null) {
        stringResource(preference.summaryRes)
    } else {
        preference.summary
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
        label = "item_scale",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.smaller, vertical = MaterialTheme.spacing.extraSmall)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.large,
        color = if (isPressed) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (icon, accent) = searchResultBadge(preference.screen)
            PreferenceIcon(icon, accent)

            Spacer(modifier = Modifier.width(MaterialTheme.spacing.medium))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightedText(titleText, query),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                summaryText?.let {
                    Text(
                        text = highlightedText(it, query),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = searchCategoryTitleRes(preference.category)?.let { stringResource(it) } ?: preference.category,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
                )
            }
        }
    }
}

/** Same icon and color as the home row of [screen], so a result shows the section it lives in. */
@Composable
private fun searchResultBadge(screen: Screen): Pair<ImageVector, SettingsAccent> = when (screen) {
    AppearancePreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_palette_fill) to SettingsAccent.Appearance
    LibraryPreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_video_library_fill) to SettingsAccent.Library
    PlayerControlsPreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_view_quilt_fill) to SettingsAccent.Layout
    PlayerPreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_play_circle_fill) to SettingsAccent.Player
    GesturePreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_gesture_fill) to SettingsAccent.Gestures
    DecoderPreferencesScreen, DeviceCodecSupportScreen -> ImageVector.vectorResource(R.drawable.ic_sym_memory_fill) to SettingsAccent.Decoder
    AudioPreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_music_note) to SettingsAccent.Audio
    SubtitlesPreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_subtitles_fill) to SettingsAccent.Subtitles
    FoldersPreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_folder_fill) to SettingsAccent.Folders
    StorageScreen -> ImageVector.vectorResource(R.drawable.ic_sym_storage_fill) to SettingsAccent.Storage
    AdvancedPreferencesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_code_fill) to SettingsAccent.Advanced
    UpdatesScreen -> ImageVector.vectorResource(R.drawable.ic_sym_system_update_fill) to SettingsAccent.Updates
    else -> ImageVector.vectorResource(R.drawable.ic_sym_info_fill) to SettingsAccent.About
}

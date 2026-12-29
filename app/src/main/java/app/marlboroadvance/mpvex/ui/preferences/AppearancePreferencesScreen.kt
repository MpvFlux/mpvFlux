package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import app.marlboroadvance.mpvex.ui.theme.BadgeShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AppearancePreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.Screen
import app.marlboroadvance.mpvex.ui.preferences.components.PreferenceChoice
import app.marlboroadvance.mpvex.ui.preferences.components.SwitchPreference
import app.marlboroadvance.mpvex.ui.preferences.components.ThemePicker
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.theme.DarkMode
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import kotlinx.serialization.Serializable
import me.zhanghai.compose.preference.ProvidePreferenceLocals
import org.koin.compose.koinInject

@Serializable
data object AppearancePreferencesScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val preferences = koinInject<AppearancePreferences>()
        val navigator = rememberNavigator()
        val systemDarkTheme = isSystemInDarkTheme()

        val darkMode by preferences.darkMode.collectAsState()
        val appTheme by preferences.appTheme.collectAsState()

        val isDarkMode = when (darkMode) {
            DarkMode.Dark -> true
            DarkMode.Light -> false
            DarkMode.System -> systemDarkTheme
        }
        PreferenceScreenScaffold(
          title = { Text(text = stringResource(R.string.pref_appearance_title)) },
          onBack = navigator::goBack,
        ) { padding ->
            ProvidePreferenceLocals {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().readableContentWidth(),
                    contentPadding = preferenceListContentPadding(padding),
                ) {
                    // Theme: mode, palette, AMOLED.
                    item(contentType = "section") {
                      PreferenceSection(
                            title = stringResource(R.string.pref_appearance_category_theme),
                            startInset = PreferenceHeaderStartInsetNoIcon,
                        ) {
                          PreferenceCard {
                              val circleIcon = ImageVector.vectorResource(R.drawable.ic_sym_circle_fill)
                              val squareIcon = ImageVector.vectorResource(R.drawable.ic_sym_crop_square_fill)
                              PreferenceChoice(
                                  options = DarkMode.entries,
                                  selected = darkMode,
                                  onSelect = { preferences.darkMode.set(it) },
                                  label = { stringResource(it.titleRes) },
                              )

                              ThemePicker(
                                  currentTheme = appTheme,
                                  isDarkMode = isDarkMode,
                                  onThemeSelected = { preferences.appTheme.set(it) },
                                  modifier = Modifier.padding(vertical = MaterialTheme.spacing.smaller),
                              )

                              val badgeShape by preferences.settingsBadgeShape.collectAsState()
                              PreferenceChoice(
                                  options = BadgeShape.entries.toList(),
                                  selected = badgeShape,
                                  onSelect = { preferences.settingsBadgeShape.set(it) },
                                  label = { stringResource(it.titleRes) },
                                  icon = { if (it == BadgeShape.Circle) circleIcon else squareIcon },
                                  title = { PreferenceGroupTitle(stringResource(R.string.pref_appearance_badge_shape_title)) },
                              )

                              val amoledMode by preferences.amoledMode.collectAsState()
                              SwitchPreference(
                                  value = amoledMode,
                                  onValueChange = { preferences.amoledMode.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_amoled_mode_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_amoled_mode_summary)) },
                                  enabled = darkMode != DarkMode.Light,
                              )
                          }
                      }
                    }

                    // Display: how text and names are shown across the app.
                    item(contentType = "section") {
                      PreferenceSection(
                            title = stringResource(R.string.pref_appearance_section_display),
                            startInset = PreferenceHeaderStartInsetNoIcon,
                        ) {
                          PreferenceCard {
                              val useSystemFont by preferences.useSystemFont.collectAsState()
                              SwitchPreference(
                                  value = useSystemFont,
                                  onValueChange = { preferences.useSystemFont.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_system_font_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_system_font_summary)) },
                              )

                              val compactTitles by preferences.compactTitles.collectAsState()
                              SwitchPreference(
                                  value = compactTitles,
                                  onValueChange = { preferences.compactTitles.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_compact_titles_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_compact_titles_summary)) },
                              )

                              val unlimitedNameLines by preferences.unlimitedNameLines.collectAsState()
                              SwitchPreference(
                                  value = unlimitedNameLines,
                                  onValueChange = { preferences.unlimitedNameLines.set(it) },
                                  title = { Text(text = stringResource(R.string.pref_appearance_unlimited_name_lines_title)) },
                                  summary = { Text(text = stringResource(R.string.pref_appearance_unlimited_name_lines_summary)) },
                              )
                          }
                      }
                    }

                }
            }
        }
    }
}

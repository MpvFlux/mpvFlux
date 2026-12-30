package app.marlboroadvance.mpvex.ui.preferences

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import app.marlboroadvance.mpvex.ui.theme.BadgeShape
import app.marlboroadvance.mpvex.ui.theme.DarkMode
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.ui.utils.readableContentWidth
import app.marlboroadvance.mpvex.ui.utils.rememberNavigator
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject

@Serializable
data object AppearancePreferencesScreen : Screen {
  @Composable
  override fun Content() {
    val navigator = rememberNavigator()
    val preferences = koinInject<AppearancePreferences>()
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
      LazyColumn(
        modifier = Modifier.fillMaxSize().readableContentWidth(),
        contentPadding = preferenceListContentPadding(padding),
      ) {
        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_appearance_category_theme)) {
            PreferenceCard {
              PreferenceChoice(
                options = listOf(DarkMode.System, DarkMode.Light, DarkMode.Dark),
                selected = darkMode,
                onSelect = { preferences.darkMode.set(it) },
                label = { stringResource(it.titleRes) },
              )

              ThemePicker(
                currentTheme = appTheme,
                isDarkMode = isDarkMode,
                onThemeSelected = { preferences.appTheme.set(it) },
                modifier = Modifier.padding(vertical = MaterialTheme.spacing.small),
              )

              val amoledMode by preferences.amoledMode.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_appearance_amoled_mode_title),
                value = amoledMode,
                onValueChange = { preferences.amoledMode.set(it) },
                icon = R.drawable.ic_sym_circle_fill,
                summary = stringResource(R.string.pref_appearance_amoled_mode_summary),
                enabled = darkMode != DarkMode.Light,
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_appearance_section_icons)) {
            PreferenceCard {
              val badgeShape by preferences.settingsBadgeShape.collectAsState()
              PreferenceChoice(
                title = stringResource(R.string.pref_appearance_badge_shape_title),
                options = BadgeShape.entries,
                selected = badgeShape,
                onSelect = { preferences.settingsBadgeShape.set(it) },
                label = { stringResource(it.titleRes) },
                optionIcon = {
                  if (it == BadgeShape.Circle) R.drawable.ic_sym_circle_fill else R.drawable.ic_sym_crop_square_fill
                },
              )
            }
          }
        }

        item(contentType = "section") {
          PreferenceSection(title = stringResource(R.string.pref_appearance_section_text)) {
            PreferenceCard {
              val useSystemFont by preferences.useSystemFont.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_appearance_system_font_title),
                value = useSystemFont,
                onValueChange = { preferences.useSystemFont.set(it) },
                icon = R.drawable.ic_sym_text_fields_fill,
                summary = stringResource(R.string.pref_appearance_system_font_summary),
              )

              val compactTitles by preferences.compactTitles.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_appearance_compact_titles_title),
                value = compactTitles,
                onValueChange = { preferences.compactTitles.set(it) },
                icon = R.drawable.ic_sym_title,
                summary = stringResource(R.string.pref_appearance_compact_titles_summary),
              )

              val unlimitedNameLines by preferences.unlimitedNameLines.collectAsState()
              SwitchPreference(
                title = stringResource(R.string.pref_appearance_unlimited_name_lines_title),
                value = unlimitedNameLines,
                onValueChange = { preferences.unlimitedNameLines.set(it) },
                icon = R.drawable.ic_sym_unfold_more_fill,
                summary = stringResource(R.string.pref_appearance_unlimited_name_lines_summary),
              )
            }
          }
        }
      }
    }
  }
}

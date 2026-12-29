package app.marlboroadvance.mpvex.ui.preferences.components

import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.theme.spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PreferredLanguage
import app.marlboroadvance.mpvex.ui.preferences.Preference
import androidx.compose.foundation.layout.heightIn
import app.marlboroadvance.mpvex.ui.theme.ComponentSize

/**
 * "Preferred language" setting: shows the current choice and opens a bottom sheet with one
 * radio button per language plus "Video default". Picking an option saves it and closes
 * the sheet. [value] is the stored preference string ("" = video default).
 * [showOffOption] adds "Off" at the top (subtitles only), stored as [PreferredLanguage.OFF].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerPreference(
  title: String,
  value: String,
  onValueChange: (String) -> Unit,
  showOffOption: Boolean = false,
) {
  var showSheet by rememberSaveable { mutableStateOf(false) }
  val isOff = showOffOption && PreferredLanguage.isOff(value)
  val selected = remember(value) { PreferredLanguage.fromStored(value) }

  Preference(
    title = {
      Text(text = title, style = MaterialTheme.typography.bodyLarge)
    },
    summary = {
      Text(
        text = when {
          isOff -> stringResource(R.string.lang_off)
          selected != null -> languageLabel(selected)
          else -> stringResource(R.string.lang_video_default)
        },
      )
    },
    onClick = { showSheet = true },
  )

  if (showSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSheet = false },
      containerColor = sheetContainerColor(),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLargeEmphasized,
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.smaller),
      )
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .selectableGroup(),
        contentPadding = PaddingValues(
          start = MaterialTheme.spacing.medium,
          end = MaterialTheme.spacing.medium,
          bottom = MaterialTheme.spacing.large,
        ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      ) {
        if (showOffOption) {
          item(contentType = "language") {
            LanguageOption(
              label = stringResource(R.string.lang_off),
              supporting = stringResource(R.string.lang_off_summary),
              selected = isOff,
              onClick = {
                onValueChange(PreferredLanguage.OFF)
                showSheet = false
              },
            )
          }
        }
        item(contentType = "language") {
          LanguageOption(
            label = stringResource(R.string.lang_video_default),
            supporting = stringResource(R.string.lang_video_default_summary),
            selected = selected == null && !isOff,
            onClick = {
              onValueChange("")
              showSheet = false
            },
          )
        }
        items(PreferredLanguage.entries, key = { it.code }, contentType = { "language" }) { language ->
          LanguageOption(
            label = stringResource(language.title),
            supporting = language.nativeName,
            selected = selected == language,
            onClick = {
              onValueChange(language.code)
              showSheet = false
            },
          )
        }
      }
    }
  }
}

@Composable
private fun LanguageOption(
  label: String,
  supporting: String?,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = ComponentSize.containerLarge)
      .clip(CircleShape)
      .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
      .padding(horizontal = MaterialTheme.spacing.extraSmall, vertical = MaterialTheme.spacing.smaller),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = null)
    Column(modifier = Modifier.padding(start = MaterialTheme.spacing.small)) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      )
      if (supporting != null) {
        Text(
          text = supporting,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun languageLabel(language: PreferredLanguage): String {
  val name = stringResource(language.title)
  return language.nativeName?.let { "$name · $it" } ?: name
}

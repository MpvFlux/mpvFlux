package app.marlboroadvance.mpvex.ui.preferences.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.PreferredLanguage
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetRowAction
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.presentation.components.sheetRowSpacing
import app.marlboroadvance.mpvex.ui.preferences.Preference
import app.marlboroadvance.mpvex.ui.theme.spacing

/**
 * "Preferred language" setting: shows the current choice and opens a bottom sheet with one
 * row per language plus "Video default". Picking an option saves it and closes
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
      SheetTitleBar(title = title, modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium))

      fun pick(newValue: String) {
        onValueChange(newValue)
        showSheet = false
      }
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .selectableGroup(),
        contentPadding = PaddingValues(
          start = MaterialTheme.spacing.medium,
          end = MaterialTheme.spacing.medium,
          bottom = MaterialTheme.spacing.larger,
        ),
        verticalArrangement = sheetRowSpacing,
      ) {
        val generalCount = if (showOffOption) 2 else 1
        if (showOffOption) {
          item(contentType = "language") {
            SheetRow(
              title = stringResource(R.string.lang_off),
              supporting = stringResource(R.string.lang_off_summary),
              index = 0,
              count = generalCount,
              action = SheetRowAction.Choice(selected = isOff) { pick(PreferredLanguage.OFF) },
              titleStyle = MaterialTheme.typography.bodyLarge,
              supportingStyle = MaterialTheme.typography.bodySmall,
            )
          }
        }
        item(contentType = "language") {
          SheetRow(
            title = stringResource(R.string.lang_video_default),
            supporting = stringResource(R.string.lang_video_default_summary),
            index = generalCount - 1,
            count = generalCount,
            action = SheetRowAction.Choice(selected = selected == null && !isOff) { pick("") },
            titleStyle = MaterialTheme.typography.bodyLarge,
            supportingStyle = MaterialTheme.typography.bodySmall,
          )
        }
        item(contentType = "gap") { Spacer(Modifier.height(MaterialTheme.spacing.smaller)) }
        itemsIndexed(PreferredLanguage.entries, key = { _, it -> it.code }, contentType = { _, _ -> "language" }) { index, language ->
          SheetRow(
            title = stringResource(language.title),
            index = index,
            count = PreferredLanguage.entries.size,
            trailing = language.nativeName?.let {
              { Text(text = it, style = MaterialTheme.typography.bodyMedium) }
            },
            action = SheetRowAction.Choice(selected = selected == language) { pick(language.code) },
            titleStyle = MaterialTheme.typography.bodyLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun languageLabel(language: PreferredLanguage): String {
  val name = stringResource(language.title)
  return language.nativeName?.let { "$name · $it" } ?: name
}

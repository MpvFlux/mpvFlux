package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import `is`.xyz.mpv.MPVLib
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AdvancedPreferences
import app.marlboroadvance.mpvex.preferences.icon
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.presentation.components.SheetChoiceGroup
import app.marlboroadvance.mpvex.presentation.components.SheetSectionLabel
import app.marlboroadvance.mpvex.presentation.components.SheetTile
import app.marlboroadvance.mpvex.presentation.components.SheetTileGrid
import app.marlboroadvance.mpvex.ui.theme.spacing
import org.koin.compose.koinInject

/** How many statistics pages mpv has; 0 means off. */
private const val STATISTICS_PAGES = 5

@Composable
fun MoreSheet(
  remainingTime: Int,
  onStartTimer: (Int) -> Unit,
  onDismissRequest: () -> Unit,
  onEnterFiltersPanel: () -> Unit,
  aspectRatio: String,
  // Sheets that are otherwise only reachable by long-pressing their player button.
  // Listed here so they can be found without knowing the gesture.
  onOpenAspectRatio: () -> Unit,
  onOpenFrameNavigation: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val advancedPreferences = koinInject<AdvancedPreferences>()
  val statisticsPage by advancedPreferences.enabledStatisticsPage.collectAsState()
  var isSleepTimerDialogShown by remember { mutableStateOf(false) }

  PlayerOptionsSheet(
    title = stringResource(R.string.player_sheets_more_title),
    onDismissRequest = onDismissRequest,
    modifier = modifier,
  ) {
    SheetTileGrid(count = 4, columns = 2) { index, shape, tileModifier ->
      when (index) {
        0 -> SheetTile(
          title = stringResource(R.string.timer_title),
          supporting = if (remainingTime == 0) {
            stringResource(R.string.player_sheets_tracks_off)
          } else {
            stringResource(R.string.timer_remaining, DateUtils.formatElapsedTime(remainingTime.toLong()))
          },
          icon = R.drawable.ic_sym_timer_fill,
          shape = shape,
          compact = true,
          onClick = { isSleepTimerDialogShown = true },
          modifier = tileModifier,
        )
        1 -> SheetTile(
          title = stringResource(R.string.player_sheets_filters_title),
          icon = R.drawable.ic_sym_tune_fill,
          shape = shape,
          compact = true,
          onClick = onEnterFiltersPanel,
          modifier = tileModifier,
        )
        2 -> SheetTile(
          title = stringResource(R.string.aspect_ratio),
          supporting = aspectRatio,
          icon = R.drawable.ic_sym_aspect_ratio,
          shape = shape,
          compact = true,
          onClick = onOpenAspectRatio,
          modifier = tileModifier,
        )
        else -> SheetTile(
          title = stringResource(R.string.player_sheets_frame_navigation_title),
          icon = R.drawable.ic_sym_filter_frames,
          shape = shape,
          compact = true,
          onClick = onOpenFrameNavigation,
          modifier = tileModifier,
        )
      }
    }

    SheetSectionLabel(stringResource(R.string.player_sheets_stats_page_title))
    SheetChoiceGroup(
      options = (0..STATISTICS_PAGES).toList(),
      selected = statisticsPage,
      onSelect = { page ->
        if ((page == 0) xor (statisticsPage == 0)) MPVLib.command("script-binding", "stats/display-stats-toggle")
        if (page != 0) MPVLib.command("script-binding", "stats/display-page-$page")
        advancedPreferences.enabledStatisticsPage.set(page)
      },
      description = { page -> if (page == 0) null else stringResource(R.string.player_sheets_stats_page_chip, page) },
      label = { page -> if (page == 0) stringResource(R.string.player_sheets_tracks_off) else page.toString() },
    )
  }

  if (isSleepTimerDialogShown) {
    TimePickerDialog(
      remainingTime = remainingTime,
      onDismissRequest = { isSleepTimerDialogShown = false },
      onTimeSelect = onStartTimer,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimePickerDialog(
  onDismissRequest: () -> Unit,
  onTimeSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  remainingTime: Int = 0,
) {
  val state =
    rememberTimePickerState(
      remainingTime / 3600,
      (remainingTime % 3600) / 60,
      is24Hour = true,
    )

  AlertDialog(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
    title = { Text(stringResource(R.string.timer_title)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
      ) {
        Text(
          text = stringResource(R.string.timer_picker_enter_timer),
          modifier = Modifier.fillMaxWidth(),
        )

        TimeInput(state = state)

        // Quick Presets
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            stringResource(R.string.quick_presets),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = MaterialTheme.spacing.smaller),
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          ) {
            listOf(15, 30, 45, 60).forEach { minutes ->
              AssistChip(
                onClick = {
                  onTimeSelect(minutes * 60)
                  onDismissRequest()
                },
                label = { Text(stringResource(R.string.timer_preset_minutes, minutes)) },
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onTimeSelect(state.hour * 3600 + state.minute * 60)
          onDismissRequest()
        },
        shapes = ButtonDefaults.shapes(),
      ) {
        Text(stringResource(id = R.string.generic_ok))
      }
    },
    dismissButton = {
      Row {
        TextButton(
          onClick = {
            onTimeSelect(0)
            onDismissRequest()
          },
          shapes = ButtonDefaults.shapes(),
        ) {
          Text(stringResource(id = R.string.generic_reset))
        }
        TextButton(onClick = onDismissRequest, shapes = ButtonDefaults.shapes()) {
          Text(stringResource(id = R.string.generic_cancel))
        }
      }
    },
  )
}

package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.marlboroadvance.mpvex.preferences.PlayerButton
import app.marlboroadvance.mpvex.preferences.icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.AdvancedPreferences
import app.marlboroadvance.mpvex.preferences.DecoderPreferences
import app.marlboroadvance.mpvex.preferences.PlayerPreferences
import app.marlboroadvance.mpvex.preferences.preference.collectAsState
import app.marlboroadvance.mpvex.ui.theme.spacing
import `is`.xyz.mpv.MPVLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun MoreSheet(
  remainingTime: Int,
  onStartTimer: (Int) -> Unit,
  onDismissRequest: () -> Unit,
  onEnterFiltersPanel: () -> Unit,
  modifier: Modifier = Modifier,
  // Sheets that are otherwise only reachable by long-pressing their player button.
  // Listed here so they can be found without knowing the gesture. Null hides the entry.
  onOpenAspectRatio: (() -> Unit)? = null,
  onOpenFrameNavigation: (() -> Unit)? = null,
) {
  val advancedPreferences = koinInject<AdvancedPreferences>()
  val decoderPreferences = koinInject<DecoderPreferences>()
  koinInject<PlayerPreferences>()
  val statisticsPage by advancedPreferences.enabledStatisticsPage.collectAsState()
  
  val context = LocalContext.current
val scope = rememberCoroutineScope()

  PlayerOptionsSheet(
    title = stringResource(R.string.player_sheets_more_title),
    onDismissRequest = onDismissRequest,
  ) {
    Column(
      modifier =
        modifier
          .fillMaxWidth()
          .padding(MaterialTheme.spacing.medium)
          .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // A side sheet shows the title in its header.
        if (!LocalSheetShowsClose.current) {
          Text(
            text = stringResource(id = R.string.player_sheets_more_title),
            style = MaterialTheme.typography.headlineSmall,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
        ) {
          var isSleepTimerDialogShown by remember { mutableStateOf(false) }
          TextButton(onClick = { isSleepTimerDialogShown = true }, shapes = ButtonDefaults.shapes()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
            ) {
              Icon(imageVector = ImageVector.vectorResource(R.drawable.ic_sym_timer_fill), contentDescription = null)
              Text(
                text =
                  if (remainingTime == 0) {
                    stringResource(R.string.timer_title)
                  } else {
                    stringResource(
                      R.string.timer_remaining,
                      DateUtils.formatElapsedTime(remainingTime.toLong()),
                    )
                  },
              )
              if (isSleepTimerDialogShown) {
                TimePickerDialog(
                  remainingTime = remainingTime,
                  onDismissRequest = { isSleepTimerDialogShown = false },
                  onTimeSelect = onStartTimer,
                )
              }
            }
          }
          TextButton(onClick = onEnterFiltersPanel, shapes = ButtonDefaults.shapes()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
            ) {
              Icon(imageVector = ImageVector.vectorResource(R.drawable.ic_sym_tune_fill), contentDescription = null)
              Text(text = stringResource(id = R.string.player_sheets_filters_title))
            }
          }
        }
      }
      if (onOpenAspectRatio != null || onOpenFrameNavigation != null) {
        Text(
          text = stringResource(R.string.player_sheets_more_quick_access),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          onOpenAspectRatio?.let { open ->
            AssistChip(
              onClick = open,
              label = { Text(stringResource(R.string.aspect_ratio)) },
              leadingIcon = {
                Icon(
                  imageVector = PlayerButton.ASPECT_RATIO.icon,
                  contentDescription = null,
                  modifier = Modifier.size(AssistChipDefaults.IconSize),
                )
              },
            )
          }
          onOpenFrameNavigation?.let { open ->
            AssistChip(
              onClick = open,
              label = { Text(stringResource(R.string.player_sheets_frame_navigation_title)) },
              leadingIcon = {
                Icon(
                  imageVector = PlayerButton.FRAME_NAVIGATION.icon,
                  contentDescription = null,
                  modifier = Modifier.size(AssistChipDefaults.IconSize),
                )
              },
            )
          }
        }
      }
      Text(
        text = stringResource(R.string.player_sheets_stats_page_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary
      )
      // Six fixed chips, so a plain row costs less than a lazy one.
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
      ) {
        repeat(6) { page ->
          FilterChip(
            label = {
              Text(
                stringResource(
                  if (page ==
                    0
                  ) {
                    R.string.player_sheets_tracks_off
                  } else {
                    R.string.player_sheets_stats_page_chip
                  },
                  page,
                ),
              )
            },
            onClick = {
              if ((page == 0) xor (statisticsPage == 0)) MPVLib.command("script-binding", "stats/display-stats-toggle")
              if (page != 0) MPVLib.command("script-binding", "stats/display-page-$page")
              advancedPreferences.enabledStatisticsPage.set(page)
            },
            selected = statisticsPage == page,
            leadingIcon = null,
          )
        }
      }
    }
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

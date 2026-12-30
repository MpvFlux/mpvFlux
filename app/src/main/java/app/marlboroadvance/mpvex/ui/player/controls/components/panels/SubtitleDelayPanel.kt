package app.marlboroadvance.mpvex.ui.player.controls.components.panels

import `is`.xyz.mpv.MPVLib
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.preferences.SubtitlesPreferences
import app.marlboroadvance.mpvex.presentation.components.RepeatingIconButton
import app.marlboroadvance.mpvex.presentation.components.SheetAction
import app.marlboroadvance.mpvex.presentation.components.SheetActionGroup
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetButtonPair
import app.marlboroadvance.mpvex.presentation.components.SheetCard
import app.marlboroadvance.mpvex.presentation.components.SheetPrimaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetSecondaryButton
import app.marlboroadvance.mpvex.presentation.components.SheetSectionLabel
import app.marlboroadvance.mpvex.presentation.components.SheetTile
import app.marlboroadvance.mpvex.presentation.components.SheetTileGrid
import app.marlboroadvance.mpvex.presentation.components.sheetIconButtonColors
import app.marlboroadvance.mpvex.ui.theme.ComponentSize
import app.marlboroadvance.mpvex.ui.theme.spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import org.koin.compose.koinInject

@Composable
fun SubtitleDelayPanel(
  subDelay: StateFlow<Float>,
  subSpeed: StateFlow<Float>,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
) {
  val preferences = koinInject<SubtitlesPreferences>()

  OverlayPanelContent(
    modifier = modifier,
    title = stringResource(R.string.player_sheets_sub_delay_card_title),
    onBack = onBack,
  ) {
    val delayFloat by subDelay.collectAsState()
    val speedFloat by subSpeed.collectAsState()

    DelayContent(
      delay = delayFloat,
      onDelayChange = { MPVLib.setPropertyDouble("sub-delay", it.toDouble()) },
      delayType = DelayType.Subtitle,
      onApply = {
        preferences.defaultSubDelay.set((delayFloat * 1000).roundToInt())
        if (speedFloat in 0.1f..10f) preferences.defaultSubSpeed.set(speedFloat)
      },
      onReset = {
        MPVLib.setPropertyDouble("sub-delay", preferences.defaultSubDelay.get() / 1000.0)
        MPVLib.setPropertyDouble("sub-speed", preferences.defaultSubSpeed.get().toDouble())
      },
      extraSettings = {
        SpeedRow(speed = speedFloat, onSpeedChange = { MPVLib.setPropertyDouble("sub-speed", it.toDouble()) })
      },
    )
  }
}

/** Subtitle speed with a button on each side; holding a button keeps changing it. */
@Composable
private fun SpeedRow(speed: Float, onSpeedChange: (Float) -> Unit) {
  fun change(step: Float) = onSpeedChange(((speed + step) * 100).roundToInt().div(100f).coerceIn(MIN_SUB_SPEED, MAX_SUB_SPEED))

  SheetRow(
    title = stringResource(R.string.player_sheets_sub_delay_card_speed),
    titleStyle = MaterialTheme.typography.bodyLarge,
    leading = { SheetBadge(R.drawable.ic_sym_speed) },
    trailing = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        RepeatingIconButton(onClick = { change(-SUB_SPEED_STEP) }, colors = sheetIconButtonColors()) {
          Icon(ImageVector.vectorResource(R.drawable.ic_sym_remove_fill), stringResource(R.string.cd_decrease_speed))
        }
        Text(
          text = "%.2f".format(speed),
          style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
          modifier = Modifier.widthIn(min = ComponentSize.containerHero),
        )
        RepeatingIconButton(onClick = { change(SUB_SPEED_STEP) }, colors = sheetIconButtonColors()) {
          Icon(ImageVector.vectorResource(R.drawable.ic_sym_add_fill), stringResource(R.string.cd_increase_speed))
        }
      }
    },
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Suppress("LambdaParameterInRestartableEffect")
@Composable
fun DelayContent(
  delay: Float,
  onDelayChange: (Float) -> Unit,
  onApply: () -> Unit,
  onReset: () -> Unit,
  delayType: DelayType,
  extraSettings: (@Composable () -> Unit)? = null,
) {
  val haptics = LocalHapticFeedback.current
  val unit = stringResource(R.string.player_unit_seconds_short)
  var showValueDialog by remember { mutableStateOf(false) }

  // Measuring: true (heard -> spotted), false (spotted -> heard), null when idle.
  var isDirectionPositive by remember { mutableStateOf<Boolean?>(null) }
  val isMeasuring = isDirectionPositive != null
  var timerStart by remember { mutableStateOf<Long?>(null) }
  var finalDelay by remember { mutableStateOf(delay) }
  LaunchedEffect(isDirectionPositive) {
    if (isDirectionPositive == null) {
      onDelayChange(finalDelay)
      return@LaunchedEffect
    }
    finalDelay = delay
    val startTime = System.currentTimeMillis()
    timerStart = startTime
    val startingDelay: Float = finalDelay
    while (isDirectionPositive != null && timerStart != null) {
      val elapsed = System.currentTimeMillis() - startTime
      val direction = isDirectionPositive ?: break
      finalDelay = startingDelay + (if (direction) elapsed / 1000f else -elapsed / 1000f)
      // Arbitrary delay of 20ms
      delay(20)
    }
  }

  SheetCard {
    // Tap the readout to type an exact value. While measuring it counts live.
    val shownDelay = if (isMeasuring) finalDelay else delay
    Text(
      text = "%+.2f %s".format(shownDelay, unit),
      style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
      color = if (isMeasuring) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      modifier = Modifier
        .align(Alignment.CenterHorizontally)
        .clip(MaterialTheme.shapes.large)
        .clickable(enabled = !isMeasuring, role = Role.Button) { showValueDialog = true }
        .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.extraSmall),
    )
    var lastTick by remember { mutableIntStateOf((delay * 10).roundToInt()) }
    val sliderState = remember { SliderState(value = delay, trackRange = DELAY_SLIDER_RANGE) }
    sliderState.value = delay.coerceIn(DELAY_SLIDER_RANGE)
    val sliderLabel = stringResource(R.string.player_sheets_sub_delay_card_delay)
    // Centered track: the fill grows out from zero, earlier or later.
    Slider(
      state = sliderState,
      onValueChange = { raw ->
        val value = (raw * 100).roundToInt() / 100f
        val tick = (value * 10).roundToInt()
        if (tick != lastTick) {
          lastTick = tick
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onDelayChange(value)
      },
      enabled = !isMeasuring,
      modifier = Modifier
        .padding(top = MaterialTheme.spacing.small)
        .semantics { contentDescription = sliderLabel },
      track = { SliderDefaults.CenteredTrack(sliderState = it, enabled = !isMeasuring) },
    )
  }

  SheetActionGroup(
    actions = DELAY_QUICK_STEPS.map { step ->
      SheetAction(label = "%+.2f".format(step), icon = null, enabled = !isMeasuring) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onDelayChange(((delay + step) * 1000).roundToInt() / 1000f)
      }
    },
    modifier = Modifier.padding(vertical = MaterialTheme.spacing.smaller),
  )

  extraSettings?.invoke()

  SheetSectionLabel(stringResource(R.string.player_sheets_delay_measure_title))
  // Tapping one side starts the clock, and the other side stops it.
  val isAudio = delayType == DelayType.Audio
  SheetTileGrid(count = 2, columns = 2) { index, shape, tileModifier ->
    // The direction this side starts in.
    val direction = if (index == 0) isAudio else !isAudio
    SheetTile(
      title = stringResource(
        when {
          index == 0 && isAudio -> R.string.player_sheets_sub_delay_audio_sound_heard
          index == 0 -> R.string.player_sheets_sub_delay_subtitle_voice_heard
          isAudio -> R.string.player_sheets_sub_delay_sound_sound_spotted
          else -> R.string.player_sheets_sub_delay_subtitle_text_seen
        },
      ),
      icon = when {
        index == 0 -> R.drawable.ic_sym_headphones
        isAudio -> R.drawable.ic_sym_visibility_fill
        else -> R.drawable.ic_sym_subtitles_fill
      },
      shape = shape,
      compact = true,
      enabled = isDirectionPositive != direction,
      onClick = { isDirectionPositive = if (isDirectionPositive == null) direction else null },
      modifier = tileModifier,
    )
  }

  SheetButtonPair(
    modifier = Modifier.padding(top = MaterialTheme.spacing.medium),
    start = {
      SheetSecondaryButton(
        text = stringResource(R.string.generic_reset),
        icon = R.drawable.ic_sym_restart_alt_fill,
        onClick = onReset,
        enabled = !isMeasuring,
        modifier = it,
      )
    },
    end = {
      SheetPrimaryButton(
        text = stringResource(R.string.player_sheets_delay_set_as_default),
        onClick = onApply,
        enabled = !isMeasuring,
        modifier = it,
      )
    },
  )

  if (showValueDialog) {
    var text by remember { mutableStateOf("%.3f".format(delay)) }
    val parsed = text.replace(',', '.').toFloatOrNull()
    AlertDialog(
      onDismissRequest = { showValueDialog = false },
      title = { Text(stringResource(R.string.player_sheets_sub_delay_card_delay)) },
      text = {
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          singleLine = true,
          isError = parsed == null,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          suffix = { Text(unit) },
        )
      },
      confirmButton = {
        TextButton(
          enabled = parsed != null,
          onClick = {
            parsed?.let(onDelayChange)
            showValueDialog = false
          },
          shapes = ButtonDefaults.shapes(),
        ) { Text(stringResource(R.string.generic_ok)) }
      },
      dismissButton = {
        TextButton(onClick = { showValueDialog = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.generic_cancel)) }
      },
    )
  }
}

// Slider covers a practical range; larger values stay reachable via the step buttons or typing.
private val DELAY_SLIDER_RANGE = -5f..5f
private const val MIN_SUB_SPEED = 0.1f
private const val MAX_SUB_SPEED = 10f
private const val SUB_SPEED_STEP = 0.01f
private val DELAY_QUICK_STEPS = listOf(-0.1f, -0.01f, 0.01f, 0.1f)

enum class DelayType {
  Audio,
  Subtitle,
}

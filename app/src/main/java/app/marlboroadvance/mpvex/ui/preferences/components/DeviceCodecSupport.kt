package app.marlboroadvance.mpvex.ui.preferences.components

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.presentation.components.SheetBadge
import app.marlboroadvance.mpvex.presentation.components.SheetContent
import app.marlboroadvance.mpvex.presentation.components.SheetGroup
import app.marlboroadvance.mpvex.presentation.components.SheetRow
import app.marlboroadvance.mpvex.presentation.components.SheetSectionLabel
import app.marlboroadvance.mpvex.presentation.components.SheetTag
import app.marlboroadvance.mpvex.presentation.components.SheetTitleBar
import app.marlboroadvance.mpvex.presentation.components.sheetContainerColor
import app.marlboroadvance.mpvex.ui.browser.components.rememberActionFeedbackState
import app.marlboroadvance.mpvex.ui.preferences.PreferenceCard
import app.marlboroadvance.mpvex.ui.preferences.PreferenceIcon
import app.marlboroadvance.mpvex.ui.preferences.PreferenceItem
import app.marlboroadvance.mpvex.ui.preferences.preferenceCardColor
import app.marlboroadvance.mpvex.ui.theme.IconSize
import app.marlboroadvance.mpvex.ui.theme.SettingsAccent
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.utils.media.CodecCatalog

/** Row in Settings → Decoder that opens the Device codec support screen. */
@Composable
fun DeviceCodecSupportRow(onClick: () -> Unit) {
  PreferenceItem(
    title = stringResource(R.string.codec_support_title),
    summary = stringResource(R.string.codec_support_row_summary),
    icon = {
      PreferenceIcon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_sym_memory),
        accent = SettingsAccent.Decoder,
      )
    },
    onClick = onClick,
    showChevron = true,
  )
}

val CodecCatalog.Category.titleRes: Int
  get() = when (this) {
    CodecCatalog.Category.VideoModern -> R.string.codec_support_cat_video_modern
    CodecCatalog.Category.VideoOlder -> R.string.codec_support_cat_video_older
  }

/** Top card of the screen: phone and how many codecs there are. */
@Composable
fun CodecSummaryCard(codecs: List<CodecCatalog.Codec>) {
  val hardware = codecs.count {
    it.status == CodecCatalog.Status.Hardware || it.status == CodecCatalog.Status.HardwareSomeProfiles
  }
  PreferenceCard {
    Column(
      modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
      verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
      Text(
        text = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
        style = MaterialTheme.typography.titleMediumEmphasized,
      )
      Text(
        text = stringResource(R.string.codec_support_android_version, Build.VERSION.RELEASE),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Column(modifier = Modifier.padding(vertical = MaterialTheme.spacing.smaller)) {
        listOf(
          stringResource(R.string.codec_support_count_video, codecs.size),
          stringResource(R.string.codec_support_count_hardware, hardware),
        ).forEach { Text(text = it, style = MaterialTheme.typography.titleMediumEmphasized) }
      }
      Text(
        text = stringResource(R.string.codec_support_explainer),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** One codec, as an item of a segmented list. */
@Composable
fun CodecRow(codec: CodecCatalog.Codec, index: Int, count: Int, onClick: () -> Unit) {
  val details = codec.limits() ?: codec.softwareDecoders.joinToString { it.driver }
  SegmentedListItem(
    onClick = onClick,
    shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    colors = ListItemDefaults.segmentedColors(containerColor = preferenceCardColor()),
    supportingContent = if (details.isEmpty()) {
      null
    } else {
      { Text(text = details, style = MaterialTheme.typography.bodySmall) }
    },
    trailingContent = { StatusChip(codec.status) },
    modifier = Modifier
      .padding(horizontal = MaterialTheme.spacing.medium)
      .padding(bottom = ListItemDefaults.SegmentedGap),
  ) {
    Text(text = codec.name, style = MaterialTheme.typography.titleMedium)
  }
}

/** Everything known about one codec. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodecDetailSheet(codec: CodecCatalog.Codec, onDismiss: () -> Unit) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(
      initialValue = SheetValue.Hidden,
      enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    containerColor = sheetContainerColor(),
  ) {
    SheetContent {
      SheetTitleBar(title = codec.name)

      SheetRow(
        title = stringResource(codec.status.label),
        supporting = when {
          codec.hardwareDecoders.isNotEmpty() -> codec.limits()
          codec.canUseHardware -> stringResource(R.string.codec_support_no_chip)
          else -> stringResource(R.string.codec_support_no_wrapper)
        },
        leading = {
          val (container, content) = statusColors(codec.status)
          SheetBadge(icon = codec.status.icon, containerColor = container, contentColor = content)
        },
      )

      if (codec.profiles.isNotEmpty()) {
        SheetSectionLabel(stringResource(R.string.codec_support_section_profiles))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
          verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.smaller),
        ) {
          codec.profiles.forEach { profile ->
            val depth = stringResource(R.string.codec_support_bit_depth, profile.bitDepth)
            val support = stringResource(
              if (profile.hardware) R.string.codec_support_hardware else R.string.codec_support_software,
            )
            SheetTag(text = "$depth · $support", highlighted = profile.hardware)
          }
        }
      }

      if (codec.hardwareDecoders.isNotEmpty()) {
        SheetSectionLabel(stringResource(R.string.codec_support_section_android))
        SheetGroup {
          codec.hardwareDecoders.forEachIndexed { index, decoder ->
            SheetRow(
              title = decoder,
              titleStyle = MaterialTheme.typography.bodyMedium,
              index = index,
              count = codec.hardwareDecoders.size,
            )
          }
        }
      }

      SheetSectionLabel(stringResource(R.string.codec_support_section_ffmpeg))
      SheetGroup {
        codec.decoders.forEachIndexed { index, decoder ->
          SheetRow(
            title = decoder.driver,
            titleStyle = MaterialTheme.typography.bodyLarge,
            supporting = decoder.description,
            supportingStyle = MaterialTheme.typography.bodySmall,
            index = index,
            count = codec.decoders.size,
          )
        }
      }
    }
  }
}

/** Top bar action: copies the plain-text codec report, handy for bug reports. */
@Composable
fun CopyCodecReportAction(codecs: List<CodecCatalog.Codec>) {
  val context = LocalContext.current
  val feedback = rememberActionFeedbackState()
  val copied = stringResource(R.string.codec_support_copied)
  val label = stringResource(R.string.codec_support_copy_report)
  val report = remember(codecs) { CodecCatalog.asText(codecs) }
  IconButton(
    onClick = {
      context.getSystemService(ClipboardManager::class.java)
        ?.setPrimaryClip(ClipData.newPlainText("MpvFlux codec support", report))
      // Android 13+ shows its own "Copied" confirmation.
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        feedback.show(copied)
      }
    },
    shapes = IconButtonDefaults.shapes(),
  ) {
    Icon(
      imageVector = ImageVector.vectorResource(R.drawable.ic_sym_content_copy),
      contentDescription = label,
      tint = MaterialTheme.colorScheme.secondary,
    )
  }
}

/** e.g. "Up to 4K · 60 fps · 10-bit"; null when the codec isn't decoded in hardware. */
@Composable
private fun CodecCatalog.Codec.limits(): String? {
  val size = maxResolution?.let { resolution ->
    maxFps?.let { stringResource(R.string.codec_support_up_to_fps, resolution, it) }
      ?: stringResource(R.string.codec_support_up_to, resolution)
  }
  val depth = profiles.filter { it.hardware }.maxOfOrNull { it.bitDepth }
    ?.takeIf { it > 8 }
    ?.let { stringResource(R.string.codec_support_bit_depth, it) }
  return listOfNotNull(size, depth).joinToString(" · ").ifEmpty { null }
}

private val CodecCatalog.Status.label: Int
  get() = when (this) {
    CodecCatalog.Status.Hardware -> R.string.codec_support_hardware
    CodecCatalog.Status.HardwareSomeProfiles -> R.string.codec_support_partial
    CodecCatalog.Status.Software -> R.string.codec_support_software
    CodecCatalog.Status.Unavailable -> R.string.codec_support_unavailable
  }

private val CodecCatalog.Status.icon: Int
  get() = when (this) {
    CodecCatalog.Status.Hardware, CodecCatalog.Status.HardwareSomeProfiles -> R.drawable.ic_sym_memory
    CodecCatalog.Status.Software -> R.drawable.ic_sym_check_circle_fill
    CodecCatalog.Status.Unavailable -> R.drawable.ic_sym_block
  }

/** Container and content colour of [status]. */
@Composable
private fun statusColors(status: CodecCatalog.Status): Pair<Color, Color> {
  val scheme = MaterialTheme.colorScheme
  return when (status) {
    CodecCatalog.Status.Hardware -> scheme.primaryContainer to scheme.onPrimaryContainer
    CodecCatalog.Status.HardwareSomeProfiles -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    CodecCatalog.Status.Software -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
    CodecCatalog.Status.Unavailable -> scheme.errorContainer to scheme.onErrorContainer
  }
}

/** Icon and word, so the state never depends on color alone. */
@Composable
private fun StatusChip(status: CodecCatalog.Status) {
  val (container, content) = statusColors(status)
  Surface(shape = MaterialTheme.shapes.small, color = container, contentColor = content) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
      modifier = Modifier.padding(horizontal = MaterialTheme.spacing.smaller, vertical = MaterialTheme.spacing.extraSmall),
    ) {
      Icon(ImageVector.vectorResource(status.icon), contentDescription = null, modifier = Modifier.size(IconSize.small))
      Text(text = stringResource(status.label), style = MaterialTheme.typography.labelMedium)
    }
  }
}

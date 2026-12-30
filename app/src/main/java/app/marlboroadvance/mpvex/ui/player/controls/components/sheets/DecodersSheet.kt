package app.marlboroadvance.mpvex.ui.player.controls.components.sheets

import `is`.xyz.mpv.MPVLib
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import app.marlboroadvance.mpvex.R
import app.marlboroadvance.mpvex.ui.player.Decoder
import app.marlboroadvance.mpvex.ui.theme.spacing
import app.marlboroadvance.mpvex.utils.media.HardwareDecoderSupport
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decoder picker (SW / HW / HW+ / Auto).
 *
 * For the current video it asks Android which hardware decoders exist. When the phone
 * can't decode this video in hardware (e.g. AV1 without an AV1 chip, or 10-bit H.264),
 * HW and HW+ are shown dimmed with the reason and can't be selected, and the header
 * explains that the video plays in software.
 */
@Composable
fun DecodersSheet(
  selectedDecoder: Decoder,
  onSelect: (Decoder) -> Unit,
) {
  val decoders = remember { Decoder.entries.minusElement(Decoder.Auto).toImmutableList() }

  // Codec / profile / size of the playing video, read once when the sheet opens.
  val videoInfo = remember {
    VideoCodecInfo(
      codec = runCatching { MPVLib.getPropertyString("current-tracks/video/codec") }.getOrNull(),
      profile = runCatching { MPVLib.getPropertyString("current-tracks/video/codec-profile") }.getOrNull(),
      width = runCatching { MPVLib.getPropertyInt("video-params/w") }.getOrNull() ?: 0,
      height = runCatching { MPVLib.getPropertyInt("video-params/h") }.getOrNull() ?: 0,
      bitDepth = currentBitDepth(),
    )
  }

  // MediaCodecList is queried off the main thread; results are cached per codec/profile/size.
  val support by produceState<HardwareDecoderSupport.Result>(HardwareDecoderSupport.Result.Unknown, videoInfo) {
    value = withContext(Dispatchers.Default) {
      HardwareDecoderSupport.check(
        videoInfo.codec, videoInfo.profile, videoInfo.width, videoInfo.height, videoInfo.bitDepth,
      )
    }
  }
  val unavailable = support as? HardwareDecoderSupport.Result.Unavailable
  val codecLabel = videoInfo.displayCodec()

  val reasonText = unavailable?.let {
    when (it.reason) {
      HardwareDecoderSupport.Reason.NoHardwareDecoder ->
        stringResource(R.string.decoder_reason_no_hw, codecLabel)
      HardwareDecoderSupport.Reason.NotUsableByPlayer ->
        stringResource(R.string.decoder_reason_player, codecLabel)
      HardwareDecoderSupport.Reason.ProfileNotSupported ->
        stringResource(R.string.decoder_reason_profile, codecLabel, videoInfo.profile.orEmpty())
      HardwareDecoderSupport.Reason.ResolutionTooHigh ->
        stringResource(R.string.decoder_reason_resolution, codecLabel, videoInfo.width, videoInfo.height)
    }
  }

  GenericTracksSheet(
    tracks = decoders,
    header = {
      Column {
        SheetHeader(
          title = stringResource(R.string.decoder_sheet_title),
          subtitle = videoInfo.headerLabel(codecLabel),
          subtitleIcon = R.drawable.ic_sym_movie_fill,
        )
        if (reasonText != null) {
          Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = MaterialTheme.spacing.medium)
              .padding(bottom = MaterialTheme.spacing.small),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
              Icon(ImageVector.vectorResource(R.drawable.ic_sym_info_fill), contentDescription = null)
              Text(
                text = stringResource(R.string.decoder_sheet_sw_note, reasonText),
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }
      }
    },
    track = { index, decoder ->
      val isHardwareOption = decoder == Decoder.HW || decoder == Decoder.HWPlus
      val blocked = isHardwareOption && unavailable != null
      TrackSelectableBar(
        title = decoder.title,
        supporting = stringResource(
          when {
            blocked -> R.string.decoder_not_supported
            isHardwareOption && support == HardwareDecoderSupport.Result.Available -> R.string.decoder_supported
            isHardwareOption -> R.string.codec_support_hardware
            decoder == Decoder.SW -> R.string.codec_support_software
            else -> R.string.decoder_auto_summary
          },
        ),
        isSelected = selectedDecoder == decoder,
        onClick = { if (!blocked) onSelect(decoder) },
        enabled = !blocked,
        position = rowPosition(index, decoders.size),
      )
    },
  )
}

/**
 * Bits per colour channel of the playing video, read from its pixel format ("yuv420p10",
 * "p010"). With hardware decoding the plain pixelformat is just "mediacodec", so the
 * track's own format and the hardware one are tried first.
 */
private fun currentBitDepth(): Int {
  val format = listOf(
    "current-tracks/video/format-name",
    "video-params/hw-pixelformat",
    "video-params/pixelformat",
  ).firstNotNullOfOrNull { name ->
    runCatching { MPVLib.getPropertyString(name) }.getOrNull()?.takeIf { it != "mediacodec" }
  } ?: return 0
  return Regex("p0?(1[02])").find(format)?.groupValues?.get(1)?.toInt() ?: 8
}

private data class VideoCodecInfo(
  val codec: String?,
  val profile: String?,
  val width: Int,
  val height: Int,
  val bitDepth: Int,
) {
  fun displayCodec(): String =
    when (codec?.lowercase()) {
      "h264" -> "H.264"
      "hevc" -> "HEVC"
      "av1" -> "AV1"
      "vp9" -> "VP9"
      "vp8" -> "VP8"
      "mpeg2video" -> "MPEG-2"
      "mpeg4" -> "MPEG-4"
      null -> ""
      else -> codec.uppercase()
    }

  /** e.g. "AV1 · Main · 1920×1080" shown under the sheet title. */
  fun headerLabel(codecLabel: String): String? {
    val parts = buildList {
      if (codecLabel.isNotBlank()) add(codecLabel)
      if (!profile.isNullOrBlank()) add(profile)
      if (width > 0 && height > 0) add("$width×$height")
    }
    return if (parts.isEmpty()) null else parts.joinToString(" · ")
  }
}

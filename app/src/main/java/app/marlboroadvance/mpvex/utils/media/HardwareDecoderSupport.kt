package app.marlboroadvance.mpvex.utils.media

import android.media.MediaCodecInfo.CodecProfileLevel
import java.util.concurrent.ConcurrentHashMap

/**
 * Answers "can this phone decode the current video in hardware?" by asking Android's
 * codec list (MediaCodecList), so the decoder sheet can mark HW / HW+ as unavailable
 * instead of letting the user pick an option that silently falls back to software.
 *
 * Checks the codec (e.g. AV1, HEVC), the profile where it matters for anime releases
 * (H.264 High 10 "Hi10P", HEVC Main 10, VP9 Profile 2) and the resolution.
 */
object HardwareDecoderSupport {

  sealed interface Result {
    /** A hardware decoder exists for this codec, profile and size. */
    data object Available : Result

    /** No hardware decoder can play this video; [reason] says why. */
    data class Unavailable(val reason: Reason) : Result

    /** Codec we can't map to an Android type, so we don't guess. */
    data object Unknown : Result
  }

  enum class Reason { NoHardwareDecoder, NotUsableByPlayer, ProfileNotSupported, ResolutionTooHigh }

  private val cache = ConcurrentHashMap<String, Result>()

  /**
   * @param codec mpv codec name (`current-tracks/video/codec`), e.g. "av1", "hevc", "h264"
   * @param profile ffmpeg profile name (`current-tracks/video/codec-profile`), e.g. "High 10"
   * @param bitDepth bits per colour channel, or 0 if unknown; only AV1 needs it, as its
   *   profile name doesn't say
   */
  fun check(codec: String?, profile: String?, width: Int, height: Int, bitDepth: Int = 0): Result {
    val codecName = codec?.lowercase() ?: return Result.Unknown
    if (codecName in CODECS_WITHOUT_WRAPPER) return Result.Unavailable(Reason.NotUsableByPlayer)
    val mime = MIME_BY_MPV_CODEC[codecName] ?: return Result.Unknown
    val key = "$mime|${profile.orEmpty()}|$bitDepth|${width}x$height"
    return cache.getOrPut(key) {
      query(mime, requiredProfile(codecName, profile, bitDepth), width, height)
    }
  }

  private fun query(mime: String, requiredProfile: Int?, width: Int, height: Int): Result {
    val hardware = DeviceDecoders.hardwareFor(mime)

    if (hardware.isEmpty()) return Result.Unavailable(Reason.NoHardwareDecoder)

    val withProfile = if (requiredProfile == null) {
      hardware
    } else {
      hardware.filter { DeviceDecoders.supportsProfile(it, mime, requiredProfile) }
    }
    if (withProfile.isEmpty()) return Result.Unavailable(Reason.ProfileNotSupported)

    if (width > 0 && height > 0) {
      val fitsSize = withProfile.any { info ->
        runCatching {
          val video = info.getCapabilitiesForType(mime).videoCapabilities
          video == null || video.isSizeSupported(width, height) || video.isSizeSupported(height, width)
        }.getOrDefault(true)
      }
      if (!fitsSize) return Result.Unavailable(Reason.ResolutionTooHigh)
    }
    return Result.Available
  }

  /** Profiles that commonly lack hardware support even when the codec itself is supported. */
  private fun requiredProfile(codec: String, profile: String?, bitDepth: Int): Int? {
    val p = profile?.lowercase().orEmpty()
    return when (codec) {
      "h264" -> when {
        "4:4:4" in p -> CodecProfileLevel.AVCProfileHigh444
        "4:2:2" in p -> CodecProfileLevel.AVCProfileHigh422
        "10" in p -> CodecProfileLevel.AVCProfileHigh10
        else -> null
      }
      "hevc" -> when {
        // Range extensions (4:2:2, 4:4:4, 12-bit): Android has no hardware profile for them.
        "rext" in p || "range" in p || "4:4:4" in p || "4:2:2" in p -> NO_ANDROID_PROFILE
        "10" in p -> CodecProfileLevel.HEVCProfileMain10
        else -> null
      }
      "av1" -> when {
        "high" in p || "professional" in p || bitDepth > 10 -> NO_ANDROID_PROFILE
        bitDepth == 10 -> CodecProfileLevel.AV1ProfileMain10
        else -> null
      }
      "vp9" -> if ("2" in p) CodecProfileLevel.VP9Profile2 else null
      else -> null
    }
  }

  /** Matches no decoder, so the profile is reported as unsupported. */
  private const val NO_ANDROID_PROFILE = -1

  /** The phone may decode these, but the bundled FFmpeg has no mediacodec decoder for them. */
  private val CODECS_WITHOUT_WRAPPER = setOf("h263", "h263i", "h263p", "vc1", "wmv3")

  private val MIME_BY_MPV_CODEC = mapOf(
    "h264" to "video/avc",
    "hevc" to "video/hevc",
    "av1" to "video/av01",
    "vp9" to "video/x-vnd.on2.vp9",
    "vp8" to "video/x-vnd.on2.vp8",
    "mpeg2video" to "video/mpeg2",
    "mpeg4" to "video/mp4v-es",
  )
}

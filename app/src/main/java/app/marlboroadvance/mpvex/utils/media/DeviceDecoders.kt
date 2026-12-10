package app.marlboroadvance.mpvex.utils.media

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

/** The one place that asks Android which decoders this phone has. */
object DeviceDecoders {

  /** Android's decoders, in MediaCodecList order. Queried once; call off the main thread. */
  val all: List<MediaCodecInfo> by lazy {
    runCatching {
      MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }
    }.getOrDefault(emptyList())
  }

  /** Hardware decoders for [mime], keeping Android's order (FFmpeg uses the first that fits). */
  fun hardwareFor(mime: String): List<MediaCodecInfo> = forMime(mime).filter(::isHardware)

  fun forMime(mime: String): List<MediaCodecInfo> =
    all.filter { info -> info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }

  fun isHardware(info: MediaCodecInfo): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      return info.isHardwareAccelerated && !info.isSoftwareOnly
    }
    val name = info.name.lowercase()
    return !name.startsWith("omx.google.") &&
      !name.startsWith("c2.android.") &&
      !name.contains(".sw.") &&
      !name.endsWith(".sw")
  }

  /** Highest level the decoder declares for each profile it supports. */
  fun profileLevels(info: MediaCodecInfo, mime: String): Map<Int, Int> =
    runCatching {
      info.getCapabilitiesForType(mime).profileLevels
        .groupBy({ it.profile }, { it.level })
        .mapValues { (_, levels) -> levels.max() }
    }.getOrDefault(emptyMap())

  /** True when [profile] is null (any will do) or the decoder lists it. */
  fun supportsProfile(info: MediaCodecInfo, mime: String, profile: Int?): Boolean =
    profile == null || profile in profileLevels(info, mime)

  fun videoCapabilities(info: MediaCodecInfo, mime: String): MediaCodecInfo.VideoCapabilities? =
    runCatching { info.getCapabilitiesForType(mime).videoCapabilities }.getOrNull()

  /** A standard video size, e.g. "4K". */
  class Size(val label: String, val width: Int, val height: Int)

  private val SIZES = listOf(
    Size("8K", 7680, 4320),
    Size("4K", 3840, 2160),
    Size("1440p", 2560, 1440),
    Size("1080p", 1920, 1080),
    Size("720p", 1280, 720),
    Size("480p", 854, 480),
  )

  /** Largest standard size the decoder supports. */
  fun largestSize(caps: MediaCodecInfo.VideoCapabilities): Size? =
    SIZES.firstOrNull { runCatching { caps.isSizeSupported(it.width, it.height) }.getOrDefault(false) }

  /** The frame rate the decoder says it supports at [size]; an upper bound, not a promise. */
  fun supportedFps(caps: MediaCodecInfo.VideoCapabilities, size: Size): Int? =
    runCatching { caps.getSupportedFrameRatesFor(size.width, size.height).upper.toInt() }
      .getOrNull()
      ?.coerceAtMost(MAX_FPS)

  /** The frame rate the maker measured at [size], falling back to [supportedFps]. */
  fun achievableFps(caps: MediaCodecInfo.VideoCapabilities, size: Size): Int? =
    runCatching { caps.getAchievableFrameRatesFor(size.width, size.height)?.upper?.toInt() }
      .getOrNull()
      ?.coerceAtMost(MAX_FPS)
      ?: supportedFps(caps, size)

  private const val MAX_FPS = 240
}
